package com.patulod.core.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** What each number of stars means, read out and shown under the stars. */
val StarWords = listOf("Poor", "Fair", "Good", "Very good", "Excellent")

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

            StarPicker(rating = rating, onRate = { rating = it }, modifier = Modifier.padding(top = 18.dp))
            RollingText(if (rating == 0) "Tap a star" else StarWords[rating - 1], Modifier.padding(top = 4.dp)) { word ->
                Text(text = word, style = MaterialTheme.typography.titleSmall, color = colors.ink)
            }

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

/**
 * One to five stars, each a radio button to TalkBack, read out with its word
 * ("4 stars, Very good"). Tapping a star pops every star up to it, one after
 * another, left to right.
 */
@Composable
fun StarPicker(
    rating: Int,
    onRate: (Int) -> Unit,
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.Dp = 48.dp,
    arrangement: Arrangement.Horizontal = Arrangement.spacedBy(4.dp),
) {
    val colors = PatulodTheme.colors
    Row(
        horizontalArrangement = arrangement,
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.selectableGroup(),
    ) {
        for (stars in 1..5) {
            val lit = stars <= rating
            val pop = remember { Animatable(1f) }
            LaunchedEffect(rating) {
                if (lit) {
                    delay((stars - 1) * 45L)
                    pop.animateTo(1.22f, tween(90, easing = PatulodMotion.Standard))
                    pop.animateTo(1f, PatulodMotion.pop())
                }
            }
            val tint by animateColorAsState(if (lit) colors.ink else colors.line, PatulodMotion.change(), label = "star")
            Icon(
                imageVector = PatulodIcons.StarFilled,
                contentDescription = "$stars star${if (stars == 1) "" else "s"}, ${StarWords[stars - 1]}",
                tint = tint,
                modifier = Modifier
                    .size(size)
                    .graphicsLayer {
                        scaleX = pop.value
                        scaleY = pop.value
                    }
                    .selectable(selected = stars == rating, role = Role.RadioButton, onClick = { onRate(stars) }),
            )
        }
    }
}
