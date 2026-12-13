package com.patulod.core.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/*
 * The palette of the ride reference (design/reference/ride): white pages,
 * near-black type and buttons, a light grey for anything tappable, and two
 * route colours. Colour is rare on purpose, so the little there is means
 * something.
 *
 * - **Black is the action and the highlight.** The primary button, the chosen
 *   chip or offer, the arrival badge, the card of the errand in progress. In
 *   dark theme the same jobs go to near-white.
 * - **Grey (mist) is the ground for things you can tap.** Tiles, the search
 *   bar, secondary buttons and round icon buttons sit on mist against white.
 * - **Red and blue are the two ends of a route.** Red is the pickup, blue the
 *   drop-off or destination, on maps and in every list of stops.
 * - **Lime is the brand's mark only**: the Komyuter lockup and launcher icon.
 */

internal val Lime = Color(0xFFD5E970)
internal val Black = Color(0xFF000000)
internal val Ink = Color(0xFF111111)
internal val Mist = Color(0xFFF2F2F2)
internal val White = Color(0xFFFFFFFF)

@Immutable
data class PatulodColors(
    /** The highlighted thing: the chosen chip, the errand in progress, the arrival badge. */
    val accent: Color,
    val onAccent: Color,
    /** Secondary words on the accent, such as "Ride PT-1060" under a headline. */
    val onAccentMuted: Color,
    /** The brand's lime. The Komyuter mark and lockup, nothing else. */
    val brand: Color,
    /** Top bars and the area behind them: the page itself in this design. */
    val frame: Color,
    val onFrame: Color,
    val onFrameMuted: Color,
    /** A hairline on the frame. */
    val frameOutline: Color,
    /** The page behind everything. */
    val page: Color,
    /** Sheets and cards that sit on the page or over the map. */
    val surface: Color,
    /** The ground of tiles, search bars, secondary buttons and round icon buttons. */
    val mist: Color,
    /** Hairline borders and dividers. */
    val line: Color,
    val ink: Color,
    val inkSecondary: Color,
    val inkTertiary: Color,
    /** The one thing to press: the primary button and the slider thumb. */
    val action: Color,
    val onAction: Color,
    /** Where a route starts: the pickup pin and dot. */
    val pickup: Color,
    /** Where a route ends: the drop-off or destination pin and dot. Also the verified tick. */
    val dropoff: Color,
    val danger: Color,
    val dangerSoft: Color,
    val isDark: Boolean,
)

internal val LightPatulodColors = PatulodColors(
    accent = Ink,
    onAccent = White,
    onAccentMuted = Color(0xB3FFFFFF),
    brand = Lime,
    frame = White,
    onFrame = Ink,
    onFrameMuted = Color(0xFF6F6F6F),
    frameOutline = Color(0xFFEAEAEA),
    page = White,
    surface = White,
    mist = Mist,
    line = Color(0xFFEAEAEA),
    ink = Ink,
    inkSecondary = Color(0xFF6F6F6F),
    inkTertiary = Color(0xFFA3A3A3),
    action = Ink,
    onAction = White,
    pickup = Color(0xFFE5383B),
    dropoff = Color(0xFF2F6BFF),
    danger = Color(0xFFD13F3A),
    dangerSoft = Color(0xFFFBE4E3),
    isDark = false,
)

internal val DarkPatulodColors = PatulodColors(
    accent = Color(0xFFF4F4F4),
    onAccent = Ink,
    onAccentMuted = Color(0xB3111111),
    brand = Lime,
    frame = Color(0xFF0E0E0E),
    onFrame = Color(0xFFF4F4F4),
    onFrameMuted = Color(0xFFA8A8A8),
    frameOutline = Color(0xFF2E2E2E),
    page = Color(0xFF0E0E0E),
    surface = Color(0xFF161616),
    mist = Color(0xFF242424),
    line = Color(0xFF2E2E2E),
    ink = Color(0xFFF4F4F4),
    inkSecondary = Color(0xFFA8A8A8),
    inkTertiary = Color(0xFF767676),
    action = Color(0xFFF4F4F4),
    onAction = Ink,
    pickup = Color(0xFFFF5A5F),
    dropoff = Color(0xFF5B8CFF),
    danger = Color(0xFFFF6B63),
    dangerSoft = Color(0xFF3A1B19),
    isDark = true,
)

internal val LocalPatulodColors = staticCompositionLocalOf<PatulodColors> {
    error("PatulodColors requested outside PatulodTheme")
}
