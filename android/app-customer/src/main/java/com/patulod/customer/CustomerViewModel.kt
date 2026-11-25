package com.patulod.customer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.patulod.core.model.Errand
import com.patulod.core.model.ErrandCategory
import com.patulod.core.model.ErrandCopy
import com.patulod.core.model.ErrandStatus
import com.patulod.core.model.Money
import com.patulod.core.model.Offer
import com.patulod.core.model.Place
import com.patulod.core.model.accept
import com.patulod.core.model.sample.SampleData
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDateTime

data class CustomerUiState(
    val customerName: String,
    val errands: List<Errand>,
    /** Riders' quotes on the customer's open errands and rides, by errand id. */
    val offers: Map<String, List<Offer>>,
    /** The clock the screens measure ages and estimates against. */
    val now: LocalDateTime,
    /** Passenger rides, behind the RIDES_ENABLED build flag. */
    val ridesEnabled: Boolean,
) {
    /** The errand the home card follows: the first one a rider is working on. */
    val current: Errand? get() = errands.firstOrNull { it.status.isInProgress }

    /** Everything not yet finished, open requests included. */
    val active: List<Errand> get() = errands.filterNot { it.status.isTerminal }

    fun find(id: String?): Errand? = errands.firstOrNull { it.id == id }

    fun offersFor(id: String): List<Offer> = offers[id].orEmpty()
}

/**
 * The customer app's state, held in memory over [SampleData] until the API
 * exists. The screens only read [state] and call these methods, so swapping
 * in a repository later does not touch them.
 */
class CustomerViewModel(private val ridesEnabled: Boolean) : ViewModel() {

    private var nextNumber = 1060

    private val _state = MutableStateFlow(
        SampleData.customerErrands
            .filter { ridesEnabled || !it.category.isRide }
            .let { errands ->
                CustomerUiState(
                    customerName = "Ana Reyes",
                    errands = errands,
                    offers = errands
                        .filter { it.status == ErrandStatus.Open && it.offerCount > 0 }
                        .associate { it.id to SampleData.offersFor(it) },
                    now = SampleData.now,
                    ridesEnabled = ridesEnabled,
                )
            },
    )
    val state: StateFlow<CustomerUiState> = _state.asStateFlow()

    /**
     * Posts a ride request and returns its id, or null when rides are off.
     * Nearby riders then send fare offers; the customer picks one.
     */
    fun requestRide(pickup: Place, destination: Place, notes: String, suggestedFare: Money?): String? {
        if (!ridesEnabled) return null
        val number = nextNumber++
        val ride = Errand(
            id = "e$number",
            code = "PT-$number",
            category = ErrandCategory.Ride,
            status = ErrandStatus.Open,
            description = notes.ifBlank { "One passenger" },
            pickup = pickup,
            dropoff = destination,
            postedAt = _state.value.now,
            suggestedBudget = suggestedFare,
            paymentMethod = "Cash",
        )
        _state.update { it.copy(errands = listOf(ride) + it.errands) }

        // Sample only: offers arrive a moment after posting, the way they will
        // over the network, so the waiting state is visible.
        viewModelScope.launch {
            delay(2_500)
            val offers = SampleData.offersFor(ride)
            _state.update { current ->
                current.copy(
                    errands = current.errands.map {
                        if (it.id == ride.id && it.status == ErrandStatus.Open) it.copy(offerCount = offers.size) else it
                    },
                    offers = current.offers + (ride.id to offers),
                )
            }
        }
        return ride.id
    }

    /** Accepts one rider's offer. The others lapse; the quoted fee becomes the agreement. */
    fun acceptOffer(errandId: String, offerId: String) {
        val current = _state.value
        val offer = current.offersFor(errandId).firstOrNull { it.id == offerId } ?: return
        val assigned = current.find(errandId)?.accept(offer, current.now) ?: return
        _state.update { state ->
            state.copy(
                errands = state.errands.map { if (it.id == errandId) assigned else it },
                offers = state.offers - errandId,
            )
        }
        playSampleRider(errandId)
    }

    /** The customer confirms the rider finished. Allowed only on the final leg. */
    fun confirmDone(id: String) {
        _state.update { current ->
            current.copy(
                errands = current.errands.map { errand ->
                    if (errand.id == id && ErrandCopy.customerCanConfirm(errand.status)) {
                        errand.copy(status = ErrandStatus.Completed)
                    } else {
                        errand
                    }
                },
            )
        }
    }

    /**
     * Sample only. Stands in for the status updates the rider's app will send
     * over Reverb: every few seconds the accepted errand moves one step, up to
     * the final leg, where the customer confirms it themselves.
     */
    private fun playSampleRider(id: String) {
        viewModelScope.launch {
            while (true) {
                delay(5_000)
                var moved = false
                _state.update { current ->
                    current.copy(
                        errands = current.errands.map { errand ->
                            val next = errand.status.next
                            if (errand.id == id && next != null && errand.status != ErrandStatus.DeliveringOrInProgress) {
                                moved = true
                                errand.copy(status = next)
                            } else {
                                errand
                            }
                        },
                    )
                }
                if (!moved) break
            }
        }
    }
}
