package com.patulod.core.model

import java.time.LocalDateTime
import java.util.Locale

/**
 * What a customer can ask a rider for: the MVP errand categories (plan §3)
 * and the motorcycle passenger ride.
 *
 * A ride runs through the same marketplace and lifecycle as an errand: riders
 * quote a fare, the customer chooses, and they settle directly. It is off in
 * release builds until transport authorization and insurance are verified
 * (stack.md §13); each app's `RIDES_ENABLED` build flag decides.
 */
enum class ErrandCategory(val wire: String, val label: String, val blurb: String) {
    Parcel("parcel", "Parcel", "Documents, forgotten items, small packages"),
    Pabili("pabili", "Pabili", "Groceries, OTC essentials, household items"),
    FoodPickup("food_pickup", "Food pickup", "Prepared food and restaurant takeout"),
    Queueing("queueing", "Queueing", "Hold a place in line or drop off papers"),
    Custom("custom", "Custom", "Describe it, and riders decide if they can help"),

    /** A passenger ride on the back of the rider's motorcycle, called "Patulod" in the app. */
    Ride("ride", "Patulod", "Motorcycle ride for one passenger"),
    ;

    /** The rider buys something with the customer's money before delivering it. */
    val isPurchase: Boolean get() = this == Pabili

    /** The errand ends with the rider carrying something to a drop-off. */
    val carriesToDropoff: Boolean get() = this == Parcel || this == Pabili || this == FoodPickup

    /** The rider carries a person, not a thing. */
    val isRide: Boolean get() = this == Ride

    companion object {
        /** The errand categories alone, for the "Start an errand" list. Rides have their own entry point. */
        val errands: List<ErrandCategory> get() = entries.filterNot { it.isRide }

        fun fromWire(value: String?): ErrandCategory? = entries.firstOrNull { it.wire == value }
    }
}

/**
 * Pabili: who pays for the goods first (plan §15.6). The customer says which
 * when posting, so riders know before they offer. A rider is never required
 * to spend their own money.
 */
enum class PurchaseFunding(val wire: String, val customerLabel: String, val riderLabel: String) {
    CustomerFirst("customer_first", "I'll send the money first", "Customer sends the money first"),
    RiderAdvance("rider_advance", "Rider pays, I repay on delivery", "You pay first, repaid at the drop-off"),
    ;

    companion object {
        fun fromWire(value: String?): PurchaseFunding? = entries.firstOrNull { it.wire == value }
    }
}

/** A position on the map, in WGS84 degrees. */
data class GeoPoint(val latitude: Double, val longitude: Double)

/**
 * One end of an errand.
 *
 * [address] is null while it is withheld. An open errand on the rider feed
 * shows the drop-off [area] only, never the street, the customer's name or
 * their number; those arrive with the assignment (plan §7, §9).
 *
 * [point] is withheld with the address: a pin is as exact as a street. It is
 * also null where nobody has placed the spot yet, such as a typed destination.
 */
data class Place(
    val label: String,
    val address: String?,
    val area: String,
    val landmark: String? = null,
    val point: GeoPoint? = null,
)

data class Rider(
    /** The account id, for opening their profile; null where the API didn't say. */
    val id: String? = null,
    val name: String,
    val phone: String?,
    val ratingAverage: Double?,
    val ratingCount: Int,
    val completedErrands: Int,
    val verified: Boolean,
    val vehicle: String? = null,
    /** "Honda Click 125i"; null until the rider has said. */
    val motorcycle: String? = null,
    /** "Red" */
    val color: String? = null,
    /** The model year; null until the rider has said. */
    val year: Int? = null,
    /** "NBC 1234", on an offer and once they carry the errand; null where it's withheld. */
    val plate: String? = null,
    /** Where the API serves their profile photo; null without one. */
    val avatarUrl: String? = null,
    /** Shown once assigned: they'd rather be messaged than called. */
    val prefersMessages: Boolean = false,
) {
    val firstName: String get() = name.substringBefore(' ')

    /** "★ 4.9 (128)", or "No ratings yet" rather than a misleading 0.0. */
    val ratingLabel: String
        get() = if (ratingAverage == null || ratingCount == 0) {
            "No ratings yet"
        } else {
            String.format(Locale.US, "★ %.1f (%d)", ratingAverage, ratingCount)
        }
}

