package com.patulod.core.designsystem

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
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
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** How far the drawn street grid is turned, so it reads as a town rather than a chart. */
private const val GRID_ANGLE = -14f

/**
 * A drawn street map between the pickup and the drop-off, standing in for a
 * real map: light blocks and buildings, white streets, a park and a creek, the
 * route in black from the red pickup pin to the blue drop-off pin.
 *
 * This is a picture, not geography: the streets are illustrative and so is the
 * rider's marker, which is placed by errand stage, not by GPS. The live map is
 * `RouteMap` in `:core:maps`, which takes the same slots and falls back to this
 * when it has no Mapbox token, a stop without a point, or a preview to draw.
 *
 * [riderAt] is how far along the route to draw the rider, from 0 to 1, or null
 * to leave the rider off. [obscuredTop] and [obscuredBottom] are the parts of
 * the canvas covered by floating controls and the sheet, so the route is drawn
 * where it can be seen.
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
    val palette = if (colors.isDark) DarkMap else LightMap
    val riderIcon = rememberVectorPainter(PatulodIcons.Ride)
    // A new stage moves the rider along the road rather than teleporting it.
    val riderProgress by animateFloatAsState(
        targetValue = riderAt ?: 0f,
        animationSpec = tween(900, easing = PatulodMotion.Standard),
        label = "rider",
    )

    Canvas(modifier.semantics { contentDescription = description }) {
        drawRect(palette.ground)

        val margin = 44.dp.toPx()
        val top = obscuredTop.toPx()
        val bottom = size.height - obscuredBottom.toPx()
        val band = (bottom - top).coerceAtLeast(160.dp.toPx())
        val center = Offset(size.width / 2, top + band / 2)
        // The grid spacing that fits a route four blocks across and two down into what is visible.
        val spacing = min((band - margin * 2) / 2.8f, (size.width - margin * 2) / 4.4f)
            .coerceIn(46.dp.toPx(), 96.dp.toPx())

        // Everything in grid space is drawn turned about the centre; markers are placed upright.
        val reach = max(size.width, size.height) * 1.5f
        val cells = (reach / spacing).toInt() + 2
        rotate(GRID_ANGLE, pivot = center) {
            drawTown(palette, center, spacing, cells)
        }

        val route = Path().apply {
            moveTo(center.x - spacing * 2, center.y - spacing)
            lineTo(center.x, center.y - spacing)
            lineTo(center.x, center.y + spacing)
            lineTo(center.x + spacing * 2, center.y + spacing)
        }
        rotate(GRID_ANGLE, pivot = center) {
            drawPath(route, palette.route, style = Stroke(5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }

        val pickup = turned(Offset(center.x - spacing * 2, center.y - spacing), center)
        val dropoff = turned(Offset(center.x + spacing * 2, center.y + spacing), center)

        // The rider sits under the pins, as the reference's car sits under its pin.
        if (riderAt != null) {
            val measure = PathMeasure().apply { setPath(route, false) }
            val along = measure.getPosition(measure.length * riderProgress.coerceIn(0f, 1f))
            val at = turned(along, center)
            val radius = 17.dp.toPx()
            drawCircle(Color(0x33000000), radius = radius + 4.dp.toPx(), center = at + Offset(0f, 2.dp.toPx()))
            drawCircle(palette.route, radius = radius + 2.dp.toPx(), center = at)
            drawCircle(White, radius = radius, center = at)
            val iconSize = radius * 1.25f
            translate(at.x - iconSize / 2, at.y - iconSize / 2) {
                with(riderIcon) { draw(Size(iconSize, iconSize), colorFilter = ColorFilter.tint(Black)) }
            }
        }
        drawPin(pickup, colors.pickup)
        drawPin(dropoff, colors.dropoff)
    }
}

private data class MapPalette(
    val ground: Color,
    val building: Color,
    val street: Color,
    val casing: Color,
    val park: Color,
    val tree: Color,
    val water: Color,
    val route: Color,
)

private val LightMap = MapPalette(
    ground = Color(0xFFF1F1EF),
    building = Color(0xFFE3E2DF),
    street = Color(0xFFFFFFFF),
    casing = Color(0xFFDCDCDA),
    park = Color(0xFFDDEDD3),
    tree = Color(0xFFC6E0B8),
    water = Color(0xFFCFE3F1),
    route = Color(0xFF111111),
)

private val DarkMap = MapPalette(
    ground = Color(0xFF1C1E21),
    building = Color(0xFF26292D),
    street = Color(0xFF34383D),
    casing = Color(0xFF2A2D31),
    park = Color(0xFF1F3225),
    tree = Color(0xFF29432F),
    water = Color(0xFF1B2D3A),
    route = Color(0xFFF4F4F4),
)

/** [point], a grid-space position, turned the way the grid is drawn about [center]. */
private fun turned(point: Offset, center: Offset): Offset {
    val angle = Math.toRadians(GRID_ANGLE.toDouble())
    val dx = point.x - center.x
    val dy = point.y - center.y
    return Offset(
        center.x + (dx * cos(angle) - dy * sin(angle)).toFloat(),
        center.y + (dx * sin(angle) + dy * cos(angle)).toFloat(),
    )
}

