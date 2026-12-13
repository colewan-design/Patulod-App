package com.patulod.core.model

import com.patulod.core.model.ErrandStatus.Assigned
import com.patulod.core.model.ErrandStatus.Cancelled
import com.patulod.core.model.ErrandStatus.Completed
import com.patulod.core.model.ErrandStatus.DeliveringOrInProgress
import com.patulod.core.model.ErrandStatus.Expired
import com.patulod.core.model.ErrandStatus.OnTheWay
import com.patulod.core.model.ErrandStatus.Open
import com.patulod.core.model.ErrandStatus.PickedUpOrPurchased
import com.patulod.core.model.ErrandStatus.Reported

/**
 * The words each status is shown as, by category.
 *
 * Kept out of the UI on purpose. It is the one part of a tracking screen that
 * can be wrong in a way somebody acts on: a customer reading "On the way to
 * you" goes to the door. Both apps read these functions, so the customer and
 * the rider never describe the same errand differently, and the rules are
 * unit-tested.
 */
object ErrandCopy {

    /** "ride" or "errand", for titles and links: "Track ride", "Cancel this errand". */
    fun noun(category: ErrandCategory): String = if (category.isRide) "ride" else "errand"

    /** "Ride PT-1060", "Errand PT-1042". */
    fun title(errand: Errand): String =
        "${noun(errand.category).replaceFirstChar { it.uppercase() }} ${errand.code}"

    /** A ride has a fare and an errand has a fee. Either way it is the rider's own quote. */
    fun feeWord(category: ErrandCategory): String = if (category.isRide) "fare" else "fee"

    /** Where it ends: a ride's destination, an errand's drop-off. */
    fun dropoffLabel(category: ErrandCategory): String = if (category.isRide) "Destination" else "Drop-off"

    /** The short word in a status chip. */
    fun statusLabel(status: ErrandStatus, category: ErrandCategory): String = when (status) {
        Open -> "Open"
        Assigned -> "Assigned"
        OnTheWay -> "On the way"
        PickedUpOrPurchased -> when {
            category.isRide -> "Arrived"
            category.isPurchase -> "Bought"
            category.carriesToDropoff -> "Picked up"
            else -> "Started"
        }
        DeliveringOrInProgress -> when {
            category.isRide -> "Riding"
            category.carriesToDropoff -> "Delivering"
            else -> "In progress"
        }
        Completed -> "Done"
        Cancelled -> "Cancelled"
        Expired -> "Expired"
        Reported -> "Under review"
    }

    /** The customer's one-line answer to "where is my errand?". */
    fun customerHeadline(errand: Errand): String {
        val name = errand.rider?.firstName ?: "Your rider"
        val category = errand.category
        if (category.isRide) {
            return when (errand.status) {
                Open -> offersHeadline(errand.offerCount)
                Assigned -> "$name accepted your ride"
                OnTheWay -> "$name is on the way to pick you up"
                PickedUpOrPurchased -> "$name is at the pickup point"
                DeliveringOrInProgress -> "You're on your way"
                Completed -> "You've arrived"
                Cancelled -> "Ride cancelled"
                Expired -> "No rider was chosen in time"
                Reported -> "Under review by Komyuter"
            }
        }
        return when (errand.status) {
            Open -> offersHeadline(errand.offerCount)
            Assigned -> "$name accepted your errand"
            OnTheWay -> when {
                category.isPurchase -> "$name is heading to the store"
                category.carriesToDropoff -> "$name is heading to the pickup"
                else -> "$name is on the way"
            }
            PickedUpOrPurchased -> when {
                category.isPurchase -> "$name bought your items"
                category.carriesToDropoff -> "$name picked it up"
                else -> "$name has started"
            }
            DeliveringOrInProgress ->
                if (category.carriesToDropoff) "$name is on the way to you" else "$name is working on it"
            Completed -> "Errand done"
            Cancelled -> "Errand cancelled"
            Expired -> "No rider was chosen in time"
            Reported -> "Under review by Komyuter"
        }
    }

    /** The rider's one-line instruction: what to do next, and where. */
    fun riderHeadline(errand: Errand): String {
        val category = errand.category
        val store = errand.pickup.label
        val customer = errand.customerName?.substringBefore(' ') ?: "the customer"
        if (category.isRide) {
            return when (errand.status) {
                Open -> "Open for offers"
                Assigned -> "Pick up $customer at ${errand.pickup.label}"
                OnTheWay -> "On the way to $customer"
                PickedUpOrPurchased -> "Wait for $customer to get on"
                DeliveringOrInProgress -> "Riding to ${errand.dropoff.label}"
                Completed -> "Ride done. The whole fare is yours"
                Cancelled -> "Ride cancelled"
                Expired -> "Ride expired"
                Reported -> "Under review by Komyuter"
            }
        }
        return when (errand.status) {
            Open -> "Open for offers"
            Assigned -> if (category.isPurchase) "Head to $store to buy the items" else "Head to $store"
            OnTheWay -> "On the way to $store"
            PickedUpOrPurchased -> when {
                category.isPurchase -> "Items bought. Next, the drop-off"
                category.carriesToDropoff -> "Picked up. Next, the drop-off"
                else -> "Errand started"
            }
            DeliveringOrInProgress ->
                if (category.carriesToDropoff) "Delivering to $customer" else "Errand in progress"
            Completed -> "Errand done. The whole fee is yours"
            Cancelled -> "Errand cancelled"
            Expired -> "Errand expired"
            Reported -> "Under review by Komyuter"
        }
    }

    /**
     * The text on the rider's slide-to-confirm, written as the thing they
     * have just done. Null where the rider has no forward step.
     */
    fun riderSlideAction(status: ErrandStatus, category: ErrandCategory): String? = when (status) {
        Assigned -> "Slide when you head out"
        OnTheWay -> when {
            category.isRide -> "Slide when you're at the pickup"
            category.isPurchase -> "Slide when you've bought the items"
            category.carriesToDropoff -> "Slide when you've picked it up"
            else -> "Slide when you've started"
        }
        PickedUpOrPurchased -> when {
            category.isRide -> "Slide when your passenger is on board"
            category.carriesToDropoff -> "Slide when you're heading to the drop-off"
            else -> "Slide when it's under way"
        }
        DeliveringOrInProgress ->
            if (category.isRide) "Slide when you've dropped them off" else "Slide to confirm it's done"
        else -> null
    }

    /**
     * The customer may confirm completion once the rider is on the final leg.
     * Both parties can mark an errand done (plan §4, step 8).
     */
    fun customerCanConfirm(status: ErrandStatus): Boolean = status == DeliveringOrInProgress

    /** The text on the customer's slide-to-confirm. */
    fun customerConfirmAction(category: ErrandCategory): String =
        if (category.isRide) "Slide to confirm you've arrived" else "Slide to confirm it's done"

    /**
     * Which marker on the progress track is lit.
     *
     * Returns [ErrandStatus.TRACK]'s size for a completed errand, meaning
     * every marker is ticked, and null for statuses the track does not draw:
     * open, cancelled, expired and reported.
     */
    fun markerIndex(status: ErrandStatus): Int? = when (status) {
        Completed -> ErrandStatus.TRACK.size
        else -> ErrandStatus.TRACK.indexOf(status).takeIf { it >= 0 }
    }

    private fun offersHeadline(count: Int): String = when (count) {
        0 -> "Waiting for offers"
        1 -> "1 offer waiting"
        else -> "$count offers waiting"
    }
}
