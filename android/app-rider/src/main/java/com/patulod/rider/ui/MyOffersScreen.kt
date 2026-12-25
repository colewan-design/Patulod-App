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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.patulod.core.designsystem.ChipTone
import com.patulod.core.designsystem.CircleIconButton
import com.patulod.core.designsystem.EmptyList
import com.patulod.core.designsystem.FrameTitle
import com.patulod.core.designsystem.FrameTopBar
import com.patulod.core.designsystem.ListEnd
import com.patulod.core.designsystem.ListTop
import com.patulod.core.designsystem.OutlinedCard
import com.patulod.core.designsystem.PatulodArt
import com.patulod.core.designsystem.PatulodIcons
import com.patulod.core.designsystem.PatulodTheme
import com.patulod.core.designsystem.PillButton
import com.patulod.core.designsystem.ProblemLink
import com.patulod.core.designsystem.RouteStops
import com.patulod.core.designsystem.SectionHeader
import com.patulod.core.designsystem.StatusChip
import com.patulod.core.designsystem.errand.ErrandCardHeader
import com.patulod.core.designsystem.errand.ageLabel
import com.patulod.core.model.ErrandCopy
import com.patulod.rider.MyOffer
import java.time.LocalDateTime

/**
 * "My offers" (plan §6): every recent quote and where it stands, the ones
 * still waiting for a customer first. A waiting one can be withdrawn here;
 * changing it happens from the feed. The offer that won the errand being
 * carried opens it.
 */
@Composable
fun MyOffersScreen(
    offers: List<MyOffer>,
    loading: Boolean,
    now: LocalDateTime,
    /** The errand this rider carries now, if any: its winning offer opens it. */
    activeId: String?,
    /** Null where the list is a tab of its own, with nothing to go back to. */
    onBack: (() -> Unit)?,
    onWithdraw: (errandId: String) -> Unit,
    onOpenActive: () -> Unit,
    onFindErrands: () -> Unit,
) {
    val colors = PatulodTheme.colors
    val (waiting, earlier) = offers.partition { it.offer.isPending }

    Column(
        Modifier
            .fillMaxSize()
            .background(colors.page),
    ) {
        FrameTopBar(
            start = { onBack?.let { CircleIconButton(PatulodIcons.Back, "Back", it) } },
        ) { FrameTitle("My offers") }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // The list holds on to its first item when rows arrive above it; this one never moves,
            // so a new waiting offer shows at the top instead of above the screen.
            item(key = "top") { ListTop() }
            if (offers.isEmpty()) {
                item(key = "empty") {
                    if (loading) {
                        Text("Loading your offers…", style = MaterialTheme.typography.bodyMedium, color = colors.inkSecondary)
                    } else {
                        EmptyList(
                            art = PatulodArt.Parcel,
                            title = "No offers yet",
                            body = "Quote your price on an errand in your feed. It shows up here, with whether the customer chose you.",
                            action = "Find errands",
                            onAction = onFindErrands,
                        )
                    }
                }
            }
            if (waiting.isNotEmpty()) {
                item(key = "waiting") {
                    SectionHeader(
                        title = "Waiting for customers",
                        modifier = Modifier.animateItem(),
                    )
                }
                items(waiting, key = { it.errand.id }) { mine ->
                    OfferCard(mine, now, active = false, onWithdraw = { onWithdraw(mine.errand.id) }, onOpen = {}, modifier = Modifier.animateItem())
                }
            }
            if (earlier.isNotEmpty()) {
                item(key = "earlier") {
                    SectionHeader(
                        title = "Earlier",
                        modifier = Modifier
                            .animateItem()
                            .padding(top = if (waiting.isEmpty()) 0.dp else 12.dp),
                    )
                }
                items(earlier, key = { it.errand.id }) { mine ->
                    OfferCard(
                        mine = mine,
                        now = now,
                        active = mine.errand.id == activeId && mine.offer.status == "accepted",
                        onWithdraw = {},
                        onOpen = onOpenActive,
                        modifier = Modifier.animateItem(),
                    )
                }
            }
            item(key = "end") { ListEnd() }
        }
    }
}

/**
 * One quote as the reference draws a card: the category's drawing, the
 * errand's code and age, the fee quoted, the two stops, and where it stands.
 */
@Composable
private fun OfferCard(
    mine: MyOffer,
    now: LocalDateTime,
    /** This offer won the errand the rider is carrying now. */
    active: Boolean,
    onWithdraw: () -> Unit,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = PatulodTheme.colors
    val errand = mine.errand
    val offer = mine.offer
    val ride = errand.category.isRide
    OutlinedCard(modifier.fillMaxWidth(), onClick = if (active) onOpen else null) {
        ErrandCardHeader(
            category = errand.category,
            title = errand.category.label,
            detail = "${errand.code} · ${errand.postedAt.ageLabel(now)}",
            amount = offer.fee.peso(),
            caption = "Your ${ErrandCopy.feeWord(errand.category)}",
        )
        RouteStops(riderStops(errand), Modifier.padding(top = 14.dp))

        val terms = listOfNotNull(
            if (ride) "At the pickup in ${offer.minutes} min" else "Done within ${offer.minutes} min",
            offer.note.takeIf { it.isNotBlank() }?.let { "“$it”" },
        )
        Text(
            text = terms.joinToString(" · "),
            style = MaterialTheme.typography.bodySmall,
            color = colors.inkSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 10.dp),
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(top = 12.dp),
        ) {
            val (label, tone) = when (offer.status) {
                "pending" -> "Waiting for the ${if (ride) "passenger" else "customer"}" to ChipTone.Neutral
                "accepted" -> (if (active) "Chosen: you're on it" else "Chosen: it was yours") to ChipTone.Active
                "declined" -> "Another rider was chosen" to ChipTone.Neutral
                "withdrawn" -> "You withdrew it" to ChipTone.Neutral
                else -> "Closed" to ChipTone.Neutral
            }
            StatusChip(label, if (offer.status == "accepted" && !active) ChipTone.Done else tone)
            Spacer(Modifier.weight(1f))
            // Withdrawing undoes something, so it is a quiet link, not a button (design.md §5).
            when {
                offer.isPending -> ProblemLink("Withdraw", onWithdraw)
                active -> PillButton("Open", onOpen)
            }
        }
    }
}
