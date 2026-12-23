package com.patulod.customer

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.patulod.core.auth.Session
import com.patulod.core.auth.SessionState
import com.patulod.core.database.ErrandCache
import com.patulod.core.network.UserDto
import com.patulod.customer.di.RidesEnabled
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import com.patulod.core.model.Errand
import com.patulod.core.model.ErrandRules
import com.patulod.core.model.GeoPoint
import com.patulod.core.model.MAX_PHOTOS_PER_KIND
import com.patulod.core.model.Offer
import com.patulod.core.model.PhotoKind
import com.patulod.core.model.RiderProfile
import com.patulod.core.network.AcceptOffer
import com.patulod.core.network.ApiException
import com.patulod.core.network.CancelErrand
import com.patulod.core.network.ErrandDto
import com.patulod.core.network.NewErrand
import com.patulod.core.network.PinDto
import com.patulod.core.network.ReviewDto
import com.patulod.core.network.ServiceAreaDto
import com.patulod.core.network.apiCall
import com.patulod.core.network.toErrand
import com.patulod.core.network.toOffer
import com.patulod.core.network.toProfile
import com.patulod.core.network.toRules
import com.patulod.core.network.toSavedPlace
import com.patulod.core.network.NewSavedPlace
import com.patulod.core.model.SavedPlace
import com.patulod.feature.photos.Photo
import com.patulod.feature.photos.addErrandPhoto
import com.patulod.feature.photos.preparePhoto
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
    /** The areas Komyuter serves, for the post-errand form. */
    val areas: List<ServiceAreaDto> = emptyList(),
    /** The fee suggestion's rates and the item limits: the app's own until the API answers. */
    val rules: ErrandRules = ErrandRules(),
    /** The first load is still under way. */
    val loading: Boolean = true,
    /** Why nothing could be loaded, shown until a load works. */
    val problem: String? = null,
    /** Photos picked in the post form, sent once the errand is posted. */
    val draftPhotos: List<Photo> = emptyList(),
    /** A picked photo is being read and shrunk. */
    val preparingPhoto: Boolean = false,
    /** The errand a photo is being sent to right now, if any. */
    val uploadingTo: String? = null,
    /** Riders' profiles opened from offer cards, by rider id. */
    val riderProfiles: Map<String, RiderProfile> = emptyMap(),
    /** Entries in the in-app history the customer hasn't seen. */
    val unreadNotices: Int = 0,
    /** Places the customer keeps, for one-tap stops in the post form. */
    val savedPlaces: List<SavedPlace> = emptyList(),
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
 * The customer app's state, read from the Komyuter API.
 *
 * Live events from Reverb (a new offer, a rider's step) make it re-read at
 * once. It also re-reads on a timer, often while the live connection is down
 * and rarely while it is up, so nothing is missed. Screens read [state] and
 * call these methods only.
 */
@HiltViewModel
class CustomerViewModel @Inject constructor(
    private val session: Session,
    private val live: Live,
    private val cache: ErrandCache,
    @RidesEnabled private val ridesEnabled: Boolean,
) : ViewModel() {

    /** The signed-in customer this view model serves; it is keyed by their id. */
    private val user: UserDto? = (session.state.value as? SessionState.SignedIn)?.user

    private val _state = MutableStateFlow(CustomerUiState(customerName = user?.name.orEmpty(), ridesEnabled = ridesEnabled))
    val state: StateFlow<CustomerUiState> = _state.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)

    /** Short messages for the snackbar: failures, and what just happened. */
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private var polling: Job? = null

    /**
     * Counts errands replaced from an action's answer. A re-read that began
     * before one of them is older than what is on screen, so it is dropped;
     * the next one catches up.
     */
    private var errandEdits = 0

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
        viewModelScope.launch { loadRules() }
        viewModelScope.launch { showCached() }
        loadSavedPlaces()
        viewModelScope.launch {
            live.events.collect { event ->
                when (event) {
                    // A message changes the errand's unread count.
                    is LiveEvent.ErrandChanged, is LiveEvent.OfferChanged, is LiveEvent.MessageSent, LiveEvent.Reconnected -> refresh()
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
     * Posts an errand, then sends the photos picked for it. [key] stays the
     * same for every retry of the same form, so a retry after a dropped
     * connection never posts it twice. [onDone] gets the new errand's id, or
     * the failure to show on the form. A photo that doesn't go up doesn't undo
     * the post: the customer hears so and can add it from the errand.
     */
    fun post(body: NewErrand, key: String, onDone: (Result<String>) -> Unit) {
        viewModelScope.launch {
            val posted = try {
                apiCall { session.api.postErrand(key, body) }.toErrand()
            } catch (e: ApiException) {
                onDone(Result.failure(e))
                return@launch
            }
            errandEdits++
            _state.update { state -> state.copy(errands = listOf(posted) + state.errands.filterNot { it.id == posted.id }) }

            val photos = _state.value.draftPhotos.take(MAX_PHOTOS_PER_KIND)
            var failed = 0
            for (photo in photos) {
                try {
                    replace(session.addErrandPhoto(posted.id, PhotoKind.Reference, photo))
                } catch (_: ApiException) {
                    failed++
                }
            }
            _state.update { it.copy(draftPhotos = emptyList()) }
            if (failed > 0) {
                _messages.tryEmit(
                    if (failed == 1) "One photo didn't go up. Add it again from the errand." else "$failed photos didn't go up. Add them again from the errand.",
                )
            }
            onDone(Result.success(posted.id))
        }
    }

    /** Adds a photo to the post form, read and shrunk off the main thread. */
    fun addDraftPhoto(context: Context, uri: Uri) {
        _state.update { it.copy(preparingPhoto = true) }
        viewModelScope.launch {
            try {
                val photo = preparePhoto(context.applicationContext, uri)
                _state.update { it.copy(draftPhotos = (it.draftPhotos + photo).take(MAX_PHOTOS_PER_KIND)) }
            } catch (_: Exception) {
                _messages.tryEmit("Couldn't read that photo. Try another one.")
            } finally {
                _state.update { it.copy(preparingPhoto = false) }
            }
        }
    }

    fun removeDraftPhoto(index: Int) {
        _state.update { state -> state.copy(draftPhotos = state.draftPhotos.filterIndexed { i, _ -> i != index }) }
    }

    /** A new post form starts without photos. */
    fun clearDraftPhotos() {
        _state.update { it.copy(draftPhotos = emptyList()) }
    }

    /** Adds a reference photo to an errand still open for offers. */
    fun addReferencePhoto(context: Context, errandId: String, uri: Uri) {
        _state.update { it.copy(uploadingTo = errandId) }
        viewModelScope.launch {
            try {
                val photo = preparePhoto(context.applicationContext, uri)
                replace(session.addErrandPhoto(errandId, PhotoKind.Reference, photo))
            } catch (e: ApiException) {
                _messages.tryEmit(e.message)
            } catch (_: Exception) {
                _messages.tryEmit("Couldn't read that photo. Try another one.")
            } finally {
                _state.update { it.copy(uploadingTo = null) }
            }
        }
    }

    /** Takes one of the customer's reference photos back off an open errand. */
    fun removePhoto(errandId: String, photoId: String, onDone: (Boolean) -> Unit = {}) =
        act(onDone) { session.api.deletePhoto(errandId.toLong(), photoId.toLong()) }

    /** Loads a rider's profile for the screen opened from their offer. */
    fun loadRiderProfile(riderId: String) {
        viewModelScope.launch {
            try {
                val profile = apiCall { session.api.riderProfile(riderId.toLong()) }.toProfile()
                _state.update { it.copy(riderProfiles = it.riderProfiles + (riderId to profile)) }
            } catch (e: ApiException) {
                _messages.tryEmit(e.message)
            }
        }
    }

    /** The conversation is open: its messages count as read here at once; the chat tells the API. */
    fun clearUnread(errandId: String) {
        errandEdits++
        _state.update { state ->
            state.copy(errands = state.errands.map { if (it.id == errandId) it.copy(unreadMessages = 0) else it })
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

    /**
     * The errand a tapped notification is about. The list on screen answers
     * when it has the errand and [ready] holds; otherwise it is re-read first,
     * since a push can be newer than the list (or the list not read yet).
     */
    suspend fun findForTap(id: String, ready: (Errand) -> Boolean = { true }): Errand? {
        _state.value.find(id)?.takeIf(ready)?.let { return it }
        refresh()
        return _state.value.find(id)
    }

    private suspend fun refresh() {
        val editsBefore = errandEdits
        try {
            val dtos = apiCall { session.api.errands() }
            val errands = dtos.map { it.toErrand() }.filter { ridesEnabled || !it.category.isRide }
            val unread = runCatching { apiCall { session.api.unreadNotifications(APP) }.unread }.getOrNull()
            if (editsBefore != errandEdits) return
            _state.update { it.copy(errands = errands, loading = false, problem = null, unreadNotices = unread ?: it.unreadNotices) }
            user?.id?.let { cache.write(it, ErrandCache.Scope.CustomerErrands, dtos) }
            watchedOffers?.let { loadOffers(it) }
        } catch (e: ApiException) {
            // Offline with errands on screen: keep showing them rather than an error.
            _state.update { it.copy(loading = false, problem = if (it.errands.isEmpty()) e.message else null) }
        }
    }

    /** The errands from the last visit, at once, until the API answers. */
    private suspend fun showCached() {
        val id = user?.id ?: return
        val cached = cache.read(id, ErrandCache.Scope.CustomerErrands).map { it.toErrand() }.filter { ridesEnabled || !it.category.isRide }
        if (cached.isEmpty()) return
        _state.update { if (it.errands.isEmpty()) it.copy(errands = cached, loading = false) else it }
    }

    /** The history was opened: nothing in it is unread any more. */
    fun clearUnreadNotices() {
        _state.update { it.copy(unreadNotices = 0) }
    }

    fun loadSavedPlaces() {
        viewModelScope.launch {
            try {
                val places = apiCall { session.api.savedPlaces() }.map { it.toSavedPlace() }
                _state.update { it.copy(savedPlaces = places) }
            } catch (_: ApiException) {
                // The post form simply shows no shortcuts; the places screen asks again.
            }
        }
    }

    /** Keeps a place. [onDone] gets null when it worked, or the field errors and message to show. */
    fun addSavedPlace(body: NewSavedPlace, onDone: (ApiException?) -> Unit) {
        viewModelScope.launch {
            try {
                val place = apiCall { session.api.addSavedPlace(body) }.toSavedPlace()
                _state.update { it.copy(savedPlaces = it.savedPlaces + place) }
                onDone(null)
            } catch (e: ApiException) {
                onDone(e)
            }
        }
    }

    fun deleteSavedPlace(id: String) {
        val before = _state.value.savedPlaces
        _state.update { state -> state.copy(savedPlaces = state.savedPlaces.filterNot { it.id == id }) }
        viewModelScope.launch {
            try {
                apiCall { session.api.deleteSavedPlace(id.toLong()) }
            } catch (e: ApiException) {
                _state.update { it.copy(savedPlaces = before) }
                _messages.tryEmit(e.message)
            }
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

    private suspend fun loadRules() {
        try {
            val rules = apiCall { session.api.errandRules() }.toRules()
            _state.update { it.copy(rules = rules) }
        } catch (_: ApiException) {
            // The app's own rates and limits do meanwhile; the API checks what is posted.
        }
    }

    /** Loads the areas if the first try failed (the form needs them), and the rules that go with them. */
    fun ensureAreas() {
        if (_state.value.areas.isNotEmpty()) return
        viewModelScope.launch { loadAreas() }
        viewModelScope.launch { loadRules() }
    }

    /** Someone wanted a place Komyuter doesn't serve. Only its town is counted; a miss is no loss. */
    fun countOutside(point: GeoPoint) {
        viewModelScope.launch {
            try {
                apiCall { session.api.countOutside(PinDto(point.latitude, point.longitude)) }
            } catch (_: ApiException) {
                // Nothing to tell anyone.
            }
        }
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
        errandEdits++
        val errand = dto.toErrand()
        _state.update { state ->
            state.copy(errands = state.errands.map { if (it.id == errand.id) errand else it })
        }
    }

    private companion object {
        /** This app's side of the in-app history. */
        const val APP = "customer"
        const val POLL_MS = 8_000L
        const val POLL_LIVE_MS = 30_000L
        const val CLOCK_TICK_MS = 30_000L
    }
}
