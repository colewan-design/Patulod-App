package com.patulod.core.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/*
 * The palette from the reference board (design/reference): lime #D5E970,
 * black #000000, mist #F3F3F3 and white #FFFFFF.
 *
 * Each colour has one job:
 *
 * - **Black is the frame and the action.** The top bar, the status bar behind
 *   it, the primary button and the slider thumb. In dark theme the action turns
 *   lime, because a black button vanishes on a black page.
 * - **Lime is the errand in progress.** The current-errand card, an
 *   in-progress status chip, the highlight block on the tracking sheet. It is
 *   never a warning and never decoration around a price.
 * - **Mist is the ground for things you can tap.** Tiles, list cards and the
 *   slider track sit on mist against a white page.
 */

internal val Lime = Color(0xFFD5E970)
internal val Black = Color(0xFF000000)
internal val Mist = Color(0xFFF3F3F3)
internal val White = Color(0xFFFFFFFF)

@Immutable
data class PatulodColors(
    /** The errand in progress: the current-errand card, active chips, highlight blocks. */
    val lime: Color,
    val onLime: Color,
    /** Labels on lime, such as "Current errand · On the way". */
    val onLimeMuted: Color,
    /** The black frame: top bars and the area behind them. */
    val frame: Color,
    val onFrame: Color,
    val onFrameMuted: Color,
    /** The thin ring around an icon button on the frame. */
    val frameOutline: Color,
    /** The page behind the content sheet. */
    val page: Color,
    /** Sheets and cards that sit on the page. */
    val surface: Color,
    /** The ground of tiles, list cards and the slider track. */
    val mist: Color,
    /** Hairline borders and dividers. */
    val line: Color,
    val ink: Color,
    val inkSecondary: Color,
    val inkTertiary: Color,
    /** The one thing to press: the primary button and the slider thumb. */
    val action: Color,
    val onAction: Color,
    val danger: Color,
    val dangerSoft: Color,
    val isDark: Boolean,
)

internal val LightPatulodColors = PatulodColors(
    lime = Lime,
    onLime = Black,
    onLimeMuted = Color(0x99000000),
    frame = Black,
    onFrame = White,
    onFrameMuted = Color(0x99FFFFFF),
    frameOutline = Color(0x4DFFFFFF),
    page = White,
    surface = White,
    mist = Mist,
    line = Color(0xFFE6E6E6),
    ink = Color(0xFF0B0B0B),
    inkSecondary = Color(0xFF6B6B6B),
    inkTertiary = Color(0xFF9E9E9E),
    action = Black,
    onAction = White,
    danger = Color(0xFFD13F3A),
    dangerSoft = Color(0xFFFBE4E3),
    isDark = false,
)

internal val DarkPatulodColors = PatulodColors(
    lime = Lime,
    onLime = Black,
    onLimeMuted = Color(0x99000000),
    frame = Black,
    onFrame = White,
    onFrameMuted = Color(0x99FFFFFF),
    frameOutline = Color(0x4DFFFFFF),
    page = Color(0xFF0B0B0B),
    surface = Color(0xFF141414),
    mist = Color(0xFF202020),
    line = Color(0xFF2C2C2C),
    ink = Color(0xFFF5F5F5),
    inkSecondary = Color(0xFFA6A6A6),
    inkTertiary = Color(0xFF767676),
    action = Lime,
    onAction = Black,
    danger = Color(0xFFFF6B63),
    dangerSoft = Color(0xFF3A1B19),
    isDark = true,
)

internal val LocalPatulodColors = staticCompositionLocalOf<PatulodColors> {
    error("PatulodColors requested outside PatulodTheme")
}
