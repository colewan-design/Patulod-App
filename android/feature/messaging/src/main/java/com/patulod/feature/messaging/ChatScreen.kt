package com.patulod.feature.messaging

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.patulod.core.auth.Session
import com.patulod.core.realtime.Live
import com.patulod.core.designsystem.CircleButtonStyle
import com.patulod.core.designsystem.CircleIconButton
import com.patulod.core.designsystem.FrameTitle
import com.patulod.core.designsystem.FrameTopBar
import com.patulod.core.designsystem.PatulodTextField
import com.patulod.core.designsystem.PatulodTheme
import com.patulod.core.designsystem.Radii
import com.patulod.core.designsystem.errand.timeLabel

/**
 * The conversation about one errand, with [otherName] (a first name). Both
 * apps open it from the tracking screens. [canMessage] false shows it
 * read-only: the conversation closes a day after the errand ends.
 */
@Composable
fun ErrandChat(
    session: Session,
    live: Live,
    errandId: String,
    otherName: String,
    errandTitle: String,
    canMessage: Boolean,
    onBack: () -> Unit,
    onReport: (() -> Unit)? = null,
) {
    val viewModel: ChatViewModel = viewModel(key = "chat-$errandId") { ChatViewModel(session, live, errandId.toLong()) }
    LifecycleResumeEffect(viewModel) {
        viewModel.resume()
        onPauseOrDispose { viewModel.pause() }
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    ChatScreen(
        state = state,
        otherName = otherName,
        errandTitle = errandTitle,
        canMessage = canMessage,
        onSend = viewModel::send,
        onBack = onBack,
        onReport = onReport,
    )
}

@Composable
private fun ChatScreen(
    state: ChatUiState,
    otherName: String,
    errandTitle: String,
    canMessage: Boolean,
    onSend: (body: String, onSent: () -> Unit) -> Unit,
    onBack: () -> Unit,
    onReport: (() -> Unit)?,
) {
    val colors = PatulodTheme.colors
    var draft by rememberSaveable { mutableStateOf("") }

    Column(
        Modifier
            .fillMaxSize()
            .background(colors.frame),
    ) {
        FrameTopBar(
            start = { CircleIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onBack) },
            end = {
                if (onReport != null) CircleIconButton(Icons.Outlined.Flag, "Report or block $otherName", onReport)
            },
        ) { FrameTitle(otherName) }

        Column(
            Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(topStart = Radii.sheet, topEnd = Radii.sheet))
                .background(colors.surface),
        ) {
            // Newest at the bottom, and the list follows new messages there.
            LazyColumn(
                modifier = Modifier.weight(1f),
                reverseLayout = true,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(state.messages.asReversed(), key = { it.id }) { message ->
                    Bubble(message)
                }
                item {
                    Text(
                        text = when {
                            state.loading -> "Loading messages…"
                            state.messages.isEmpty() -> "Say hello to $otherName. Messages here stay with $errandTitle."
                            else -> "About $errandTitle. Never share a sign-in code: Komyuter won't ask for one."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkTertiary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                    )
                }
            }

            Column(
                Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                state.problem?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = colors.danger, modifier = Modifier.padding(bottom = 6.dp))
                }
                if (canMessage) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PatulodTextField(
                            value = draft,
                            onValueChange = { draft = it.take(1000) },
                            placeholder = "Message $otherName",
                            singleLine = false,
                            modifier = Modifier.weight(1f),
                        )
                        Box(Modifier.padding(start = 8.dp)) {
                            CircleIconButton(
                                icon = Icons.AutoMirrored.Filled.Send,
                                description = "Send",
                                onClick = { onSend(draft) { draft = "" } },
                                style = CircleButtonStyle.Lime,
                            )
                        }
                    }
                } else {
                    Text(
                        text = "This conversation has closed. It stays here for you to read.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkSecondary,
                    )
                }
            }
        }
    }
}

/** Mine on the right in lime, theirs on the left in mist, each with its time. */
@Composable
private fun Bubble(message: ChatMessage) {
    val colors = PatulodTheme.colors
    Column(
        horizontalAlignment = if (message.mine) Alignment.End else Alignment.Start,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = message.body,
            style = MaterialTheme.typography.bodyLarge,
            color = if (message.mine) colors.onLime else colors.ink,
            modifier = Modifier
                .widthIn(max = 300.dp)
                .clip(
                    RoundedCornerShape(
                        topStart = 18.dp,
                        topEnd = 18.dp,
                        bottomStart = if (message.mine) 18.dp else 4.dp,
                        bottomEnd = if (message.mine) 4.dp else 18.dp,
                    ),
                )
                .background(if (message.mine) colors.lime else colors.mist)
                .padding(horizontal = 14.dp, vertical = 10.dp),
        )
        Text(
            text = message.sentAt.timeLabel(),
            style = MaterialTheme.typography.bodySmall,
            color = colors.inkTertiary,
            modifier = Modifier.padding(top = 2.dp, start = 4.dp, end = 4.dp),
        )
    }
}
