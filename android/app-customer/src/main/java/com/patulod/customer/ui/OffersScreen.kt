package com.patulod.customer.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.patulod.core.designsystem.Arrival
import com.patulod.core.designsystem.ArtImage
import com.patulod.core.designsystem.ChoiceChips
import com.patulod.core.designsystem.CircleButtonStyle
import com.patulod.core.designsystem.CircleIconButton
import com.patulod.core.designsystem.MapSheetScaffold
import com.patulod.core.designsystem.MapStatusPill
import com.patulod.core.designsystem.MapTopBar
import com.patulod.core.designsystem.PatulodArt
import com.patulod.core.designsystem.PatulodIcons
import com.patulod.core.designsystem.PatulodMotion
import com.patulod.core.designsystem.PatulodTextStyles
import com.patulod.core.designsystem.PatulodTheme
import com.patulod.core.designsystem.PersonRow
import com.patulod.core.designsystem.PlateBadge
import com.patulod.core.designsystem.PrimaryButton
import com.patulod.core.designsystem.Radii
import com.patulod.core.designsystem.SearchingBar
import com.patulod.core.designsystem.SecondaryButton
import com.patulod.core.designsystem.errand.art
import com.patulod.core.designsystem.errand.ratingLine
import com.patulod.core.designsystem.errand.vehicleKind
import com.patulod.core.designsystem.floating
import com.patulod.core.designsystem.rememberSettled
import com.patulod.core.maps.RouteMap
import com.patulod.core.motorcycle3d.MotorcycleArt
import com.patulod.core.motorcycle3d.rememberMotorcycleModel
import com.patulod.core.model.Errand
import com.patulod.core.model.ErrandCopy
import com.patulod.core.model.Offer
import com.patulod.feature.photos.UserAvatar

/**
 * Comparing riders' quotes (plan §5.1), after the reference's offer card:
 * the route stays on the map behind, and each offer is a card with the
 * rider, their rating and trips, their price and how soon, their note, and
 * its own accept button. Sort by price, speed or rating. Each card links to
 * the rider's profile and reviews.
 */
