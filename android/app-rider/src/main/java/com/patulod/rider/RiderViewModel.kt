package com.patulod.rider

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.patulod.core.auth.Session
import com.patulod.core.model.Errand
import com.patulod.core.model.Money
import com.patulod.core.model.sample.SampleData
import com.patulod.core.network.ApiException
import com.patulod.core.network.AvailabilityRequest
import com.patulod.core.network.UserDto
import com.patulod.core.network.apiCall
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDateTime

/** A quote this rider sent. The customer sees it beside the others and picks one. */
data class SentOffer(val fee: Money, val minutes: Int, val note: String)

data class RiderUiState(
    val riderName: String,
    /** The plan's Available / Unavailable toggle (§5.2). */
    val available: Boolean,
    /** Open errands nearby. Drop-off areas only; addresses arrive with an assignment. */
    val feed: List<Errand>,
    /** The errand this rider is carrying, if any. */
    val active: Errand?,
    /** Offers sent, by errand id. */
    val offers: Map<String, SentOffer>,
    val now: LocalDateTime,
) {
    fun findOpen(id: String?): Errand? = feed.firstOrNull { it.id == id }
}

/**
 * The rider app's state. Availability is real: it is read from the account
 * and saved through the API, which only approved riders may call. The feed,
 * offers and active errand are still held in memory over [SampleData] until
 * Phase 2; screens read [state] and call these methods only, so repositories
 * can replace the sample data without touching them.
 */
class RiderViewModel(ridesEnabled: Boolean, private val session: Session, user: UserDto) : ViewModel() {

    private val _state = MutableStateFlow(
        RiderUiState(
            riderName = user.name ?: SampleData.jun.name,
            available = user.rider?.isAvailable ?: false,
            // Ride requests appear only where the RIDES_ENABLED build flag is on.
            feed = SampleData.riderFeed.filter { ridesEnabled || !it.category.isRide },
            active = SampleData.riderActive,
            offers = emptyMap(),
            now = SampleData.now,
        ),
    )
    val state: StateFlow<RiderUiState> = _state.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 1)

    /** Short messages for the snackbar. */
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    /** Shows the change at once, saves it, and puts it back if the API says no. */
    fun setAvailable(available: Boolean) {
        val before = _state.value.available
        _state.update { it.copy(available = available) }
        viewModelScope.launch {
            try {
                val saved = apiCall { session.api.setAvailability(AvailabilityRequest(available)) }
                _state.update { it.copy(available = saved.isAvailable) }
            } catch (e: ApiException) {
                _state.update { it.copy(available = before) }
                _messages.tryEmit(e.message)
                // 403: no longer an approved rider (suspended). Re-reading the account shows why.
                if (e.status == 403) session.refresh()
            }
        }
    }

    /** Sends or replaces this rider's offer on an open errand. */
    fun sendOffer(errandId: String, fee: Money, minutes: Int, note: String) {
        _state.update { current ->
            if (current.findOpen(errandId) == null) return@update current
            current.copy(offers = current.offers + (errandId to SentOffer(fee, minutes, note)))
        }
    }

    /** Moves the active errand one step along. Does nothing once it is done. */
    fun advanceActive() {
        _state.update { current ->
            val active = current.active ?: return@update current
            val next = active.status.next ?: return@update current
            current.copy(active = active.copy(status = next))
        }
    }
}
