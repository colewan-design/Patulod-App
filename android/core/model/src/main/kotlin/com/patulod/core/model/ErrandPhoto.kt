package com.patulod.core.model

import java.time.LocalDateTime

/**
 * Why a photo is on an errand (plan §4, steps 1 and 7). The customer adds
 * [Reference] photos while it is open, and riders browsing see them. The
 * assigned rider adds [Pickup] and [Completion] proof, which only the
 * customer sees. Rides take no photos.
 */
enum class PhotoKind(val wire: String, val label: String) {
    Reference("reference", "Reference"),
    Pickup("pickup", "Proof of pickup"),
    Completion("completion", "Proof of completion"),
    ;

    companion object {
        fun fromWire(value: String?): PhotoKind? = entries.firstOrNull { it.wire == value }
    }
}

/** One photo on an errand. The image itself is fetched from the API by [id]. */
data class ErrandPhoto(val id: String, val kind: PhotoKind, val addedAt: LocalDateTime)

/** How many photos of each kind an errand can carry (`patulod.photos.max_per_kind`). */
const val MAX_PHOTOS_PER_KIND = 3

/** Minutes after finishing that a completion photo can still be added (`patulod.photos.completion_minutes_after`). */
const val COMPLETION_PHOTO_MINUTES = 60L

/**
 * Which proof the rider can add right now, or null when none: a pickup photo
 * from setting off until the drop-off, a completion photo on the last leg and
 * in the hour after finishing. Never on a ride, and never past the limit.
 */
fun Errand.proofKindNow(now: LocalDateTime): PhotoKind? {
    if (category.isRide) return null
    val kind = when (status) {
        ErrandStatus.OnTheWay, ErrandStatus.PickedUpOrPurchased -> PhotoKind.Pickup
        ErrandStatus.DeliveringOrInProgress -> PhotoKind.Completion
        ErrandStatus.Completed -> PhotoKind.Completion.takeIf {
            completedAt?.plusMinutes(COMPLETION_PHOTO_MINUTES)?.isAfter(now) == true
        } ?: return null
        else -> return null
    }
    return kind.takeIf { k -> photos.count { it.kind == k } < MAX_PHOTOS_PER_KIND }
}