@Composable
fun OffersScreen(
    errand: Errand,
    offers: List<Offer>,
    onBack: () -> Unit,
    onAccept: (offer: Offer, onDone: (accepted: Boolean) -> Unit) -> Unit,
    onOpenRider: (riderId: String) -> Unit = {},
) {
    val colors = PatulodTheme.colors
    val ride = errand.category.isRide
    val feeWord = ErrandCopy.feeWord(errand.category)
    var sort by rememberSaveable { mutableIntStateOf(0) }
    var accepting by remember { mutableStateOf<String?>(null) }
    // Offers that arrive while the screen is open lift in; those already there just show.
    val settled = rememberSettled()
    val sorted = when (sort) {
        0 -> offers.sortedBy { it.fee }
        1 -> offers.sortedBy { it.minutes }
        else -> offers.sortedByDescending { it.rider.ratingAverage ?: 0.0 }
    }
    val cheapest = offers.minByOrNull { it.fee }?.id
    val soonest = offers.minByOrNull { it.minutes }?.id

    MapSheetScaffold(
        overlay = {
            MapTopBar(start = { CircleIconButton(PatulodIcons.Back, "Back", onBack, style = CircleButtonStyle.Paper) }) {
                MapStatusPill(
                    text = when (offers.size) {
                        0 -> "Waiting for offers"
                        1 -> "1 rider offered"
                        else -> "${offers.size} riders offered"
                    },
                    trailing = errand.suggestedBudget?.let { "You said ${it.peso()}" },
                )
            }
        },
        map = { modifier, obscuredTop, obscuredBottom ->
            RouteMap(
                pickup = errand.pickup.point,
                dropoff = errand.dropoff.point,
                modifier = modifier,
                obscuredTop = obscuredTop,
                obscuredBottom = obscuredBottom,
                description = "Route from ${errand.pickup.label} to ${errand.dropoff.label}",
            )
        },
        sheetMaxFraction = 0.72f,
    ) {
        Spacer(Modifier.height(16.dp))
        Text(
            text = if (offers.isEmpty()) "Waiting for offers" else "Choose your rider",
            style = MaterialTheme.typography.headlineMedium,
            color = colors.ink,
        )
        Text(
            text = "${errand.pickup.label} to ${errand.dropoff.label} · you pay your rider directly",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.inkSecondary,
            modifier = Modifier.padding(top = 2.dp),
        )
        if (offers.isEmpty()) {
            Spacer(Modifier.height(16.dp))
            SearchingBar()
            Text(
                text = "Riders nearby are looking at your ${ErrandCopy.noun(errand.category)}. Their offers show up here.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.inkSecondary,
                modifier = Modifier.padding(top = 12.dp),
            )
        } else {
            ChoiceChips(
                options = listOf("Lowest $feeWord", if (ride) "Soonest" else "Fastest", "Top rated"),
                selected = sort,
                onSelect = { sort = it },
                modifier = Modifier.padding(top = 16.dp, bottom = 4.dp),
            )
        }
        sorted.forEach { offer ->
            key(offer.id) {
                Arrival(animate = settled) {
                    OfferCard(
                        offer = offer,
                        ride = ride,
                        art = errand.category.art,
                        badge = when (offer.id) {
                            cheapest -> "Best price"
                            soonest -> if (ride) "Soonest pickup" else "Fastest"
                            else -> null
                        },
                        accepting = accepting == offer.id,
                        enabled = accepting == null,
                        onAccept = {
                            accepting = offer.id
                            onAccept(offer) { accepted -> if (!accepted) accepting = null }
                        },
                        onOpenRider = offer.rider.id?.let { id -> { onOpenRider(id) } },
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }
            }
        }
        Text(
            text = "Komyuter takes nothing from the price you agree.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.inkTertiary,
            modifier = Modifier.padding(top = 14.dp),
        )
    }
}

/** One rider's offer: who, how good, how much, how soon, a note, and the two buttons. */
@Composable
private fun OfferCard(
    offer: Offer,
    ride: Boolean,
    art: androidx.compose.ui.graphics.vector.ImageVector,
    badge: String?,
    accepting: Boolean,
    enabled: Boolean,
    onAccept: () -> Unit,
    onOpenRider: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val colors = PatulodTheme.colors
    val rider = offer.rider
    val shape = RoundedCornerShape(Radii.card)
    val outline by animateColorAsState(if (accepting) colors.ink else colors.line, PatulodMotion.change(), label = "accepting")
    Column(
        modifier
            .fillMaxWidth()
            .floating(shape, 2.dp)
            .clip(shape)
            .background(colors.surface)
            .border(if (accepting) 2.dp else 1.dp, outline, shape)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PersonRow(
                name = rider.name,
                detail = rider.ratingLine,
                avatar = { UserAvatar(rider.name, rider.avatarUrl, size = 52.dp) },
                verified = rider.verified,
                modifier = Modifier.weight(1f),
            )
            Column(horizontalAlignment = Alignment.End) {
                Text(offer.fee.peso(), style = PatulodTextStyles.money, color = colors.ink)
                badge?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onAccent,
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(colors.accent)
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 12.dp)) {
            Box(
                Modifier
                    .width(64.dp)
                    .height(40.dp),
                contentAlignment = Alignment.Center,
            ) {
                // The rider's own bike, in its colour, where Komyuter has it in 3D; for an errand
                // otherwise, the errand's picture as before.
                if (ride || rememberMotorcycleModel(rider.motorcycle, rider.year) != null) {
                    MotorcycleArt(rider.motorcycle, rider.year, rider.color)
                } else {
                    ArtImage(art)
                }
            }
            // Which bike to expect: make and model, colour, and its plate, before choosing.
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                Text(rider.vehicleKind, style = MaterialTheme.typography.titleSmall, color = colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    text = listOfNotNull(
                        rider.color,
                        if (ride) "at your pickup in ${offer.minutes} min" else "done in about ${offer.minutes} min",
                    ).joinToString(" · ").replaceFirstChar { it.uppercase() },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary,
                )
            }
            rider.plate?.let { PlateBadge(it, Modifier.padding(start = 8.dp), compact = true) }
        }
        offer.note?.let {
            Text(
                text = "“$it”",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.ink,
                modifier = Modifier
                    .padding(top = 12.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.mist)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 14.dp)) {
            if (onOpenRider != null) {
                SecondaryButton(text = "Profile", onClick = onOpenRider, modifier = Modifier.weight(1f))
            }
            Box(Modifier.weight(if (onOpenRider != null) 1.6f else 1f)) {
                PrimaryButton(
                    text = if (accepting) "Accepting…" else "Accept ${offer.fee.peso()}",
                    enabled = enabled,
                    onClick = onAccept,
                )
            }
        }
        Text(
            text = "You pay ${rider.firstName} directly, ${offer.fee.peso()} for this ${if (ride) "ride" else "errand"}.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.inkTertiary,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}