/** A small, fixed hash, so the buildings stay put from one frame to the next. */
private fun hash(a: Int, b: Int, salt: Int = 0): Int {
    var h = a * 73_856_093 xor b * 19_349_663 xor salt * 83_492_791
    h = h xor (h ushr 13)
    h *= 0x5bd1e995
    return (h xor (h ushr 15)) and 0x7fffffff
}

private fun DrawScope.drawTown(palette: MapPalette, center: Offset, spacing: Float, cells: Int) {
    val street = 7.dp.toPx()
    val avenue = 13.dp.toPx()
    fun lineX(i: Int) = center.x + i * spacing
    fun lineY(j: Int) = center.y + j * spacing

    // Blocks: a park in one, buildings in the rest.
    for (i in -cells until cells) {
        for (j in -cells until cells) {
            val left = lineX(i) + avenue / 2
            val topY = lineY(j) + avenue / 2
            val inner = spacing - avenue
            if ((i == 1 && j == -2) || (i == -3 && j == 1) || (i == 2 && j == 2)) {
                drawRoundRect(palette.park, Offset(left, topY), Size(inner, inner), CornerRadius(6.dp.toPx()))
                for (t in 0 until 5) {
                    val h = hash(i, j, t)
                    drawCircle(
                        palette.tree,
                        radius = inner * 0.09f,
                        center = Offset(left + inner * (0.2f + (h % 60) / 100f), topY + inner * (0.2f + (h / 60 % 60) / 100f)),
                    )
                }
                continue
            }
            val pieces = 2 + hash(i, j) % 3
            val gap = 3.dp.toPx()
            val pieceWidth = (inner - gap * (pieces - 1)) / pieces
            for (k in 0 until pieces) {
                val h = hash(i, j, k + 1)
                val depth = inner * (0.38f + (h % 40) / 100f)
                val fromTop = h % 2 == 0
                drawRoundRect(
                    palette.building,
                    Offset(left + k * (pieceWidth + gap), if (fromTop) topY else topY + inner - depth),
                    Size(pieceWidth, depth),
                    CornerRadius(2.dp.toPx()),
                )
            }
        }
    }

    // A creek winding across the town.
    val creek = Path().apply {
        moveTo(lineX(-cells), lineY(3) + spacing * 0.5f)
        cubicTo(lineX(-2), lineY(2), lineX(0), lineY(4), lineX(3), lineY(3) - spacing * 0.2f)
        cubicTo(lineX(5), lineY(2), lineX(7), lineY(3), lineX(cells), lineY(2))
    }
    drawPath(creek, palette.water, style = Stroke(16.dp.toPx(), cap = StrokeCap.Round))

    // Streets over the blocks: cased, then filled. Every third is an avenue.
    val far = cells * spacing
    for (pass in 0..1) {
        for (n in -cells..cells) {
            val wide = n % 3 == 0
            val width = if (wide) avenue else street
            val color = if (pass == 0) palette.casing else palette.street
            val stroke = if (pass == 0) width + 2.dp.toPx() else width
            drawLine(color, Offset(lineX(n), center.y - far), Offset(lineX(n), center.y + far), stroke)
            drawLine(color, Offset(center.x - far, lineY(n)), Offset(center.x + far, lineY(n)), stroke)
        }
        // One road that ignores the grid, as every town has.
        val color = if (pass == 0) palette.casing else palette.street
        drawLine(
            color,
            Offset(lineX(-cells), lineY(-cells / 2)),
            Offset(lineX(cells), lineY(cells / 2 + 2)),
            if (pass == 0) avenue + 2.dp.toPx() else avenue,
            cap = StrokeCap.Round,
        )
    }
}

