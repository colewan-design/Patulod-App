package com.patulod.core.model

import com.patulod.core.model.sample.SampleData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ErrandCopyTest {

    private val pabili = SampleData.customerErrands.first { it.category == ErrandCategory.Pabili }

    @Test
    fun purchaseErrandsSayBoughtRatherThanPickedUp() {
        assertEquals("Bought", ErrandCopy.statusLabel(ErrandStatus.PickedUpOrPurchased, ErrandCategory.Pabili))
        assertEquals("Picked up", ErrandCopy.statusLabel(ErrandStatus.PickedUpOrPurchased, ErrandCategory.Parcel))
        assertEquals("Started", ErrandCopy.statusLabel(ErrandStatus.PickedUpOrPurchased, ErrandCategory.Queueing))
    }

    @Test
    fun errandsWithoutADropoffAreInProgressRatherThanDelivering() {
        assertEquals("Delivering", ErrandCopy.statusLabel(ErrandStatus.DeliveringOrInProgress, ErrandCategory.FoodPickup))
        assertEquals("In progress", ErrandCopy.statusLabel(ErrandStatus.DeliveringOrInProgress, ErrandCategory.Custom))
    }

    @Test
    fun customerHeadlineNamesTheRider() {
        assertEquals("Jun is on the way to you", ErrandCopy.customerHeadline(pabili))
        assertEquals(
            "Jun bought your items",
            ErrandCopy.customerHeadline(pabili.copy(status = ErrandStatus.PickedUpOrPurchased)),
        )
    }

    @Test
    fun openErrandHeadlineCountsOffers() {
        val open = pabili.copy(status = ErrandStatus.Open, rider = null)
        assertEquals("Waiting for offers", ErrandCopy.customerHeadline(open.copy(offerCount = 0)))
        assertEquals("1 offer waiting", ErrandCopy.customerHeadline(open.copy(offerCount = 1)))
        assertEquals("3 offers waiting", ErrandCopy.customerHeadline(open.copy(offerCount = 3)))
    }

    @Test
    fun riderSlideWalksTheWholeLifecycle() {
        var status: ErrandStatus? = ErrandStatus.Assigned
        val seen = mutableListOf<ErrandStatus>()
        while (status != null) {
            seen += status
            if (status != ErrandStatus.Completed) {
                assertTrue(ErrandCopy.riderSlideAction(status, ErrandCategory.Pabili) != null)
            }
            status = status.next
        }
        assertEquals(ErrandStatus.TRACK, seen)
        assertNull(ErrandCopy.riderSlideAction(ErrandStatus.Completed, ErrandCategory.Pabili))
    }

    @Test
    fun markerIndexTicksEveryStepOnceDone() {
        assertEquals(0, ErrandCopy.markerIndex(ErrandStatus.Assigned))
        assertEquals(3, ErrandCopy.markerIndex(ErrandStatus.DeliveringOrInProgress))
        assertEquals(ErrandStatus.TRACK.size, ErrandCopy.markerIndex(ErrandStatus.Completed))
        assertNull(ErrandCopy.markerIndex(ErrandStatus.Open))
        assertNull(ErrandCopy.markerIndex(ErrandStatus.Cancelled))
    }

    @Test
    fun customerConfirmsOnlyOnTheFinalLeg() {
        assertTrue(ErrandCopy.customerCanConfirm(ErrandStatus.DeliveringOrInProgress))
        assertFalse(ErrandCopy.customerCanConfirm(ErrandStatus.OnTheWay))
        assertFalse(ErrandCopy.customerCanConfirm(ErrandStatus.Completed))
    }

    @Test
    fun theTotalNeverIncludesAPlatformFee() {
        assertEquals(Money.Zero, pabili.platformFee)
        assertEquals(Money.pesos(600), pabili.totalToSettle)
    }

    @Test
    fun theRiderFeedNeverCarriesTheCustomersAddressOrIdentity() {
        SampleData.riderFeed.forEach { errand ->
            assertNull(errand.dropoff.address)
            assertNull(errand.dropoff.point)
            assertNull(errand.customerName)
            assertNull(errand.customerPhone)
        }
    }

    @Test
    fun aRidesPickupIsWithheldOnTheFeedToo() {
        val rides = SampleData.riderFeed.filter { it.category.isRide }
        assertTrue(rides.isNotEmpty())
        rides.forEach {
            assertNull(it.pickup.address)
            assertNull(it.pickup.point)
        }
    }

    @Test
    fun everyErrandSomeoneIsCarryingCanBeMapped() {
        val carried = SampleData.customerErrands.filter { it.rider != null } + SampleData.riderActive
        carried.forEach { errand ->
            assertNotNull(errand.code, errand.pickup.point)
            assertNotNull(errand.code, errand.dropoff.point)
        }
    }

    @Test
    fun ridesAreWordedAsRides() {
        val ride = ErrandCategory.Ride
        assertEquals("Arrived", ErrandCopy.statusLabel(ErrandStatus.PickedUpOrPurchased, ride))
        assertEquals("Riding", ErrandCopy.statusLabel(ErrandStatus.DeliveringOrInProgress, ride))
        assertEquals("Slide when you're at the pickup", ErrandCopy.riderSlideAction(ErrandStatus.OnTheWay, ride))
        assertEquals("Slide when your passenger is on board", ErrandCopy.riderSlideAction(ErrandStatus.PickedUpOrPurchased, ride))
        assertEquals("Slide to confirm you've arrived", ErrandCopy.customerConfirmAction(ride))
        assertEquals("fare", ErrandCopy.feeWord(ride))
        assertEquals("Destination", ErrandCopy.dropoffLabel(ride))
    }

    @Test
    fun aRiderWaitsAtThePickupUntilThePassengerIsOnBoard() {
        val ride = SampleData.riderFeed.first { it.category.isRide }
        assertEquals(ride.pickup, ride.copy(status = ErrandStatus.PickedUpOrPurchased).nextStop)
        assertEquals(ride.dropoff, ride.copy(status = ErrandStatus.DeliveringOrInProgress).nextStop)
    }

    @Test
    fun rideIsNotListedAmongErrandCategories() {
        assertFalse(ErrandCategory.Ride in ErrandCategory.errands)
        assertEquals(ErrandCategory.entries.size - 1, ErrandCategory.errands.size)
    }

    @Test
    fun theRiderHeadsToThePickupThenTheDropoff() {
        val active = SampleData.riderActive
        assertEquals(active.pickup, active.nextStop)
        assertEquals(active.pickup, active.copy(status = ErrandStatus.OnTheWay).nextStop)
        assertEquals(active.dropoff, active.copy(status = ErrandStatus.PickedUpOrPurchased).nextStop)
        assertEquals(active.dropoff, active.copy(status = ErrandStatus.DeliveringOrInProgress).nextStop)
        assertNull(active.copy(status = ErrandStatus.Completed).nextStop)
    }

    @Test
    fun riderHeadlineSaysWhereToGo() {
        val active = SampleData.riderActive
        assertEquals("Head to Good Shepherd to buy the items", ErrandCopy.riderHeadline(active))
        assertEquals(
            "Delivering to Maria",
            ErrandCopy.riderHeadline(active.copy(status = ErrandStatus.DeliveringOrInProgress)),
        )
    }

    @Test
    fun mapsQueryNeverInventsAWithheldAddress() {
        val withheld = SampleData.riderFeed.first { it.category == ErrandCategory.Parcel }.dropoff
        assertEquals("Drop-off, Pico, La Trinidad", withheld.mapsQuery)
        assertEquals("88 Marcoville, Sto. Tomas, Baguio City", SampleData.riderActive.dropoff.mapsQuery)
    }

    @Test
    fun ratingLabelAvoidsAFakeZero() {
        assertEquals("No ratings yet", SampleData.jun.copy(ratingAverage = null, ratingCount = 0).ratingLabel)
        assertEquals("★ 4.9 (128)", SampleData.jun.ratingLabel)
    }
}
