package com.patulod.customer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.patulod.core.auth.Session
import com.patulod.core.model.Errand
import com.patulod.core.model.Offer
import com.patulod.core.network.AcceptOffer
import com.patulod.core.network.ApiException
import com.patulod.core.network.CancelErrand
import com.patulod.core.network.ErrandDto
import com.patulod.core.network.NewErrand
import com.patulod.core.network.ReviewDto
import com.patulod.core.network.ServiceAreaDto
import com.patulod.core.network.apiCall
import com.patulod.core.network.toErrand
import com.patulod.core.network.toOffer
import com.patulod.core.realtime.Live
import com.patulod.core.realtime.LiveEvent
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.LocalDateTime

data class CustomerUiState(
    val customerName: String,
    val errands: List<Errand> = emptyList(),
    /** Riders' pending quotes on the customer's open errands, by errand id. */
    val offers: Map<String, List<Offer>> = emptyMap(),
    /** The clock the screens measure ages and estimates against. */
    val now: LocalDateTime = LocalDateTime.now(),
    /** Passenger rides, behind the RIDES_ENABLED build flag. */
    val ridesEnabled: Boolean,
    /** The areas Patulod serves, for the post-errand form. */
    val areas: List<ServiceAreaDto> = emptyList(),
    /** The first load is still under way. */
    val loading: Boolean = true,
    /** Why nothing could be loaded, shown until a load works. */
    val problem: String? = null,
) {
    /** The errand the home card follows: the first one a rider is working on. */
    val current: Errand? get() = errands.firstOrNull { it.status.isInProgress }

    /** Everything not yet finished, open requests included. */
    val active: List<Errand> get() = errands.filterNot { it.status.isTerminal }

    /** Done, cancelled and expired errands. */
    val history: List<Errand> get() = errands.filter { it.status.isTerminal }

    fun find(id: String?): Errand? = errands.firstOrNull { it.id == id }

    fun offersFor(id: String): List<Offer> = offers[id].orEmpty()
}

/**
 * The customer app's state, read from the Patulod API.
 *
 * Live events from Reverb (a new offer, a rider's step) make it re-read at
 * once. It also re-reads on a timer, often while the live connection is down
 * and rarely while it is up, so nothing is missed. Screens read [state] and
 * call these methods only.
 */
