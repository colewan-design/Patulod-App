package com.patulod.core.model

import com.patulod.core.model.sample.SampleData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ErrandPhotoTest {

    private val errand = SampleData.customerErrands.first { !it.category.isRide }
    private val now = SampleData.now

    private fun photos(kind: PhotoKind, count: Int) = List(count) { ErrandPhoto("${kind.wire}-$it", kind, now) }

    @Test
    fun pickupProofFromSettingOffUntilTheLastLegThenCompletion() {
        assertNull(errand.copy(status = ErrandStatus.Assigned).proofKindNow(now))
        assertEquals(PhotoKind.Pickup, errand.copy(status = ErrandStatus.OnTheWay).proofKindNow(now))
        assertEquals(PhotoKind.Pickup, errand.copy(status = ErrandStatus.PickedUpOrPurchased).proofKindNow(now))
        assertEquals(PhotoKind.Completion, errand.copy(status = ErrandStatus.DeliveringOrInProgress).proofKindNow(now))
    }

    @Test
    fun aCompletionPhotoCanFollowTheErrandByAnHourOnly() {
        val done = errand.copy(status = ErrandStatus.Completed, completedAt = now.minusMinutes(30))
        assertEquals(PhotoKind.Completion, done.proofKindNow(now))
        assertNull(done.copy(completedAt = now.minusMinutes(61)).proofKindNow(now))
        assertNull(done.copy(completedAt = null).proofKindNow(now))
    }

    @Test
    fun noMoreThanThreeOfAKindAndNoneOnRides() {
        val onTheWay = errand.copy(status = ErrandStatus.OnTheWay)
        assertNull(onTheWay.copy(photos = photos(PhotoKind.Pickup, MAX_PHOTOS_PER_KIND)).proofKindNow(now))
        // The customer's references don't use up the rider's proof.
        assertEquals(PhotoKind.Pickup, onTheWay.copy(photos = photos(PhotoKind.Reference, 3)).proofKindNow(now))
        assertNull(onTheWay.copy(category = ErrandCategory.Ride).proofKindNow(now))
    }

    @Test
    fun referenceAndProofPhotosAreToldApart() {
        val mixed = errand.copy(photos = photos(PhotoKind.Reference, 2) + photos(PhotoKind.Completion, 1))
        assertEquals(2, mixed.referencePhotos.size)
        assertEquals(listOf(PhotoKind.Completion), mixed.proofPhotos.map { it.kind })
    }

    @Test
    fun theStarBreakdownIsShownAsShares() {
        val rider = Rider(name = "Jun", phone = null, ratingAverage = 4.5, ratingCount = 4, completedErrands = 4, verified = true)
        val profile = RiderProfile(rider, ridingSince = null, breakdown = mapOf(5 to 3, 4 to 1, 3 to 0, 2 to 0, 1 to 0), reviews = emptyList())
        assertEquals(0.75f, profile.share(5))
        assertEquals(0f, profile.share(1))
        assertEquals(0f, profile.copy(breakdown = emptyMap()).share(5))
    }
}
