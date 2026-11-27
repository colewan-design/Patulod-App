package com.patulod.rider.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.patulod.core.designsystem.ChipTone
import com.patulod.core.designsystem.CircleIconButton
import com.patulod.core.designsystem.FrameTitle
import com.patulod.core.designsystem.FrameTopBar
import com.patulod.core.designsystem.IconDisc
import com.patulod.core.designsystem.MistCard
import com.patulod.core.designsystem.PatulodTextStyles
import com.patulod.core.designsystem.PatulodTheme
import com.patulod.core.designsystem.PillButton
import com.patulod.core.designsystem.Radii
import com.patulod.core.designsystem.StatusChip
import com.patulod.core.designsystem.errand.icon
import com.patulod.rider.MyOffer

/**
 * "My offers" (plan §6): every recent quote and where it stands. A waiting
 * one can be withdrawn; changing it happens from the feed.
 */
@Composable
fun MyOffersScreen(
    offers: List<MyOffer>,
    onBack: () -> Unit,
    onWithdraw: (errandId: String) -> Unit,
) {
    val colors = PatulodTheme.colors
    Column(
        Modifier
            .fillMaxSize()
            .background(colors.frame),
    ) {
        FrameTopBar(
            start = { CircleIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onBack) },
        ) { FrameTitle("My offers") }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(topStart = Radii.sheet, topEnd = Radii.sheet))
                .background(colors.surface),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (offers.isEmpty()) {
                item {
                    Text(
                        text = "Offers you send show up here, with whether the customer chose you.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkSecondary,
                    )
                }
            }
            items(offers, key = { it.errand.id }) { mine ->
                OfferRow(mine, onWithdraw = { onWithdraw(mine.errand.id) })
            }
        }
    }
}

@Composable
private fun OfferRow(mine: MyOffer, onWithdraw: () -> Unit) {
    val colors = PatulodTheme.colors
    val errand = mine.errand
    val offer = mine.offer
    MistCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconDisc(errand.category.icon, size = 40.dp)
            Column(
                Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp),
            ) {
                Text("${errand.category.label} · ${errand.code}", style = MaterialTheme.typography.titleSmall, color = colors.ink)
                Text(
                    text = "${errand.pickup.address?.let { errand.pickup.label } ?: errand.pickup.area} → ${errand.dropoff.area}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(offer.fee.peso(), style = PatulodTextStyles.money, color = colors.ink)
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(top = 12.dp),
        ) {
            val (label, tone) = when (offer.status) {
                "pending" -> "Waiting for the customer" to ChipTone.Active
                "accepted" -> "Chosen: it's yours" to ChipTone.Done
                "declined" -> "Another rider was chosen" to ChipTone.Neutral
                "withdrawn" -> "You withdrew it" to ChipTone.Neutral
                else -> "Closed" to ChipTone.Neutral
            }
            StatusChip(label, tone)
            Spacer(Modifier.weight(1f))
            if (offer.isPending) PillButton("Withdraw", onWithdraw)
        }
    }
}
