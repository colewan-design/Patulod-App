package com.patulod.core.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

private val StarWords = listOf("Poor", "Fair", "Good", "Very good", "Excellent")

/**
 * Rating the other side once an errand is done (plan §4, step 10): one to
 * five stars and an optional comment. Each star is a radio button to
 * TalkBack, read out with its word ("4 stars, Very good").
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RateSheet(
    title: String,
    message: String,
    sending: Boolean,
    onSubmit: (rating: Int, comment: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = PatulodTheme.colors
    var rating by rememberSaveable { mutableIntStateOf(0) }
    var comment by rememberSaveable { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surface,
        shape = RoundedCornerShape(topStart = Radii.sheet, topEnd = Radii.sheet),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
        ) {
            Text(title, style = MaterialTheme.typography.headlineMedium, color = colors.ink)
            Text(message, style = MaterialTheme.typography.bodyMedium, color = colors.inkSecondary)

            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .padding(top = 18.dp)
                    .selectableGroup(),
            ) {
                for (stars in 1..5) {
                    Icon(
                        imageVector = if (stars <= rating) Icons.Filled.Star else Icons.Outlined.StarBorder,
                        contentDescription = "$stars star${if (stars == 1) "" else "s"}, ${StarWords[stars - 1]}",
                        tint = if (stars <= rating) colors.ink else colors.inkTertiary,
                        modifier = Modifier
                            .size(48.dp)
                            .selectable(selected = stars == rating, role = Role.RadioButton, onClick = { rating = stars }),
                    )
                }
            }
            Text(
                text = if (rating == 0) "Tap a star" else StarWords[rating - 1],
                style = MaterialTheme.typography.titleSmall,
                color = colors.ink,
                modifier = Modifier.padding(top = 4.dp),
            )

            PatulodTextField(
                value = comment,
                onValueChange = { comment = it.take(500) },
                placeholder = "What went well, or what could be better (optional)",
                singleLine = false,
                minLines = 2,
                modifier = Modifier.padding(top = 14.dp),
            )

            Spacer(Modifier.height(18.dp))
            PrimaryButton(
                text = when {
                    sending -> "Sending…"
                    rating == 0 -> "Choose a rating"
                    else -> "Send rating"
                },
                enabled = rating > 0 && !sending,
                onClick = { onSubmit(rating, comment.trim()) },
            )
        }
    }
}