class CustomerViewModel(
    private val session: Session,
    private val live: Live,
    private val ridesEnabled: Boolean,
    customerName: String,
) : ViewModel() {

    private val _state = MutableStateFlow(CustomerUiState(customerName = customerName, ridesEnabled = ridesEnabled))
    val state: StateFlow<CustomerUiState> = _state.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)

    /** Short messages for the snackbar: failures, and what just happened. */
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private var polling: Job? = null

    /** The errand whose offers are on screen and kept fresh, if any. */
    private var watchedOffers: String? = null

    init {
        viewModelScope.launch {
            while (isActive) {
                delay(CLOCK_TICK_MS)
                _state.update { it.copy(now = LocalDateTime.now()) }
            }
        }
        viewModelScope.launch { loadAreas() }
        viewModelScope.launch {
            live.events.collect { event ->
                when (event) {
                    is LiveEvent.ErrandChanged, is LiveEvent.OfferChanged, LiveEvent.Reconnected -> refresh()
                    else -> Unit
                }
            }
        }
    }

    /** Starts re-reading while the app is on screen. Safe to call again. */
    fun resume() {
        if (polling?.isActive == true) return
        polling = viewModelScope.launch {
            while (isActive) {
                refresh()
                delay(if (live.connected.value) POLL_LIVE_MS else POLL_MS)
            }
        }
    }

    /** Stops re-reading while the app is in the background. */
    fun pause() {
        polling?.cancel()
        polling = null
    }

    /** Keeps [errandId]'s offers fresh while its offer list is on screen; null stops. */
    fun watchOffers(errandId: String?) {
        watchedOffers = errandId
        if (errandId != null) viewModelScope.launch { loadOffers(errandId) }
    }

    /**
     * Posts an errand. [key] stays the same for every retry of the same form,
     * so a retry after a dropped connection never posts it twice.
     * [onDone] gets the new errand's id, or the failure to show on the form.
     */
    fun post(body: NewErrand, key: String, onDone: (Result<String>) -> Unit) {
        viewModelScope.launch {
            try {
                val errand = apiCall { session.api.postErrand(key, body) }.toErrand()
                _state.update { state -> state.copy(errands = listOf(errand) + state.errands.filterNot { it.id == errand.id }) }
                onDone(Result.success(errand.id))
            } catch (e: ApiException) {
                onDone(Result.failure(e))
            }
        }
    }

    /**
     * Accepts one rider's offer at the fee the customer saw. The others lapse
     * and the fee becomes the agreement. [onDone] is told whether it worked;
     * on failure the reason goes to [messages] and the offers are re-read.
     */
    fun acceptOffer(errandId: String, offer: Offer, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            try {
                val errand = apiCall {
                    session.api.acceptOffer(errandId.toLong(), offer.id.toLong(), AcceptOffer(offer.fee.centavos))
                }
                replace(errand)
                _state.update { it.copy(offers = it.offers - errandId) }
                onDone(true)
            } catch (e: ApiException) {
                _messages.tryEmit(e.message)
                loadOffers(errandId)
                onDone(false)
            }
        }
    }

    /** The customer confirms the rider finished. Allowed only on the final leg. */
    fun confirmDone(id: String) = act { session.api.confirmErrand(id.toLong()) }

    /** Calls the errand off with a reason. [onDone] is told whether it worked. */
    fun cancel(id: String, reason: String, onDone: (Boolean) -> Unit = {}) =
        act(onDone) { session.api.cancelErrand(id.toLong(), CancelErrand(reason)) }

    /** Rates the rider of a finished errand. [onDone] is told whether it worked. */
    fun review(id: String, rating: Int, comment: String, onDone: (Boolean) -> Unit) =
        act(onDone) { session.api.review(id.toLong(), ReviewDto(rating, comment.ifBlank { null })) }

    /** Re-reads the errands now, e.g. on pull to refresh. */
    fun refreshNow() {
        viewModelScope.launch { refresh() }
    }

    private suspend fun refresh() {
        try {
            val errands = apiCall { session.api.errands() }
                .map { it.toErrand() }
                .filter { ridesEnabled || !it.category.isRide }
            _state.update { it.copy(errands = errands, loading = false, problem = null) }
            watchedOffers?.let { loadOffers(it) }
        } catch (e: ApiException) {
            // Offline with errands on screen: keep showing them rather than an error.
            _state.update { it.copy(loading = false, problem = if (it.errands.isEmpty()) e.message else null) }
        }
    }

    private suspend fun loadOffers(errandId: String) {
        try {
            val offers = apiCall { session.api.offers(errandId.toLong()) }.map { it.toOffer() }
            _state.update { state ->
                state.copy(
                    offers = state.offers + (errandId to offers),
                    errands = state.errands.map { if (it.id == errandId) it.copy(offerCount = offers.size) else it },
                )
            }
        } catch (_: ApiException) {
            // The next poll tries again; the list keeps what it had.
        }
    }

    private suspend fun loadAreas() {
        try {
            val areas = apiCall { session.api.serviceAreas() }
            _state.update { it.copy(areas = areas) }
        } catch (_: ApiException) {
            // The form asks again when it opens.
        }
    }

    /** Loads the areas if the first try failed (the form needs them). */
    fun ensureAreas() {
        if (_state.value.areas.isEmpty()) viewModelScope.launch { loadAreas() }
    }

    private fun act(onDone: (Boolean) -> Unit = {}, call: suspend () -> ErrandDto) {
        viewModelScope.launch {
            try {
                replace(apiCall { call() })
                onDone(true)
            } catch (e: ApiException) {
                _messages.tryEmit(e.message)
                refresh()
                onDone(false)
            }
        }
    }

    private fun replace(dto: ErrandDto) {
        val errand = dto.toErrand()
        _state.update { state ->
            state.copy(errands = state.errands.map { if (it.id == errand.id) errand else it })
        }
    }

    private companion object {
        const val POLL_MS = 8_000L
        const val POLL_LIVE_MS = 30_000L
        const val CLOCK_TICK_MS = 30_000L
    }
}
