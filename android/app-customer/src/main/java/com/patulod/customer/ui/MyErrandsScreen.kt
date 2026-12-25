package com.patulod.customer.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.patulod.core.designsystem.BadgeDot
import com.patulod.core.designsystem.ChoiceChips
import com.patulod.core.designsystem.CircleIconButton
import com.patulod.core.designsystem.EmptyList
import com.patulod.core.designsystem.FrameTitle
import com.patulod.core.designsystem.FrameTopBar
import com.patulod.core.designsystem.ListEnd
import com.patulod.core.designsystem.OutlinedCard
import com.patulod.core.designsystem.PatulodArt
import com.patulod.core.designsystem.PatulodIcons
import com.patulod.core.designsystem.PatulodTheme
import com.patulod.core.designsystem.RouteStops
import com.patulod.core.designsystem.errand.ErrandCardHeader
import com.patulod.core.designsystem.errand.ErrandStatusChip
import com.patulod.core.designsystem.errand.ageLabel
import com.patulod.core.model.Errand
import com.patulod.core.model.ErrandCopy
import com.patulod.core.model.ErrandStatus
import com.patulod.customer.CustomerUiState
import java.time.LocalDateTime

/**
 * "My Errands" (plan §6): what's still going (open and in progress), then
 * the history of done, cancelled and expired ones. Tapping one follows it.
 */
@Composable
fun MyErrandsScreen(
    state: CustomerUiState,
    startOnHistory: Boolean,
    /** Null where the list is a tab of its own, with nothing to go back to. */
    onBack: (() -> Unit)?,
    onOpenErrand: (String) -> Unit,
) {
    val colors = PatulodTheme.colors
    var tab by rememberSaveable { mutableIntStateOf(if (startOnHistory) 1 else 0) }
    val shown = if (tab == 0) state.active else state.history

    Column(
        Modifier
            .fillMaxSize()
            .background(colors.page),
    ) {
        FrameTopBar(
            start = { onBack?.let { CircleIconButton(PatulodIcons.Back, "Back", it) } },
        ) { FrameTitle("My errands") }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "tabs") {
                ChoiceChips(
                    options = listOf("Going (${state.active.size})", "History (${state.history.size})"),
                    selected = tab,
                    onSelect = { tab = it },
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }
            if (shown.isEmpty()) {
                item(key = "empty") {
                    val waiting = if (state.loading) "Loading your errands…" else state.problem
                    when {
                        waiting != null -> Text(waiting, style = MaterialTheme.typography.bodyMedium, color = colors.inkSecondary)
                        tab == 0 -> EmptyList(
                            art = PatulodArt.Parcel,
                            title = "Nothing going right now",
                            body = "Post an errand and riders nearby will send offers.",
                        )
                        else -> EmptyList(
                            art = PatulodArt.Scooter,
                            title = "No past errands yet",
                            body = "Finished, cancelled and expired errands show up here.",
                        )
                    }
                }
            }
            items(shown, key = { it.id }) { errand ->
                ErrandCard(errand, state.now, onOpen = { onOpenErrand(errand.id) }, modifier = Modifier.animateItem())
            }
            item(key = "end") { ListEnd() }
        }
    }
}

/** One errand as the rider app draws its own: what it is, the agreed fee, the two stops, and the latest news. */
@Composable
private fun ErrandCard(errand: Errand, now: LocalDateTime, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val colors = PatulodTheme.colors
    val unread = errand.unreadMessages
    OutlinedCard(modifier.fillMaxWidth(), onClick = onOpen) {
        ErrandCardHeader(
            category = errand.category,
            title = errand.category.label,
            detail = "${errand.code} · ${errand.postedAt.ageLabel(now)}",
            amount = errand.agreedFee?.peso(),
            caption = "Agreed ${ErrandCopy.feeWord(errand.category)}",
        )
        RouteStops(stopsFor(errand), Modifier.padding(top = 14.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(top = 12.dp),
        ) {
            ErrandStatusChip(errand)
            Text(
                text = when {
                    unread == 1 -> "1 new message"
                    unread > 1 -> "$unread new messages"
                    // The chip has said it.
                    errand.status == ErrandStatus.Completed || errand.status == ErrandStatus.Cancelled -> ""
                    else -> ErrandCopy.customerHeadline(errand)
                },
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (unread > 0) FontWeight.SemiBold else null,
                color = colors.ink,
                textAlign = TextAlign.End,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp),
            )
            BadgeDot(visible = unread > 0, modifier = Modifier.padding(start = 6.dp))
            Icon(PatulodIcons.ChevronRight, contentDescription = null, tint = colors.ink, modifier = Modifier.size(18.dp))
        }
    }
}
