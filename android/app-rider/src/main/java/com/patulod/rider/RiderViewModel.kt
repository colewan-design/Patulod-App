package com.patulod.rider

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.patulod.core.auth.Session
import com.patulod.core.auth.SessionState
import com.patulod.core.database.AppPreferences
import com.patulod.core.database.ErrandCache
import com.patulod.rider.di.RidesEnabled
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import com.patulod.core.model.Errand
import com.patulod.core.model.ErrandCategory
import com.patulod.core.model.Money
import com.patulod.core.model.proofKindNow
import com.patulod.core.network.ApiException
import com.patulod.core.network.AvailabilityRequest
import com.patulod.core.network.CancelErrand
import com.patulod.core.network.ErrandStep
import com.patulod.core.network.OfferDto
import com.patulod.core.network.OfferTerms
import com.patulod.core.network.ReviewDto
import com.patulod.core.network.RiderStatus
import com.patulod.core.network.UserDto
import com.patulod.core.network.VehicleDto
import com.patulod.core.network.VehicleRequest
import com.patulod.core.network.apiCall
import com.patulod.core.network.toErrand
import com.patulod.core.network.toProfile
import com.patulod.core.network.ServiceAreaDto
import com.patulod.core.model.RiderProfile
import com.patulod.core.realtime.Live
import com.patulod.core.realtime.LiveEvent
import com.patulod.feature.photos.addErrandPhoto
import com.patulod.feature.photos.preparePhoto
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.LocalDateTime

/** A quote this rider sent. The customer sees it beside the others and picks one. */
data class SentOffer(
    val fee: Money,
    val minutes: Int,
    val note: String,
    /** pending, accepted, declined, withdrawn or expired. */
    val status: String = "pending",
) {
    val isPending: Boolean get() = status == "pending"
}

/** One of this rider's offers, with the errand as the rider may see it. */
data class MyOffer(val errand: Errand, val offer: SentOffer)

data class RiderUiState(
    val riderName: String,
    /** The plan's Available / Unavailable toggle (§5.2). */
    val available: Boolean,
    /** Open errands nearby. Drop-off areas only; addresses arrive with an assignment. */
    val feed: List<Errand> = emptyList(),
    /** The errand this rider is carrying, if any. */
    val active: Errand? = null,
    /** This rider's offers on the errands in the feed, by errand id. */
    val offers: Map<String, SentOffer> = emptyMap(),
    /** "My offers": every recent offer and where it stands. */
    val myOffers: List<MyOffer> = emptyList(),
    /** [myOffers] has been read at least once (it may be empty). */
    val myOffersLoaded: Boolean = false,
    /** The category the feed is narrowed to; null shows every category. */
    val filter: ErrandCategory? = null,
    /** Ride requests show only where the RIDES_ENABLED build flag is on. */
    val ridesEnabled: Boolean,
    val now: LocalDateTime = LocalDateTime.now(),
    /** The first load is still under way. */
    val loading: Boolean = true,
    /** Errands this rider was chosen for, newest first: the way back to their conversations. */
    val recent: List<Errand> = emptyList(),
    /** [recent] has been read at least once (it may be empty). */
    val recentLoaded: Boolean = false,
    /** A proof photo is on its way up. */
    val uploadingProof: Boolean = false,
    /** Entries in the in-app history the rider hasn't seen. */
    val unreadNotices: Int = 0,
    /** The service area the feed is narrowed to (a slug), from service settings; null is every area. */
    val area: String? = null,
    /** The areas Komyuter serves, for service settings and the feed's area line. */
    val areas: List<ServiceAreaDto> = emptyList(),
    /** This rider's own profile: stars, reviews, and what they earned. */
    val ownProfile: RiderProfile? = null,
    /** The motorcycle as customers see it (make and model, colour) and its plate; null until read. */
    val vehicle: VehicleDto? = null,
) {
    /** "Baguio City", the name of [area]; null for every area. */
    val areaName: String? get() = area?.let { slug -> areas.firstOrNull { it.slug == slug }?.name ?: slug }

    fun findOpen(id: String?): Errand? = feed.firstOrNull { it.id == id }

    /** The active errand or a recent one, for its conversation. */
    fun findCarried(id: String?): Errand? = active?.takeIf { it.id == id } ?: recent.firstOrNull { it.id == id }

    /** The errand being carried, then the earlier ones: every conversation this rider has. */
    val carried: List<Errand> get() = (listOfNotNull(active) + recent).distinctBy { it.id }

    /** Some customer wrote something this rider hasn't opened. */
    val hasUnread: Boolean get() = (active?.unreadMessages ?: 0) > 0 || recent.any { it.unreadMessages > 0 }
}

