package com.patulod.core.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import com.patulod.core.designsystem.PatulodTheme
import com.patulod.core.network.ApiException
import kotlinx.coroutines.launch

/**
 * Asks once more before the account goes, saying what goes with it and what
 * stays. On success the session signs out, which takes this dialog away; a
 * refusal (an errand still under way) shows here.
 */
@Composable
fun DeleteAccountDialog(session: Session, onDismiss: () -> Unit) {
    val colors = PatulodTheme.colors
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        containerColor = colors.surface,
        title = { Text("Delete your account?", style = MaterialTheme.typography.headlineSmall, color = colors.ink) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(
                    "This deletes your name, email, number, photo, saved places and messages, the details of errands you " +
                        "posted, and any rider application with its documents. It covers both Komyuter apps and can't be undone.",
                    "Errands you were part of stay in the other person's history without your name, and so do ratings. " +
                        "An errand someone reported keeps its details for Komyuter to review.",
                ).forEach { Text(it, style = MaterialTheme.typography.bodyMedium, color = colors.inkSecondary) }
                problem?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = colors.danger) }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    busy = true
                    problem = null
                    scope.launch {
                        try {
                            session.deleteAccount()
                        } catch (e: ApiException) {
                            problem = e.message
                        } finally {
                            busy = false
                        }
                    }
                },
                enabled = !busy,
            ) {
                Text(
                    if (busy) "Deleting…" else "Delete account",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (busy) colors.inkTertiary else colors.danger,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) {
                Text("Keep it", style = MaterialTheme.typography.labelLarge, color = colors.ink)
            }
        },
    )
}