/** A map pin whose point is at [tip]: a coloured head with a white dot, and a soft shadow. */
private fun DrawScope.drawPin(tip: Offset, color: Color) {
    val radius = 12.dp.toPx()
    val head = Offset(tip.x, tip.y - radius * 2.1f)
    drawOval(Color(0x33000000), Offset(tip.x - radius * 0.55f, tip.y - radius * 0.18f), Size(radius * 1.1f, radius * 0.36f))
    val body = Path().apply {
        moveTo(head.x - radius * 0.86f, head.y + radius * 0.5f)
        quadraticBezierTo(tip.x - radius * 0.2f, tip.y - radius * 0.5f, tip.x, tip.y)
        quadraticBezierTo(tip.x + radius * 0.2f, tip.y - radius * 0.5f, head.x + radius * 0.86f, head.y + radius * 0.5f)
        close()
    }
    drawPath(body, color)
    drawCircle(color, radius = radius, center = head)
    drawCircle(White, radius = radius * 0.4f, center = head)
}

/**
 * The onboarding picture: the scooter on a quiet street between the two route
 * pins, joined by a dotted line. Drawn and composed, so it scales to any
 * screen and costs little in the APK.
 */
@Composable
fun OnboardingArt(modifier: Modifier = Modifier) {
    val colors = PatulodTheme.colors
    Box(modifier) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            // A soft disc of the hills around Baguio behind the scooter: two ranges and their pines.
            val radius = min(w, h) * 0.46f
            val disc = Offset(w / 2, h * 0.5f)
            drawCircle(colors.mist, radius = radius, center = disc)
            val far = if (colors.isDark) Color(0xFF2A2A2A) else Color(0xFFE4E6E3)
            val near = if (colors.isDark) Color(0xFF333333) else Color(0xFFD5DBD2)
            val pine = if (colors.isDark) Color(0xFF2F4A35) else Color(0xFFB9CFB2)
            clipPath(Path().apply { addOval(androidx.compose.ui.geometry.Rect(disc, radius)) }) {
                val farRange = Path().apply {
                    moveTo(disc.x - radius, h * 0.62f)
                    lineTo(w * 0.24f, h * 0.44f)
                    lineTo(w * 0.36f, h * 0.53f)
                    lineTo(w * 0.52f, h * 0.36f)
                    lineTo(w * 0.68f, h * 0.5f)
                    lineTo(w * 0.8f, h * 0.42f)
                    lineTo(disc.x + radius, h * 0.56f)
                    lineTo(disc.x + radius, h)
                    lineTo(disc.x - radius, h)
                    close()
                }
                drawPath(farRange, far)
                val nearRange = Path().apply {
                    moveTo(disc.x - radius, h * 0.7f)
                    quadraticBezierTo(w * 0.3f, h * 0.52f, w * 0.5f, h * 0.64f)
                    quadraticBezierTo(w * 0.7f, h * 0.54f, disc.x + radius, h * 0.66f)
                    lineTo(disc.x + radius, h)
                    lineTo(disc.x - radius, h)
                    close()
                }
                drawPath(nearRange, near)
                fun tree(x: Float, baseY: Float, tall: Float) {
                    val half = tall * 0.32f
                    for (tier in 0..2) {
                        val top = baseY - tall + tier * tall * 0.24f
                        drawPath(
                            Path().apply {
                                moveTo(x, top)
                                lineTo(x + half * (0.7f + tier * 0.15f), top + tall * 0.42f)
                                lineTo(x - half * (0.7f + tier * 0.15f), top + tall * 0.42f)
                                close()
                            },
                            pine,
                        )
                    }
                }
                tree(w * 0.2f, h * 0.68f, h * 0.13f)
                tree(w * 0.27f, h * 0.64f, h * 0.17f)
                tree(w * 0.74f, h * 0.63f, h * 0.15f)
                tree(w * 0.81f, h * 0.66f, h * 0.11f)
                tree(w * 0.6f, h * 0.62f, h * 0.09f)
            }
            // The route: a dotted arc from the red pin to the blue one.
            val route = Path().apply {
                moveTo(w * 0.16f, h * 0.26f)
                cubicTo(w * 0.36f, h * 0.06f, w * 0.66f, h * 0.06f, w * 0.84f, h * 0.22f)
            }
            drawPath(
                route,
                colors.ink,
                style = Stroke(
                    width = 2.5.dp.toPx(),
                    cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(0.1f, 9.dp.toPx())),
                ),
            )
            drawPin(Offset(w * 0.16f, h * 0.3f), colors.pickup)
            drawPin(Offset(w * 0.84f, h * 0.26f), colors.dropoff)
        }
        ArtImage(
            PatulodArt.Scooter,
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(0.78f)
                .padding(bottom = 8.dp),
        )
    }
}
