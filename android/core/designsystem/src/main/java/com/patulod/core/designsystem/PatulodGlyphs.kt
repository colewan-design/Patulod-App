package com.patulod.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * Small line glyphs the ride reference uses and the traced icon set in
 * [PatulodIcons] has no drawing for: search, home, work, a heart for saved
 * places, a clock, the locate target, a shield, share, cash and a down
 * chevron. Drawn as 2-unit strokes on the same 24-unit grid, so `Icon` tints
 * them like the rest. Reach for [PatulodIcons] first.
 */
object PatulodGlyphs {
    val Search: ImageVector by lazy { glyph("Search", "M10.5 3.5a7 7 0 1 0 0 14a7 7 0 1 0 0 -14Z", "M15.6 15.6L20.5 20.5") }

    val Home: ImageVector by lazy {
        glyph("Home", "M3.5 10.5L12 3.5L20.5 10.5", "M5.5 9V19.5a1 1 0 0 0 1 1H17.5a1 1 0 0 0 1 -1V9", "M10 20.5V14.5H14V20.5")
    }

    val Work: ImageVector by lazy {
        glyph("Work", "M4.5 7.5H19.5a1.5 1.5 0 0 1 1.5 1.5V18a1.5 1.5 0 0 1 -1.5 1.5H4.5A1.5 1.5 0 0 1 3 18V9a1.5 1.5 0 0 1 1.5 -1.5Z", "M9 7.5V5.5a1 1 0 0 1 1 -1H14a1 1 0 0 1 1 1V7.5", "M3 12.5H21")
    }

    val Heart: ImageVector by lazy {
        glyph("Heart", "M12 20C12 20 3.5 14.8 3.5 9A4.5 4.5 0 0 1 12 6.6A4.5 4.5 0 0 1 20.5 9C20.5 14.8 12 20 12 20Z", filled = true)
    }

    val Clock: ImageVector by lazy { glyph("Clock", "M12 3.5a8.5 8.5 0 1 0 0 17a8.5 8.5 0 1 0 0 -17Z", "M12 7.5V12L15 14") }

    val ChevronDown: ImageVector by lazy { glyph("ChevronDown", "M6 9.5L12 15.5L18 9.5") }

    /** Centre the map on the route again. */
    val Locate: ImageVector by lazy {
        glyph(
            "Locate",
            "M12 5.5a6.5 6.5 0 1 0 0 13a6.5 6.5 0 1 0 0 -13Z",
            "M12 10a2 2 0 1 0 0 4a2 2 0 1 0 0 -4Z",
            "M12 2.5V5.5", "M12 18.5V21.5", "M2.5 12H5.5", "M18.5 12H21.5",
        )
    }

    val Shield: ImageVector by lazy {
        glyph("Shield", "M12 3L19.5 6V11.5C19.5 16 16.3 19.6 12 21C7.7 19.6 4.5 16 4.5 11.5V6Z", "M8.8 12L11 14.2L15.4 9.8")
    }

    val Share: ImageVector by lazy {
        glyph("Share", "M12 3.5V15", "M7.5 8L12 3.5L16.5 8", "M5 12.5V19a1.5 1.5 0 0 0 1.5 1.5H17.5A1.5 1.5 0 0 0 19 19V12.5")
    }

    /** Money changing hands directly: a banknote. */
    val Cash: ImageVector by lazy {
        glyph("Cash", "M3.5 6.5H20.5V17.5H3.5Z", "M12 9.5a2.5 2.5 0 1 0 0 5a2.5 2.5 0 1 0 0 -5Z", "M6.5 9.5V9.6", "M17.5 14.4V14.5")
    }

    val Key: ImageVector by lazy {
        glyph("Key", "M8 10.5a4 4 0 1 0 0 8a4 4 0 1 0 0 -8Z", "M10.8 11.7L19.5 3", "M16.5 6L19 8.5", "M14 8.5L16 10.5")
    }
}

private fun glyph(name: String, vararg paths: String, filled: Boolean = false): ImageVector {
    val builder = ImageVector.Builder(
        name = "PatulodGlyphs.$name",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    )
    paths.forEach { path ->
        if (filled) {
            builder.addPath(pathData = addPathNodes(path), fill = SolidColor(Color.Black))
        } else {
            builder.addPath(
                pathData = addPathNodes(path),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
    }
    return builder.build()
}
