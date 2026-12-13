package com.patulod.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/**
 * Asks why before something that can't be undone, such as cancelling an
 * errand: every cancellation carries a reason (plan §4). A quick reason fills
 * the field, or the person writes their own. Confirm stays off until there
 * is a reason of at least three characters.
 */
@Composable
fun ReasonDialog(
    title: String,
    message: String,
    reasons: List<String>,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    dismissLabel: String = "Keep it",
) {
    val colors = PatulodTheme.colors
    var reason by rememberSaveable { mutableStateOf("") }
    val ready = reason.trim().length >= 3

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = { Text(title, style = MaterialTheme.typography.headlineSmall, color = colors.ink) },
        text = {
            Column {
                Text(message, style = MaterialTheme.typography.bodyMedium, color = colors.inkSecondary)
                Spacer(Modifier.height(12.dp))
                Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    reasons.forEach { option ->
                        val chosen = option == reason
                        Text(
                            text = option,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (chosen) colors.onAccent else colors.ink,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (chosen) colors.accent else colors.mist)
                                .selectable(selected = chosen, role = Role.RadioButton, onClick = { reason = option })
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                        )
                    }
                }
                PatulodTextField(
                    value = reason,
                    onValueChange = { reason = it.take(300) },
                    placeholder = "Or write your own reason",
                    singleLine = false,
                    minLines = 2,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(reason.trim()) }, enabled = ready) {
                Text(confirmLabel, style = MaterialTheme.typography.labelLarge, color = if (ready) colors.danger else colors.inkTertiary)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(dismissLabel, style = MaterialTheme.typography.labelLarge, color = colors.ink)
            }
        },
    )
}
