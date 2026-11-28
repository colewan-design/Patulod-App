package com.patulod.rider.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import com.patulod.core.designsystem.BadgeDot
import com.patulod.core.designsystem.ChipTone
import com.patulod.core.designsystem.CircleIconButton
import com.patulod.core.designsystem.FrameTitle
import com.patulod.core.designsystem.FrameTopBar
import com.patulod.core.designsystem.IconDisc
import com.patulod.core.designsystem.MistCard
import com.patulod.core.designsystem.PatulodTextStyles
import com.patulod.core.designsystem.PatulodTheme
import com.patulod.core.designsystem.Radii
import com.patulod.core.designsystem.StatusChip
import com.patulod.core.designsystem.errand.icon
import com.patulod.core.model.Errand
import com.patulod.core.model.ErrandCopy
import com.patulod.core.model.ErrandStatus

/**
 * The errands this rider was chosen for, newest first (plan §6, rider
 * "Messages"): the way back to a conversation after the errand ends, while
 * it is still open for a last word, and to what each one paid. A dot marks a
 * customer's message the rider hasn't read. [loading] is true until the list
 * first arrives.
 */
@Composable
fun RecentErrandsScreen(
    errands: List<Errand>,
    loading: Boolean,
    onBack: () -> Unit,
    onOpenChat: (errandId: String) -> Unit,
) {
    val colors = PatulodTheme.colors
    Column(
        Modifier
            .fillMaxSize()
            .background(colors.frame),
    ) {
        FrameTopBar(
            start = { CircleIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onBack) },
        ) { FrameTitle("Messages") }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(topStart = Radii.sheet, topEnd = Radii.sheet))
                .background(colors.surface),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Text("Your errands", style = MaterialTheme.typography.headlineMedium, color = colors.ink)
                Text(
                    text = if (errands.isEmpty() && !loading) {
                        "Conversations open when a customer chooses your offer. They show up here."
                    } else {
                        "Each errand's conversation stays open until a day after it ends."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkSecondary,
                )
            }
            if (errands.isEmpty() && loading) {
                item { Text("Loading…", style = MaterialTheme.typography.bodyMedium, color = colors.inkSecondary) }
            }
            items(errands, key = { it.id }) { errand ->
                ErrandRow(errand, onOpen = { onOpenChat(errand.id) })
            }
        }
    }
}

@Composable
private fun ErrandRow(errand: Errand, onOpen: () -> Unit) {
    val colors = PatulodTheme.colors
    val customer = errand.customerName?.substringBefore(' ') ?: "Customer"
    val unread = errand.unreadMessages
    MistCard(Modifier.fillMaxWidth(), onClick = onOpen) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box {
                IconDisc(errand.category.icon, size = 40.dp)
                if (unread > 0) BadgeDot(Modifier.align(Alignment.TopEnd))
            }
            Column(
                Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp),
            ) {
                Text(
                    text = "${errand.category.label} · ${errand.code}",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = when {
                        unread == 1 -> "$customer · 1 new message"
                        unread > 1 -> "$customer · $unread new messages"
                        errand.canMessage -> "$customer · open for messages"
                        else -> "$customer · conversation closed"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (unread > 0) colors.ink else colors.inkSecondary,
                )
            }
            errand.agreedFee?.let { Text(it.peso(), style = PatulodTextStyles.money, color = colors.ink) }
        }
        Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            StatusChip(
                text = ErrandCopy.statusLabel(errand.status, errand.category),
                tone = when {
                    errand.status == ErrandStatus.Completed -> ChipTone.Done
                    errand.status.isInProgress -> ChipTone.Active
                    else -> ChipTone.Neutral
                },
            )
            Spacer(Modifier.weight(1f))
        }
    }
}
