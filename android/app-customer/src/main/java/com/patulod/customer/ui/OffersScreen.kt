package com.patulod.customer.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.patulod.feature.photos.UserAvatar
import com.patulod.core.designsystem.ChipTone
import com.patulod.core.designsystem.ChoiceChips
import com.patulod.core.designsystem.CircleIconButton
import com.patulod.core.designsystem.FrameTitle
import com.patulod.core.designsystem.FrameTopBar
import com.patulod.core.designsystem.PatulodTextStyles
import com.patulod.core.designsystem.PatulodTheme
import com.patulod.core.designsystem.PrimaryButton
import com.patulod.core.designsystem.Radii
import com.patulod.core.designsystem.StatusChip
import com.patulod.core.model.Errand
import com.patulod.core.model.ErrandCopy
import com.patulod.core.model.Offer

/**
 * Comparing riders' quotes (plan §5.1): price, rating, completed count,
 * verified status and their note. Tapping a card selects it; the one filled
 * button at the bottom accepts the selected offer. Each card links to the
 * rider's profile and reviews.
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
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var accepting by remember { mutableStateOf(false) }
    val sorted = when (sort) {
        0 -> offers.sortedBy { it.fee }
        1 -> offers.sortedBy { it.minutes }
        else -> offers.sortedByDescending { it.rider.ratingAverage ?: 0.0 }
    }
    val selected = offers.firstOrNull { it.id == selectedId }

    Column(
        Modifier
            .fillMaxSize()
            .background(colors.frame),
    ) {
        FrameTopBar(
            start = { CircleIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onBack) },
        ) { FrameTitle("Offers") }

        Column(
            Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(topStart = Radii.sheet, topEnd = Radii.sheet))
                .background(colors.surface),
        ) {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .selectableGroup(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    Text(
                        text = when (offers.size) {
                            0 -> "Waiting for offers"
                            1 -> "1 rider offered"
                            else -> "${offers.size} riders offered"
                        },
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.ink,
                    )
                    Text(
                        text = "${ErrandCopy.title(errand)} · ${errand.pickup.label} to ${errand.dropoff.label}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkSecondary,
                    )
                    if (offers.isNotEmpty()) {
                        ChoiceChips(
                            options = listOf("Lowest $feeWord", if (ride) "Soonest" else "Fastest", "Top rated"),
                            selected = sort,
                            onSelect = { sort = it },
                            modifier = Modifier.padding(top = 16.dp),
                        )
                    }
                }
                if (offers.isEmpty()) {
                    item {
                        Text(
                            text = "Riders nearby are looking at your ${ErrandCopy.noun(errand.category)}. Their offers show up here.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.inkSecondary,
                        )
                    }
                }
                items(sorted, key = { it.id }) { offer ->
                    OfferCard(
                        offer = offer,
                        ride = ride,
                        selected = offer.id == selectedId,
                        onSelect = { selectedId = offer.id },
                        onOpenRider = offer.rider.id?.let { id -> { onOpenRider(id) } },
                    )
                }
            }

            Column(
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            ) {
                PrimaryButton(
                    text = when {
                        accepting -> "Accepting…"
                        selected != null -> "Accept ${selected.rider.firstName}'s offer · ${selected.fee.peso()}"
                        else -> "Choose an offer"
                    },
                    enabled = selected != null && !accepting,
                    onClick = {
                        selected?.let { offer ->
                            accepting = true
                            onAccept(offer) { accepted ->
                                accepting = false
                                if (!accepted) selectedId = null
                            }
                        }
                    },
                )
                Text(
                    text = "You pay ${selected?.rider?.firstName ?: "your rider"} directly. Komyuter takes nothing.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkTertiary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun OfferCard(offer: Offer, ride: Boolean, selected: Boolean, onSelect: () -> Unit, onOpenRider: (() -> Unit)?) {
    val colors = PatulodTheme.colors
    val rider = offer.rider
    val shape = RoundedCornerShape(Radii.tile)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.mist)
            .border(2.dp, if (selected) colors.ink else Color.Transparent, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            UserAvatar(rider.name, rider.avatarUrl, size = 48.dp)
            Column(
                Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(rider.name, style = MaterialTheme.typography.titleSmall, color = colors.ink)
                    if (rider.verified) {
                        StatusChip("Verified", ChipTone.Active, Modifier.padding(start = 6.dp))
                    }
                }
                Text(
                    text = "${rider.ratingLabel} · ${rider.completedErrands} done",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary,
                )
                rider.vehicle?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(offer.fee.peso(), style = PatulodTextStyles.money, color = colors.ink)
                Text(
                    text = if (ride) "pickup in ${offer.minutes} min" else "done in ${offer.minutes} min",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary,
                )
            }
        }
        offer.note?.let {
            Spacer(Modifier.height(10.dp))
            Text("“$it”", style = MaterialTheme.typography.bodyMedium, color = colors.ink)
        }
        if (onOpenRider != null) {
            Text(
                text = "See ${rider.firstName}'s profile and reviews",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.ink,
                textDecoration = TextDecoration.Underline,
                modifier = Modifier
                    .padding(top = 10.dp)
                    .clip(RoundedCornerShape(Radii.chip))
                    .clickable(role = Role.Button, onClick = onOpenRider)
                    .padding(vertical = 4.dp),
            )
        }
    }
}