/**
 * The rider app's state, read from the Komyuter API: availability, the feed
 * of open errands, this rider's offers, and the errand they carry.
 *
 * Live events from Reverb (a new errand in the feed, the customer's choice)
 * make it re-read at once; a timer re-reads too, often while the live
 * connection is down and rarely while it is up. Screens read [state] and
 * call these methods only.
 */
@HiltViewModel
class RiderViewModel @Inject constructor(
    private val session: Session,
    private val live: Live,
    private val cache: ErrandCache,
    private val preferences: AppPreferences,
    @RidesEnabled private val ridesEnabled: Boolean,
) : ViewModel() {

    /** The signed-in rider this view model serves; it is keyed by their id. */
    private val user: UserDto? = (session.state.value as? SessionState.SignedIn)?.user

    private val _state = MutableStateFlow(
        RiderUiState(
            riderName = user?.name.orEmpty(),
            available = user?.rider?.isAvailable ?: false,
            ridesEnabled = ridesEnabled,
        ),
    )
    val state: StateFlow<RiderUiState> = _state.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)

    /** Short messages for the snackbar. */
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private var polling: Job? = null

    /**
     * Counts changes to [RiderUiState.active] made from an action's answer. A
     * re-read that began before one of them is older than what is on screen,
     * so it leaves the active errand alone.
     */
    private var activeEdits = 0

    /** The errand last announced as won: a live event and the timer can re-read at the same moment. */
    private var announced: String? = null

    init {
        viewModelScope.launch {
            while (isActive) {
                delay(CLOCK_TICK_MS)
                _state.update { it.copy(now = LocalDateTime.now()) }
            }
        }
        viewModelScope.launch { showCached() }
        viewModelScope.launch {
            // The server switches a rider off when their license expires.
            session.state.map { (it as? SessionState.SignedIn)?.user?.rider }
                .filter { it?.status == RiderStatus.Approved }
                .map { it?.isAvailable == true }
                .distinctUntilChanged()
                .drop(1)
                .collect { available -> _state.update { it.copy(available = available) } }
        }
        loadAreas()
        viewModelScope.launch {
            preferences.riderArea.collect { slug ->
                val changed = slug != _state.value.area
                _state.update { it.copy(area = slug) }
                if (changed) refresh()
            }
        }
        viewModelScope.launch {
            live.events.collect { event ->
                refresh()
                // A message only changes unread counts; everything else may change offers too.
                if (event !is LiveEvent.MessageSent && _state.value.myOffers.isNotEmpty()) loadMyOffers()
                if (_state.value.recent.isNotEmpty()) loadRecent()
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

    fun pause() {
        polling?.cancel()
        polling = null
    }

    /** Shows the change at once, saves it, and puts it back if the API says no. */
    fun setAvailable(available: Boolean) {
        val before = _state.value.available
        _state.update { it.copy(available = available) }
        viewModelScope.launch {
            try {
                val saved = apiCall { session.api.setAvailability(AvailabilityRequest(available)) }
                _state.update { it.copy(available = saved.isAvailable) }
                // The account keeps it too, so a later change made by the server shows as one.
                (session.state.value as? SessionState.SignedIn)?.user?.let { account ->
                    session.updated(account.copy(rider = account.rider?.copy(isAvailable = saved.isAvailable)))
                }
                refresh()
            } catch (e: ApiException) {
                _state.update { it.copy(available = before) }
                _messages.tryEmit(e.message)
                // 403: no longer an approved rider (suspended). 409: their license expired. The account says why.
                if (e.status == 403 || e.status == 409) session.refresh()
            }
        }
    }

    /** Narrows the feed to one category, or shows them all again with null. */
    fun setFilter(category: ErrandCategory?) {
        _state.update { it.copy(filter = category) }
        viewModelScope.launch { refresh() }
    }

    /** Sends this rider's offer, or changes a pending one. [onDone] is told whether it worked. */
    fun sendOffer(errandId: String, fee: Money, minutes: Int, note: String, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            try {
                val offer = apiCall {
                    session.api.sendOffer(errandId.toLong(), OfferTerms(fee.centavos, minutes, note.ifBlank { null }))
                }
                _state.update { it.copy(offers = it.offers + (errandId to offer.toSent())) }
                onDone(true)
            } catch (e: ApiException) {
                _messages.tryEmit(e.message)
                // Their license may have expired since the account was read.
                if (e.status == 409) session.refresh()
                refresh()
                onDone(false)
            }
        }
    }

    fun withdrawOffer(errandId: String, onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            try {
                val offer = apiCall { session.api.withdrawOffer(errandId.toLong()) }
                _state.update { state ->
                    state.copy(
                        offers = state.offers + (errandId to offer.toSent()),
                        myOffers = state.myOffers.map { if (it.errand.id == errandId) it.copy(offer = offer.toSent()) else it },
                    )
                }
                onDone(true)
            } catch (e: ApiException) {
                _messages.tryEmit(e.message)
                onDone(false)
            }
        }
    }

    /** Loads "My offers". */
    fun loadMyOffers() {
        viewModelScope.launch {
            try {
                val offers = apiCall { session.api.myOffers() }.mapNotNull { dto ->
                    dto.errand?.let { MyOffer(it.toErrand(), dto.toSent()) }
                }
                _state.update { it.copy(myOffers = offers, myOffersLoaded = true) }
            } catch (e: ApiException) {
                _state.update { it.copy(myOffersLoaded = true) }
                _messages.tryEmit(e.message)
            }
        }
    }

    /** Loads the errands this rider carried, for Messages and "Your errands". */
    fun loadRecent() {
        viewModelScope.launch { readRecent() }
    }

    private suspend fun readRecent() {
        try {
            val dtos = apiCall { session.api.riderErrands() }
            _state.update { it.copy(recent = dtos.map { dto -> dto.toErrand() }, recentLoaded = true) }
            user?.id?.let { cache.write(it, ErrandCache.Scope.RiderRecent, dtos) }
        } catch (e: ApiException) {
            _state.update { it.copy(recentLoaded = true) }
            _messages.tryEmit(e.message)
        }
    }

    /**
     * The errand a tapped notification is about, if this rider carries or
     * carried it; null for one they only offered on. Re-reads the active
     * errand and the recent ones first: the push is newer than both.
     */
    suspend fun findForTap(errandId: String): Errand? {
        refresh()
        readRecent()
        return _state.value.findCarried(errandId)
    }

    /**
     * Puts an errand that has ended on the active screen, the way one the
     * rider finishes stays there: how it ended, and the customer to rate.
     * Not while they carry another; returns whether it was put there.
     */
    fun holdEnded(errand: Errand): Boolean {
        if (!errand.status.isTerminal || _state.value.active?.status?.isTerminal == false) return false
        _state.update { it.copy(active = errand) }
        return true
    }

    /**
     * Sends a proof photo for the active errand: of pickup until the last
     * leg, then of completion. Optional, and only the customer sees it.
     */
    fun addProof(context: Context, uri: Uri) {
        val active = _state.value.active
        val kind = active?.proofKindNow(LocalDateTime.now())
        if (active == null || kind == null) return
        _state.update { it.copy(uploadingProof = true) }
        viewModelScope.launch {
            try {
                val photo = preparePhoto(context.applicationContext, uri)
                val updated = session.addErrandPhoto(active.id, kind, photo).toErrand()
                activeEdits++
                _state.update { it.copy(active = updated) }
                _messages.tryEmit("Photo sent. ${updated.customerName?.substringBefore(' ') ?: "The customer"} can see it now.")
            } catch (e: ApiException) {
                _messages.tryEmit(e.message)
            } catch (_: Exception) {
                _messages.tryEmit("Couldn't read that photo. Try again.")
            } finally {
                _state.update { it.copy(uploadingProof = false) }
            }
        }
    }

    /** The conversation is open: it counts as read here at once; the chat tells the API. */
    fun clearUnread(errandId: String) {
        activeEdits++
        _state.update { state ->
            state.copy(
                active = state.active?.let { if (it.id == errandId) it.copy(unreadMessages = 0) else it },
                recent = state.recent.map { if (it.id == errandId) it.copy(unreadMessages = 0) else it },
            )
        }
    }

    /** Re-reads now: the active errand, the feed, and the recent list if it is loaded. */
    fun refreshNow() {
        viewModelScope.launch {
            refresh()
            if (_state.value.recent.isNotEmpty()) loadRecent()
        }
    }

    /** Moves the active errand one step along. [onDone] is told whether it worked. */
    fun advanceActive(onDone: (Boolean) -> Unit) {
        val active = _state.value.active ?: return onDone(false)
        val next = active.status.next ?: return onDone(false)
        viewModelScope.launch {
            try {
                val moved = apiCall { session.api.advance(active.id.toLong(), ErrandStep(next.wire)) }.toErrand()
                activeEdits++
                _state.update { it.copy(active = moved) }
                onDone(true)
            } catch (e: ApiException) {
                _messages.tryEmit(e.message)
                refresh()
                onDone(false)
            }
        }
    }

    /** Rates the customer of the errand just finished. [onDone] is told whether it worked. */
    fun reviewActive(rating: Int, comment: String, onDone: (Boolean) -> Unit) {
        val active = _state.value.active ?: return onDone(false)
        viewModelScope.launch {
            try {
                val rated = apiCall { session.api.review(active.id.toLong(), ReviewDto(rating, comment.ifBlank { null })) }.toErrand()
                activeEdits++
                _state.update { it.copy(active = rated) }
                onDone(true)
            } catch (e: ApiException) {
                _messages.tryEmit(e.message)
                onDone(false)
            }
        }
    }

    /** Calls the active errand off with a reason, before pickup only. */
    fun cancelActive(reason: String, onDone: (Boolean) -> Unit) {
        val active = _state.value.active ?: return onDone(false)
        viewModelScope.launch {
            try {
                val cancelled = apiCall { session.api.cancelErrand(active.id.toLong(), CancelErrand(reason)) }.toErrand()
                activeEdits++
                _state.update { it.copy(active = cancelled) }
                onDone(true)
            } catch (e: ApiException) {
                _messages.tryEmit(e.message)
                refresh()
                onDone(false)
            }
        }
    }

    private suspend fun refresh() {
        val editsBefore = activeEdits
        try {
            val activeResponse = apiCall { session.api.activeErrand() }
            val active = activeResponse.body()?.toErrand()
            val current = _state.value
            // Chosen while the app is open: say so, rather than only swapping the home card.
            val newlyChosen = active?.takeIf { !current.loading && !it.status.isTerminal && it.id != current.active?.id && it.id != announced }
            newlyChosen?.let { chosen ->
                announced = chosen.id
                val customer = chosen.customerName?.substringBefore(' ') ?: "A customer"
                _messages.tryEmit("$customer chose your offer${chosen.agreedFee?.let { fee -> ": ${fee.peso()} is yours in full" }.orEmpty()}.")
            }
            val feed = if (current.available) {
                apiCall { session.api.feed(category = current.filter?.wire, area = current.area) }
                    .filter { ridesEnabled || it.category != ErrandCategory.Ride.wire }
            } else {
                emptyList()
            }
            val unread = runCatching { apiCall { session.api.unreadNotifications(APP) }.unread }.getOrNull()
            user?.id?.let { cache.write(it, ErrandCache.Scope.RiderActive, listOfNotNull(activeResponse.body())) }
            _state.update { state ->
                state.copy(
                    unreadNotices = unread ?: state.unreadNotices,
                    // A just-finished or just-cancelled errand stays on screen until the rider leaves it.
                    active = when {
                        editsBefore != activeEdits -> state.active
                        else -> active ?: state.active?.takeIf { it.status.isTerminal }
                    },
                    feed = feed.map { it.toErrand() },
                    offers = feed.mapNotNull { dto -> dto.myOffer?.let { dto.id.toString() to it.toSent() } }.toMap(),
                    loading = false,
                )
            }
        } catch (e: ApiException) {
            _state.update { it.copy(loading = false) }
            if (e.status == 403) session.refresh()
        }
    }

    /** The errand being carried and the recent list from the last visit, until the API answers. */
    private suspend fun showCached() {
        val id = user?.id ?: return
        val active = cache.read(id, ErrandCache.Scope.RiderActive).firstOrNull()?.toErrand()?.takeUnless { it.status.isTerminal }
        val recent = cache.read(id, ErrandCache.Scope.RiderRecent).map { it.toErrand() }
        _state.update { state ->
            state.copy(
                active = state.active ?: active,
                recent = state.recent.ifEmpty { recent },
            )
        }
    }

    /** The history was opened: nothing in it is unread any more. */
    fun clearUnreadNotices() {
        _state.update { it.copy(unreadNotices = 0) }
    }

    fun loadAreas() {
        if (_state.value.areas.isNotEmpty()) return
        viewModelScope.launch {
            try {
                val areas = apiCall { session.api.serviceAreas() }
                _state.update { it.copy(areas = areas) }
            } catch (_: ApiException) {
                // Settings asks again when it opens.
            }
        }
    }

    /** Loads this rider's own profile, with what they earned. */
    fun loadOwnProfile() {
        val id = user?.id ?: return
        viewModelScope.launch {
            try {
                val profile = apiCall { session.api.riderProfile(id) }.toProfile()
                _state.update { it.copy(ownProfile = profile) }
            } catch (e: ApiException) {
                _messages.tryEmit(e.message)
            }
        }
    }

    /** Reads the motorcycle and plate from this rider's application, for service settings. */
    fun loadVehicle() {
        viewModelScope.launch {
            try {
                apiCall { session.api.riderApplication() }.body()?.let { application ->
                    _state.update {
                        it.copy(vehicle = VehicleDto(application.vehicleModel, application.vehicleColor, application.vehicleYear, application.plateNumber))
                    }
                }
            } catch (_: ApiException) {
                // Settings still opens; the fields start empty.
            }
        }
    }

    /** Saves the make, model, year and colour customers see; [onDone] hears whether it worked. */
    fun saveVehicle(model: String, year: Int, color: String, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            try {
                val saved = apiCall { session.api.setVehicle(VehicleRequest(model.trim(), color.trim(), year)) }
                _state.update { it.copy(vehicle = saved) }
                onDone(true)
            } catch (e: ApiException) {
                _messages.tryEmit(e.fieldErrors.values.firstOrNull() ?: e.message)
                onDone(false)
            }
        }
    }

    /** Service settings: the area whose errands the feed shows; null for every area. */
    fun setArea(slug: String?) {
        viewModelScope.launch { preferences.setRiderArea(slug) }
    }

    /** Forgets a finished or cancelled errand once the rider has left its screen. */
    fun clearFinished() {
        _state.update { state -> state.copy(active = state.active?.takeUnless { it.status.isTerminal }) }
    }

    private fun OfferDto.toSent() = SentOffer(Money(fee), minutes, note.orEmpty(), status)

    private companion object {
        /** This app's side of the in-app history. */
        const val APP = "rider"
        const val POLL_MS = 8_000L
        const val POLL_LIVE_MS = 30_000L
        const val CLOCK_TICK_MS = 30_000L
    }
}
