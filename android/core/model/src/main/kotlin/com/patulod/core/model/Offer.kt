package com.patulod.core.model

import java.time.LocalDateTime

/**
 * A rider's quote on an open errand or ride (plan §4, step 3). The customer
 * compares the offers and accepts one.
 *
 * [minutes] is the rider's own estimate: how soon an errand will be done, or
 * how soon the rider can be at a ride's pickup point.
 */
data class Offer(
    val id: String,
    val errandId: String,
    val rider: Rider,
    val fee: Money,
    val minutes: Int,
    val note: String? = null,
)

/**
 * The customer accepts [offer]. The errand is assigned to that rider, and the
 * quoted fee becomes the recorded agreement (plan §4: one assignment per
 * request, the agreed fee kept as a snapshot).
 *
 * Returns null when the offer cannot be accepted: the errand is no longer
 * open, or the offer belongs to a different errand.
 */
fun Errand.accept(offer: Offer, now: LocalDateTime): Errand? {
    if (status != ErrandStatus.Open || offer.errandId != id) return null
    return copy(
        status = ErrandStatus.Assigned,
        rider = offer.rider,
        agreedFee = offer.fee,
        estimatedDoneAt = now.plusMinutes(offer.minutes.toLong()),
        offerCount = 0,
    )
}
