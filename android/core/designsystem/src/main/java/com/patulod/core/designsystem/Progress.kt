package com.patulod.core.designsystem

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
 * The errand's progress as the reference draws it: a row of short bars, the
 * finished ones black, the one under way half filled, the rest grey.
 *
 * [steps] and [current] count milestones, as [ErrandCopy.markerIndex] gives
 * them: [current] is the milestone reached, and a value equal to [steps] means
 * the whole track is done. The bars are the stretches between milestones.
 */
@Composable
fun RouteProgress(
    steps: Int,
    current: Int,
    modifier: Modifier = Modifier,
    tint: Color = PatulodTheme.colors.ink,
    track: Color = PatulodTheme.colors.line,
    description: String? = null,
) {
    val segments = (steps - 1).coerceAtLeast(1)
    val filled = if (current >= segments) segments.toFloat() else current + 0.5f
    StepBar(
        segments = segments,
        filled = filled,
        tint = tint,
        track = track,
        modifier = modifier.semantics(mergeDescendants = true) {
            contentDescription = description
                ?: if (current >= steps) "All $steps steps done" else "Step ${current + 1} of $steps"
        },
    )
}

/**
 * [segments] short bars filled up to [filled] (2.5 is two full bars and half
 * of the third). A change fills the bars along rather than jumping.
 */
@Composable
fun StepBar(
    segments: Int,
    filled: Float,
    modifier: Modifier = Modifier,
    tint: Color = PatulodTheme.colors.ink,
    track: Color = PatulodTheme.colors.line,
) {
    val shown by animateFloatAsState(filled, tween(PatulodMotion.LONG * 2, easing = PatulodMotion.Standard), label = "steps")
    Canvas(
        modifier
            .fillMaxWidth()
            .height(4.dp),
    ) {
        val gap = 6.dp.toPx()
        val width = (size.width - gap * (segments - 1)) / segments
        val radius = CornerRadius(size.height / 2)
        for (index in 0 until segments) {
            val left = index * (width + gap)
            drawRoundRect(track, topLeft = Offset(left, 0f), size = Size(width, size.height), cornerRadius = radius)
            val part = (shown - index).coerceIn(0f, 1f)
            if (part > 0f) {
                drawRoundRect(tint, topLeft = Offset(left, 0f), size = Size(width * part, size.height), cornerRadius = radius)
            }
        }
    }
}

/**
 * A thin bar with a black stretch gliding along it: still looking, such as
 * while riders are being asked. It runs for as long as it is on screen.
 */
@Composable
fun SearchingBar(modifier: Modifier = Modifier, tint: Color = PatulodTheme.colors.ink, track: Color = PatulodTheme.colors.line) {
    val travel by rememberInfiniteTransition(label = "searching").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1600, easing = PatulodMotion.Standard)),
        label = "searching travel",
    )
    Canvas(
        modifier
            .fillMaxWidth()
            .height(4.dp),
    ) {
        val radius = CornerRadius(size.height / 2)
        drawRoundRect(track, size = size, cornerRadius = radius)
        val length = size.width * 0.4f
        val start = -length + (size.width + length) * travel
        val left = start.coerceAtLeast(0f)
        val right = (start + length).coerceAtMost(size.width)
        if (right > left) {
            drawRoundRect(tint, topLeft = Offset(left, 0f), size = Size(right - left, size.height), cornerRadius = radius)
        }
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
    val thumbColor by animateColorAsState(if (enabled) colors.action else colors.inkTertiary, PatulodMotion.change(), label = "thumb")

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
                .background(thumbColor)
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
            // While the thumb waits at the start, its arrow nudges right now and then: this slides.
            val nudge = if (enabled && offset == 0f) {
                rememberInfiniteTransition(label = "slide hint").animateFloat(
                    initialValue = 0f,
                    targetValue = 0f,
                    animationSpec = infiniteRepeatable(
                        keyframes {
                            durationMillis = 2200
                            0f at 1200 using PatulodMotion.Standard
                            1f at 1450 using PatulodMotion.Standard
                            0f at 1750 using PatulodMotion.Standard
                        },
                    ),
                    label = "nudge",
                )
            } else {
                null
            }
            Icon(
                imageVector = PatulodIcons.Slide,
                contentDescription = null,
                tint = if (enabled) colors.onAction else colors.mist,
                modifier = Modifier
                    .size(28.dp)
                    .graphicsLayer { translationX = (nudge?.value ?: 0f) * 6.dp.toPx() },
            )
        }
    }
}
