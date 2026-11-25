package com.patulod.core.designsystem

import androidx.compose.animation.core.animate
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardDoubleArrowRight
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * The errand's progress as a dotted track: ticked discs behind, the vehicle on
 * the current step, and rings ahead.
 *
 * [current] is the index of the lit step. A value equal to [steps] means the
 * whole track is done and every marker is ticked.
 */
@Composable
fun RouteProgress(
    steps: Int,
    current: Int,
    modifier: Modifier = Modifier,
    tint: Color = PatulodTheme.colors.onLime,
    vehicle: ImageVector = Icons.Filled.TwoWheeler,
    description: String? = null,
) {
    val markerSize = 26.dp
    Row(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                contentDescription = description
                    ?: if (current >= steps) "All $steps steps done" else "Step ${current + 1} of $steps"
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (index in 0 until steps) {
            when {
                index < current -> Box(
                    Modifier
                        .size(markerSize)
                        .clip(CircleShape)
                        .background(tint),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Check, null, tint = White, modifier = Modifier.size(16.dp))
                }

                index == current -> Icon(vehicle, null, tint = tint, modifier = Modifier.size(markerSize + 4.dp))

                else -> Canvas(Modifier.size(markerSize)) {
                    val faded = tint.copy(alpha = 0.35f)
                    drawCircle(faded, radius = size.minDimension / 2 - 1.dp.toPx(), style = Stroke(2.dp.toPx()))
                    drawCircle(faded, radius = size.minDimension / 4.5f)
                }
            }
            if (index < steps - 1) {
                DottedLine(
                    color = tint.copy(alpha = if (index < current) 1f else 0.45f),
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun DottedLine(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.height(2.dp)) {
        val dot = 2.dp.toPx()
        drawLine(
            color = color,
            start = Offset(0f, size.height / 2),
            end = Offset(size.width, size.height / 2),
            strokeWidth = dot,
            cap = StrokeCap.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(0.1f, dot * 2.6f)),
        )
    }
}

/**
 * "Slide to confirm" — a deliberate gesture for a step that cannot be undone
 * with a tap, such as marking an item bought or an errand done.
 *
 * The thumb must travel 85% of the track to count; anything short springs
 * back. TalkBack users get the same action as a plain button through the
 * semantics `onClick`, so the gesture is never the only way in.
 */
@Composable
fun SlideToConfirm(
    text: String,
    onConfirmed: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = PatulodTheme.colors
    val density = LocalDensity.current
    val confirm by rememberUpdatedState(onConfirmed)

    val thumb = 56.dp
    val inset = 4.dp
    val thumbPx = with(density) { thumb.toPx() }
    val insetPx = with(density) { inset.toPx() }

    var trackWidth by remember { mutableIntStateOf(0) }
    var offset by remember { mutableFloatStateOf(0f) }
    val travel = (trackWidth - thumbPx - insetPx * 2).coerceAtLeast(0f)
    val progress = if (travel > 0f) (offset / travel).coerceIn(0f, 1f) else 0f

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(thumb + inset * 2)
            .clip(RoundedCornerShape(Radii.tile))
            .background(colors.mist)
            .onSizeChanged { trackWidth = it.width }
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = text
                if (!enabled) disabled()
                onClick(label = text) {
                    if (enabled) confirm()
                    enabled
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = if (enabled) colors.ink else colors.inkTertiary,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = thumb + inset * 2, end = 16.dp)
                .graphicsLayer { alpha = 1f - progress },
        )
        Box(
            modifier = Modifier
                .padding(inset)
                .offset { IntOffset(offset.roundToInt(), 0) }
                .size(thumb)
                .clip(RoundedCornerShape(Radii.thumb))
                .background(if (enabled) colors.action else colors.inkTertiary)
                .draggable(
                    enabled = enabled,
                    orientation = Orientation.Horizontal,
                    state = rememberDraggableState { delta ->
                        offset = (offset + delta).coerceIn(0f, travel)
                    },
                    onDragStopped = {
                        if (travel > 0f && offset >= travel * 0.85f) {
                            animate(offset, travel) { value, _ -> offset = value }
                            confirm()
                        }
                        animate(offset, 0f) { value, _ -> offset = value }
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.KeyboardDoubleArrowRight,
                contentDescription = null,
                tint = if (enabled) colors.onAction else colors.mist,
                modifier = Modifier.size(28.dp),
            )
        }
    }
}
