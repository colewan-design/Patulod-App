package com.patulod.customer.update

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.patulod.core.designsystem.PatulodTheme

/** Home's update prompt: looks for a new version whenever Home comes to the screen, and offers it. */
@Composable
fun UpdatePrompt(updates: AppUpdates) {
    val state by updates.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LifecycleResumeEffect(updates) {
        updates.look()
        onPauseOrDispose { }
    }

    // Watching the download: it goes straight on to the installer. Hidden, it asks again when it's ready.
    var watching by remember { mutableStateOf(false) }
    LaunchedEffect(state) {
        if (state is UpdateState.Ready && watching) updates.install(context)
        if (state !is UpdateState.Downloading) watching = false
    }

    if (state !is UpdateState.Downloading || watching) UpdateDialog(
        state = state,
        onDownload = {
            watching = true
            updates.download()
        },
        onHide = { watching = false },
        onInstall = { updates.install(context) },
        onLater = updates::later,
    )
}

@Composable
internal fun UpdateDialog(state: UpdateState, onDownload: () -> Unit, onHide: () -> Unit, onInstall: () -> Unit, onLater: () -> Unit) {
    when (state) {
        UpdateState.None -> Unit
        is UpdateState.Available -> Prompt(
            title = "Update available",
            message = "Komyuter ${state.release.version} is ready to download (${state.release.bytes / 1_000_000} MB). You stay signed in.",
            confirm = "Update",
            onConfirm = onDownload,
            onDismiss = onLater,
        )
        is UpdateState.Downloading -> Prompt(
            title = "Downloading update",
            message = "${state.percent}% of ${state.release.bytes / 1_000_000} MB. You can keep using Komyuter meanwhile.",
            percent = state.percent,
            dismiss = "Hide",
            onDismiss = onHide,
        )
        is UpdateState.Failed -> Prompt(
            title = "Update didn't download",
            message = "Check your connection and that your phone has free space, then try again.",
            confirm = "Try again",
            onConfirm = onDownload,
            onDismiss = onLater,
        )
        is UpdateState.Ready -> Prompt(
            title = "Ready to install",
            message = "Komyuter ${state.release.version} is downloaded. If your phone asks, allow Komyuter to install apps, then go back.",
            confirm = "Install",
            onConfirm = onInstall,
            onDismiss = onLater,
        )
    }
}

@Composable
private fun Prompt(
    title: String,
    message: String,
    percent: Int? = null,
    confirm: String? = null,
    onConfirm: () -> Unit = {},
    dismiss: String = "Later",
    onDismiss: () -> Unit,
) {
    val colors = PatulodTheme.colors
    AlertDialog(
        // Only the buttons answer it: a stray tap outside would put the update off for a day.
        onDismissRequest = {},
        containerColor = colors.surface,
        title = { Text(title, style = MaterialTheme.typography.headlineSmall, color = colors.ink) },
        text = {
            Column {
                Text(message, style = MaterialTheme.typography.bodyMedium, color = colors.inkSecondary)
                if (percent != null) {
                    LinearProgressIndicator(
                        progress = { percent / 100f },
                        color = colors.accent,
                        trackColor = colors.mist,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 16.dp),
                    )
                }
            }
        },
        confirmButton = {
            if (confirm != null) {
                TextButton(onClick = onConfirm) {
                    Text(confirm, style = MaterialTheme.typography.labelLarge, color = colors.ink)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(dismiss, style = MaterialTheme.typography.labelLarge, color = colors.inkSecondary)
            }
        },
    )
}
