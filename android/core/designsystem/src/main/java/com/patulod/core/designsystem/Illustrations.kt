package com.patulod.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * A drawn route between the pickup and the drop-off, standing in for a map.
 *
 * This is a diagram, not geography: the streets are illustrative and so is the
 * rider's dot, which is placed by errand stage, not by GPS. The live map is
 * `RouteMap` in `:core:maps`, which takes the same slots and falls back to this
 * when it has no Mapbox token, a stop without a point, or a preview to draw.
 *
 * [riderAt] is how far along the route to draw the rider, from 0 to 1, or null
 * to leave the rider off. [obscuredTop] and [obscuredBottom] are the parts of
 * the canvas covered by floating cards, so the route is drawn where it can be
 * seen.
 */
@Composable
fun RoutePreview(
    modifier: Modifier = Modifier,
    riderAt: Float? = null,
    obscuredTop: Dp = 0.dp,
    obscuredBottom: Dp = 0.dp,
    description: String = "Route from pickup to drop-off",
) {
    val colors = PatulodTheme.colors
    val dark = colors.isDark
    val ground = if (dark) Color(0xFF1A1D16) else Color(0xFFE6EBD8)
    val block = if (dark) Color(0xFF22261D) else Color(0xFFF1F4E8)
    val road = if (dark) Color(0xFF34392E) else White
    val tree = if (dark) Color(0xFF3E5A25) else Color(0xFFB4CC86)
    val water = if (dark) Color(0xFF1D3443) else Color(0xFFB9D7E8)
    val riderIcon = rememberVectorPainter(Icons.Filled.TwoWheeler)

    Canvas(modifier.semantics { contentDescription = description }) {
        drawRect(ground)

        val top = obscuredTop.toPx()
        val bottom = size.height - obscuredBottom.toPx()
        // Fit the whole route into what is visible, however small, with a margin.
        val margin = 28.dp.toPx()
        val band = (bottom - top - margin * 2).coerceAtLeast(96.dp.toPx())
        fun y(fraction: Float) = top + margin + band * fraction
        fun x(fraction: Float) = size.width * fraction

        // City blocks, then a creek, then roads over both.
        val cols = listOf(0f, 0.2f, 0.5f, 0.8f, 1f)
        val rows = listOf(-0.6f, 0.15f, 0.5f, 0.85f, 1.6f)
        for (c in 0 until cols.size - 1) {
            for (r in 0 until rows.size - 1) {
                drawRoundRect(
                    color = block,
                    topLeft = Offset(x(cols[c]) + 10.dp.toPx(), y(rows[r]) + 10.dp.toPx()),
                    size = Size(
                        x(cols[c + 1]) - x(cols[c]) - 20.dp.toPx(),
                        y(rows[r + 1]) - y(rows[r]) - 20.dp.toPx(),
                    ),
                    cornerRadius = CornerRadius(10.dp.toPx()),
                )
            }
        }

        val creek = Path().apply {
            moveTo(x(-0.05f), y(0.98f))
            cubicTo(x(0.25f), y(0.7f), x(0.35f), y(1.05f), x(0.62f), y(0.72f))
            cubicTo(x(0.8f), y(0.5f), x(0.9f), y(0.62f), x(1.05f), y(0.4f))
        }
        drawPath(creek, water, style = Stroke(14.dp.toPx(), cap = StrokeCap.Round))

        val roadWidth = 14.dp.toPx()
        listOf(0.15f, 0.5f, 0.85f).forEach { r ->
            drawLine(road, Offset(0f, y(r)), Offset(size.width, y(r)), roadWidth)
        }
        listOf(0.2f, 0.5f, 0.8f).forEach { c ->
            drawLine(road, Offset(x(c), -size.height), Offset(x(c), size.height * 2), roadWidth)
        }

        // Trees in the blocks, at fixed places so the picture does not shift on recomposition.
        listOf(
            0.08f to 0.32f, 0.12f to 0.36f, 0.33f to 0.68f, 0.38f to 0.7f, 0.64f to 0.3f,
            0.68f to 0.34f, 0.92f to 0.7f, 0.9f to 0.95f, 0.35f to 0.95f, 0.1f to 0.68f,
        ).forEach { (tx, ty) -> drawCircle(tree, radius = 7.dp.toPx(), center = Offset(x(tx), y(ty))) }

        // The route: pickup at top left, drop-off at bottom right, along the roads.
        val route = Path().apply {
            moveTo(x(0.2f), y(0.15f))
            lineTo(x(0.5f), y(0.15f))
            lineTo(x(0.5f), y(0.5f))
            lineTo(x(0.8f), y(0.5f))
            lineTo(x(0.8f), y(0.85f))
        }
        drawPath(route, Black, style = Stroke(9.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(route, colors.lime, style = Stroke(5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))

        drawStop(Offset(x(0.2f), y(0.15f)), fill = Black, ring = White)
        drawStop(Offset(x(0.8f), y(0.85f)), fill = colors.lime, ring = Black)

        if (riderAt != null) {
            val measure = PathMeasure().apply { setPath(route, false) }
            val at = measure.getPosition(measure.length * riderAt.coerceIn(0f, 1f))
            val radius = 17.dp.toPx()
            drawCircle(Black, radius = radius + 3.dp.toPx(), center = at)
            drawCircle(colors.lime, radius = radius, center = at)
            val iconSize = radius * 1.2f
            translate(at.x - iconSize / 2, at.y - iconSize / 2) {
                with(riderIcon) { draw(Size(iconSize, iconSize), colorFilter = ColorFilter.tint(Black)) }
            }
        }
    }
}

private fun DrawScope.drawStop(center: Offset, fill: Color, ring: Color) {
    drawCircle(ring, radius = 11.dp.toPx(), center = center)
    drawCircle(fill, radius = 8.dp.toPx(), center = center)
}

/**
 * The onboarding picture: a white road winding up a lime hill to a pin, with
 * houses and trees beside it. Drawn rather than bundled, so it scales to any
 * screen and costs nothing in the APK.
 */
@Composable
fun OnboardingArt(modifier: Modifier = Modifier) {
    val shade = Color(0xFFC2D65A)
    val tree = Color(0xFF7E9A2C)
    val trunk = Color(0xFF4F5F1C)
    val window = Color(0xFF9DB33F)

    Canvas(modifier) {
        val w = size.width
        val h = size.height

        val road = Path().apply {
            moveTo(w * 0.08f, h * 1.02f)
            cubicTo(w * 0.35f, h * 0.82f, w * 0.95f, h * 0.78f, w * 0.72f, h * 0.55f)
            cubicTo(w * 0.52f, h * 0.36f, w * 0.48f, h * 0.3f, w * 0.7f, h * 0.18f)
        }
        val roadWidth = w * 0.13f
        drawPath(road, shade, style = Stroke(roadWidth * 1.18f, cap = StrokeCap.Round))
        drawPath(road, White, style = Stroke(roadWidth, cap = StrokeCap.Round))
        drawPath(
            road,
            Color(0xFF5A5A5A),
            style = Stroke(
                width = 3.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(14.dp.toPx(), 12.dp.toPx())),
                cap = StrokeCap.Round,
            ),
        )

        fun house(left: Float, topY: Float, width: Float) {
            val height = width * 0.62f
            drawOval(shade, Offset(left - width * 0.1f, topY + height * 0.8f), Size(width * 1.3f, height * 0.4f))
            drawRoundRect(White, Offset(left, topY), Size(width, height), CornerRadius(width * 0.08f))
            drawRoundRect(window, Offset(left + width * 0.14f, topY + height * 0.3f), Size(width * 0.22f, height * 0.34f), CornerRadius(4f))
            drawRoundRect(window, Offset(left + width * 0.5f, topY + height * 0.3f), Size(width * 0.22f, height * 0.34f), CornerRadius(4f))
        }
        house(w * 0.1f, h * 0.42f, w * 0.24f)
        house(w * 0.68f, h * 0.84f, w * 0.26f)

        fun tree(cx: Float, cy: Float, r: Float) {
            drawOval(shade, Offset(cx - r, cy + r * 1.9f), Size(r * 2f, r * 0.6f))
            drawLine(trunk, Offset(cx, cy), Offset(cx, cy + r * 2f), strokeWidth = r * 0.28f, cap = StrokeCap.Round)
            drawCircle(tree, radius = r, center = Offset(cx, cy))
        }
        tree(w * 0.86f, h * 0.36f, w * 0.045f)
        tree(w * 0.12f, h * 0.74f, w * 0.05f)
        tree(w * 0.42f, h * 0.6f, w * 0.03f)
        tree(w * 0.93f, h * 0.62f, w * 0.035f)

        drawPin(Offset(w * 0.7f, h * 0.12f), radius = w * 0.07f)
        drawPin(Offset(w * 0.24f, h * 0.36f), radius = w * 0.04f)
    }
}

/** A map pin whose point touches [tip]'s y plus its own height. */
private fun DrawScope.drawPin(tip: Offset, radius: Float) {
    val head = Offset(tip.x, tip.y - radius * 0.4f)
    drawOval(Color(0xFFC2D65A), Offset(tip.x - radius * 0.7f, tip.y + radius * 1.55f), Size(radius * 1.4f, radius * 0.4f))
    val pin = Path().apply {
        moveTo(head.x - radius * 0.86f, head.y + radius * 0.5f)
        lineTo(tip.x, tip.y + radius * 1.7f)
        lineTo(head.x + radius * 0.86f, head.y + radius * 0.5f)
        close()
    }
    drawPath(pin, Black)
    drawCircle(Black, radius = radius, center = head)
    drawCircle(Color(0xFFD5E970), radius = radius * 0.4f, center = head)
}
