package com.patulod.customer.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.patulod.core.designsystem.ChoiceChips
import com.patulod.core.designsystem.CircleIconButton
import com.patulod.core.designsystem.FrameTitle
import com.patulod.core.designsystem.FrameTopBar
import com.patulod.core.designsystem.IconDisc
import com.patulod.core.designsystem.MistCard
import com.patulod.core.designsystem.PatulodIcons
import com.patulod.core.designsystem.PatulodTheme
import com.patulod.core.designsystem.Radii
import com.patulod.core.designsystem.errand.ErrandStatusChip
import com.patulod.core.designsystem.errand.ageLabel
import com.patulod.core.designsystem.errand.icon
import com.patulod.core.model.Errand
import com.patulod.core.model.ErrandCopy
import com.patulod.customer.CustomerUiState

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
            .background(colors.frame),
    ) {
        FrameTopBar(
            start = { onBack?.let { CircleIconButton(PatulodIcons.Back, "Back", it) } },
        ) { FrameTitle("My errands") }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(topStart = Radii.sheet, topEnd = Radii.sheet))
                .background(colors.surface),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                ChoiceChips(
                    options = listOf("Going (${state.active.size})", "History (${state.history.size})"),
                    selected = tab,
                    onSelect = { tab = it },
                    modifier = Modifier.padding(bottom = 6.dp),
                )
            }
            if (shown.isEmpty()) {
                item {
                    Text(
                        text = when {
                            state.loading -> "Loading your errands…"
                            state.problem != null -> state.problem
                            tab == 0 -> "Nothing going right now. Post an errand and riders nearby will send offers."
                            else -> "Finished, cancelled and expired errands show up here."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkSecondary,
                    )
                }
            }
            items(shown, key = { it.id }) { errand ->
                Box(Modifier.animateItem()) { ErrandRow(errand, state, onClick = { onOpenErrand(errand.id) }) }
            }
        }
    }
}

@Composable
private fun ErrandRow(errand: Errand, state: CustomerUiState, onClick: () -> Unit) {
    val colors = PatulodTheme.colors
    MistCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconDisc(errand.category.icon, size = 40.dp)
            Column(
                Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp),
            ) {
                Text(
                    text = "${errand.pickup.label} → ${errand.dropoff.label}",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${ErrandCopy.title(errand)} · ${errand.postedAt.ageLabel(state.now)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary,
                )
            }
            ErrandStatusChip(errand)
        }
        Text(
            text = ErrandCopy.customerHeadline(errand),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.ink,
            modifier = Modifier.padding(top = 10.dp),
        )
    }
}
