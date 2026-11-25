package com.patulod.core.designsystem.errand

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.ShoppingBasket
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.patulod.core.designsystem.ChipTone
import com.patulod.core.designsystem.StatusChip
import com.patulod.core.model.Errand
import com.patulod.core.model.ErrandCategory
import com.patulod.core.model.ErrandCopy
import com.patulod.core.model.ErrandStatus
import java.time.Duration
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/*
 * The errand-aware pieces both apps share: a category's icon, a status's chip
 * colour, and how times are written. The words themselves come from
 * ErrandCopy in :core:model.
 */

val ErrandCategory.icon: ImageVector
    get() = when (this) {
        ErrandCategory.Parcel -> Icons.Filled.Inventory2
        ErrandCategory.Pabili -> Icons.Filled.ShoppingBasket
        ErrandCategory.FoodPickup -> Icons.Filled.Restaurant
        ErrandCategory.Queueing -> Icons.Filled.HourglassBottom
        ErrandCategory.Custom -> Icons.Filled.Checklist
        ErrandCategory.Ride -> Icons.Filled.TwoWheeler
    }

val ErrandStatus.chipTone: ChipTone
    get() = when (this) {
        ErrandStatus.Assigned,
        ErrandStatus.OnTheWay,
        ErrandStatus.PickedUpOrPurchased,
        ErrandStatus.DeliveringOrInProgress,
        -> ChipTone.Active
        ErrandStatus.Completed -> ChipTone.Done
        ErrandStatus.Open, ErrandStatus.Cancelled, ErrandStatus.Expired -> ChipTone.Neutral
        ErrandStatus.Reported -> ChipTone.Alert
    }

/** The status chip for an errand, worded for its category. */
@Composable
fun ErrandStatusChip(errand: Errand, modifier: Modifier = Modifier) {
    StatusChip(
        text = ErrandCopy.statusLabel(errand.status, errand.category),
        tone = errand.status.chipTone,
        modifier = modifier,
    )
}

private val dayFormat = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
private val timeFormat = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)

/** "25 Nov 2026" */
fun LocalDateTime.dayLabel(): String = format(dayFormat)

/** "3:05 PM" */
fun LocalDateTime.timeLabel(): String = format(timeFormat)

/** "Just now", "6 min ago", "2 h ago", or the date for anything older than a day. */
fun LocalDateTime.ageLabel(now: LocalDateTime): String {
    val minutes = Duration.between(this, now).toMinutes()
    return when {
        minutes < 1 -> "Just now"
        minutes < 60 -> "$minutes min ago"
        minutes < 24 * 60 -> "${minutes / 60} h ago"
        else -> dayLabel()
    }
}

/** "25 min" from now until [then], or null once it has passed. */
fun minutesUntil(now: LocalDateTime, then: LocalDateTime?): String? {
    if (then == null) return null
    val minutes = Duration.between(now, then).toMinutes()
    return when {
        minutes <= 0 -> null
        minutes < 60 -> "$minutes min"
        else -> "${minutes / 60} h ${minutes % 60} min"
    }
}

/**
 * Where to draw the rider on the route preview: only at a stop the rider has
 * confirmed reaching, never somewhere in between. The MVP has no live GPS, and
 * a dot halfway along a drawn route would read as a position it does not have.
 */
fun ErrandStatus.routeFraction(): Float? = when (this) {
    ErrandStatus.PickedUpOrPurchased -> 0f
    ErrandStatus.Completed -> 1f
    else -> null
}
