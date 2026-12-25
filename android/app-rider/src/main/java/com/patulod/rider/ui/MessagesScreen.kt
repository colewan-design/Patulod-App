package com.patulod.rider.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.patulod.core.designsystem.BadgeDot
import com.patulod.core.designsystem.CircleIconButton
import com.patulod.core.designsystem.EmptyList
import com.patulod.core.designsystem.FrameTitle
import com.patulod.core.designsystem.FrameTopBar
import com.patulod.core.designsystem.ListEnd
import com.patulod.core.designsystem.PatulodArt
import com.patulod.core.designsystem.PatulodIcons
import com.patulod.core.designsystem.PatulodTheme
import com.patulod.core.designsystem.errand.ageLabel
import com.patulod.core.model.Errand
import com.patulod.core.model.ErrandCopy
import com.patulod.feature.photos.UserAvatar
import java.time.LocalDateTime

/**
 * The rider's conversations (plan §6, rider "Messages"): one per errand a
 * customer chose them for, newest first, the way the reference lists people:
 * a face, a name, a line under it, a hairline. A dot marks a customer's
 * message the rider hasn't read. [loading] is true until the list first arrives.
 */
@Composable
fun MessagesScreen(
    errands: List<Errand>,
    loading: Boolean,
    now: LocalDateTime,
    onOpenChat: (errandId: String) -> Unit,
    /** Null where the list is a tab of its own, with nothing to go back to. */
    onBack: (() -> Unit)? = null,
) {
    val colors = PatulodTheme.colors
    // A conversation needs somebody on the other side; the chat can't open without the customer's name.
    val conversations = errands.filter { it.customerName != null }

    Column(
        Modifier
            .fillMaxSize()
            .background(colors.page),
    ) {
        FrameTopBar(
            start = { onBack?.let { CircleIconButton(PatulodIcons.Back, "Back", it) } },
        ) { FrameTitle("Messages") }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
        ) {
            if (conversations.isEmpty()) {
                item(key = "empty") {
                    if (loading) {
                        Text(
                            text = "Loading…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.inkSecondary,
                            modifier = Modifier.padding(horizontal = 20.dp),
                        )
                    } else {
                        EmptyList(
                            art = PatulodArt.Scooter,
                            title = "No conversations yet",
                            body = "When a customer chooses your offer, you can message each other here.",
                            modifier = Modifier.padding(horizontal = 20.dp),
                        )
                    }
                }
            } else {
                item(key = "intro") {
                    Text(
                        text = "Each conversation stays open until a day after its errand ends.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkSecondary,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 8.dp),
                    )
                }
            }
            items(conversations, key = { it.id }) { errand ->
                ConversationRow(errand, now, onOpen = { onOpenChat(errand.id) }, modifier = Modifier.animateItem())
            }
            item(key = "end") { ListEnd() }
        }
    }
}

@Composable
private fun ConversationRow(errand: Errand, now: LocalDateTime, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val colors = PatulodTheme.colors
    val name = errand.customerName.orEmpty().substringBefore(' ').ifBlank { "Customer" }
    val unread = errand.unreadMessages
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClickLabel = "Open the conversation with $name", onClick = onOpen)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            UserAvatar(name, errand.customerAvatarUrl, size = 52.dp)
            BadgeDot(visible = unread > 0, modifier = Modifier.align(Alignment.TopEnd).offset(x = 2.dp, y = (-2).dp))
        }
        Column(
            Modifier
                .weight(1f)
                .padding(start = 14.dp),
        ) {
            Column(
                Modifier
                    .heightIn(min = 76.dp)
                    .padding(vertical = 12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (unread > 0) FontWeight.SemiBold else null,
                        color = colors.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = (errand.completedAt ?: errand.postedAt).ageLabel(now),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (unread > 0) colors.ink else colors.inkSecondary,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
                Text(
                    text = "${errand.category.label} · ${errand.code} · ${ErrandCopy.statusLabel(errand.status, errand.category)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = when {
                        unread == 1 -> "1 new message"
                        unread > 1 -> "$unread new messages"
                        errand.canMessage -> "Open for messages"
                        else -> "Conversation closed"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = if (unread > 0) FontWeight.SemiBold else null,
                    color = if (unread > 0) colors.ink else colors.inkTertiary,
                )
            }
            HorizontalDivider(color = colors.line)
        }
    }
}
