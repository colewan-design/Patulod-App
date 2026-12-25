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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.patulod.core.designsystem.BadgeDot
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
import com.patulod.core.designsystem.RouteStops
import com.patulod.core.designsystem.errand.ErrandCardHeader
import com.patulod.core.designsystem.errand.ErrandStatusChip
import com.patulod.core.designsystem.errand.dayLabel
import com.patulod.core.designsystem.errand.timeLabel
import com.patulod.core.model.Errand
import com.patulod.core.model.ErrandCopy
import com.patulod.core.model.ErrandStatus

/**
 * "Your errands": the ones customers chose this rider for, newest first, each
 * drawn like the reference's trip summary (what it was, when, the two stops,
 * what it paid). Tapping one opens its conversation. [loading] is true until
 * the list first arrives.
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
            .background(colors.page),
    ) {
        FrameTopBar(
            start = { CircleIconButton(PatulodIcons.Back, "Back", onBack) },
        ) { FrameTitle("Your errands") }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "top") { ListTop() }
            if (errands.isEmpty()) {
                item(key = "empty") {
                    if (loading) {
                        Text("Loading…", style = MaterialTheme.typography.bodyMedium, color = colors.inkSecondary)
                    } else {
                        EmptyList(
                            art = PatulodArt.Scooter,
                            title = "Nothing carried yet",
                            body = "Errands customers choose you for show up here, with what each one paid.",
                        )
                    }
                }
            }
            items(errands, key = { it.id }) { errand ->
                ErrandCard(
                    errand = errand,
                    onOpen = errand.customerName?.let { { onOpenChat(errand.id) } },
                    modifier = Modifier.animateItem(),
                )
            }
            item(key = "end") { ListEnd() }
        }
    }
}

@Composable
private fun ErrandCard(errand: Errand, onOpen: (() -> Unit)?, modifier: Modifier = Modifier) {
    val colors = PatulodTheme.colors
    val customer = errand.customerName?.substringBefore(' ')
    val unread = errand.unreadMessages
    val at = errand.completedAt ?: errand.postedAt
    OutlinedCard(modifier.fillMaxWidth(), onClick = onOpen) {
        ErrandCardHeader(
            category = errand.category,
            title = listOfNotNull(errand.category.label, customer?.let { "for $it" }).joinToString(" "),
            detail = "${errand.code} · ${at.dayLabel()}, ${at.timeLabel()}",
            amount = errand.agreedFee?.peso(),
            caption = when (errand.status) {
                ErrandStatus.Completed -> "Yours in full"
                ErrandStatus.Cancelled, ErrandStatus.Expired -> "Agreed ${ErrandCopy.feeWord(errand.category)}"
                else -> "Your ${ErrandCopy.feeWord(errand.category)}"
            },
        )
        RouteStops(riderStops(errand), Modifier.padding(top = 14.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(top = 12.dp),
        ) {
            ErrandStatusChip(errand)
            Spacer(Modifier.weight(1f))
            if (onOpen != null) {
                BadgeDot(visible = unread > 0, modifier = Modifier.padding(end = 6.dp))
                Text(
                    text = when {
                        unread == 1 -> "1 new message"
                        unread > 1 -> "$unread new messages"
                        errand.canMessage -> "Message $customer"
                        else -> "Read messages"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.ink,
                )
                Icon(
                    PatulodIcons.ChevronRight,
                    contentDescription = null,
                    tint = colors.ink,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