data class Errand(
    val id: String,
    val code: String,
    val category: ErrandCategory,
    val status: ErrandStatus,
    val description: String,
    val pickup: Place,
    val dropoff: Place,
    val postedAt: LocalDateTime,
    val estimatedDoneAt: LocalDateTime? = null,
    /** When it was finished: the rider's last step or the customer's confirmation. */
    val completedAt: LocalDateTime? = null,
    /** The customer's optional suggestion. Riders still quote their own fee. */
    val suggestedBudget: Money? = null,
    /** The accepted offer's fee, recorded as an agreement snapshot. Null until a rider is chosen. */
    val agreedFee: Money? = null,
    /** Pabili only: the customer's money for the goods. Reimbursement, never rider earnings. */
    val purchaseBudget: Money? = null,
    /** Pabili only: who pays for the goods first. */
    val purchaseFunding: PurchaseFunding? = null,
    val itemCount: Int = 0,
    val offerCount: Int = 0,
    val distanceKm: Double? = null,
    val rider: Rider? = null,
    val customerName: String? = null,
    val customerPhone: String? = null,
    /** The assigned rider's view: the customer's photo, and whether they'd rather be messaged. */
    val customerAvatarUrl: String? = null,
    val customerPrefersMessages: Boolean = false,
    /** Informational only, e.g. "Cash" or "GCash". Komyuter does not verify transfers. */
    val paymentMethod: String? = null,
    /** While open: when it closes if no offer has been accepted. */
    val openUntil: LocalDateTime? = null,
    /** Why it was cancelled, and by whom: "customer", "rider", or "patulod" (an administrator, moderating). */
    val cancelReason: String? = null,
    val cancelledBy: String? = null,
    /** Done, and this person hasn't rated the other side yet. */
    val canReview: Boolean = false,
    /** The stars this person gave the other side, once they have. */
    val myRating: Int? = null,
    /** The conversation with the other side takes new messages. */
    val canMessage: Boolean = false,
    /** The other side's messages this person hasn't opened yet. */
    val unreadMessages: Int = 0,
    /** The customer's reference photos and, for its two sides, the rider's proof. Oldest first. */
    val photos: List<ErrandPhoto> = emptyList(),
) {
    /** What the customer showed riders: the item, the shelf, the queue. */
    val referencePhotos: List<ErrandPhoto> get() = photos.filter { it.kind == PhotoKind.Reference }

    /** The rider's proof of pickup and of completion. */
    val proofPhotos: List<ErrandPhoto> get() = photos.filter { it.kind != PhotoKind.Reference }

    /** Komyuter's administrators called it off, moderating. */
    val cancelledByPatulod: Boolean get() = status == ErrandStatus.Cancelled && cancelledBy == "patulod"

    /** Always zero. Komyuter takes no commission, booking fee or service fee. */
    val platformFee: Money get() = Money.Zero

    /** What the customer pays the rider directly: the fee plus any purchase reimbursement. */
    val totalToSettle: Money?
        get() = agreedFee?.let { fee -> fee + (purchaseBudget ?: Money.Zero) }

    /**
     * Where the rider is headed right now: the pickup until it is done, then
     * the drop-off. On a ride the rider stays at the pickup until the
     * passenger is on board. Null when nobody is carrying the errand.
     */
    val nextStop: Place?
        get() = when (status) {
            ErrandStatus.Assigned, ErrandStatus.OnTheWay -> pickup
            ErrandStatus.PickedUpOrPurchased -> if (category.isRide) pickup else dropoff
            ErrandStatus.DeliveringOrInProgress -> dropoff
            else -> null
        }
}

/** "88 Marcoville, Sto. Tomas, Baguio City": what to hand a maps app. Withheld addresses fall back to the label. */
val Place.mapsQuery: String
    get() = listOfNotNull(address ?: label, area).joinToString(", ")
