package com.patulod.core.designsystem

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

/** The reference cuts everything generously round. */
val PatulodShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/** Radii the screens are built from. */
object Radii {
    /** Status chips and the logo pill: a soft rectangle, not a capsule. */
    val chip = 6.dp

    /** Tiles, list cards, highlight blocks and the primary button. */
    val tile = 20.dp

    /** The lime card and the white sheet that overlaps it. */
    val sheet = 28.dp

    /** The slider thumb. */
    val thumb = 14.dp
}

/*
 * Material's `primary` is the action colour: black in light theme and lime in
 * dark. Stock controls that reach for it (a checked switch, a cursor, a
 * spinner) then match the primary button. Lime is `secondary`.
 */
private val LightScheme = lightColorScheme(
    primary = Black,
    onPrimary = White,
    primaryContainer = Lime,
    onPrimaryContainer = Black,
    secondary = Lime,
    onSecondary = Black,
    background = LightPatulodColors.page,
    onBackground = LightPatulodColors.ink,
    surface = LightPatulodColors.surface,
    onSurface = LightPatulodColors.ink,
    surfaceVariant = LightPatulodColors.mist,
    onSurfaceVariant = LightPatulodColors.inkSecondary,
    surfaceContainerLowest = White,
    surfaceContainerLow = White,
    surfaceContainer = White,
    surfaceContainerHigh = White,
    surfaceContainerHighest = LightPatulodColors.mist,
    outline = LightPatulodColors.line,
    outlineVariant = LightPatulodColors.line,
    error = LightPatulodColors.danger,
    onError = White,
)

private val DarkScheme = darkColorScheme(
    primary = Lime,
    onPrimary = Black,
    primaryContainer = Lime,
    onPrimaryContainer = Black,
    secondary = Lime,
    onSecondary = Black,
    background = DarkPatulodColors.page,
    onBackground = DarkPatulodColors.ink,
    surface = DarkPatulodColors.surface,
    onSurface = DarkPatulodColors.ink,
    surfaceVariant = DarkPatulodColors.mist,
    onSurfaceVariant = DarkPatulodColors.inkSecondary,
    surfaceContainerLowest = DarkPatulodColors.page,
    surfaceContainerLow = DarkPatulodColors.surface,
    surfaceContainer = DarkPatulodColors.surface,
    surfaceContainerHigh = DarkPatulodColors.mist,
    surfaceContainerHighest = DarkPatulodColors.mist,
    outline = DarkPatulodColors.line,
    outlineVariant = DarkPatulodColors.line,
    error = DarkPatulodColors.danger,
    onError = Black,
)

/**
 * No dynamic colour: the palette is the brand, and the wallpaper does not get
 * to change it. Dark theme follows the system setting.
 */
@Composable
fun PatulodTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalPatulodColors provides if (darkTheme) DarkPatulodColors else LightPatulodColors,
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkScheme else LightScheme,
            typography = PatulodTypography,
            shapes = PatulodShapes,
            content = content,
        )
    }
}

/** `PatulodTheme.colors.lime`: the tokens Material has no slot for. */
object PatulodTheme {
    val colors: PatulodColors
        @Composable get() = LocalPatulodColors.current
}

/**
 * Sets the status-bar icon colour when the calling screen arrives.
 *
 * Screens under the black frame want light icons; the lime onboarding screen
 * wants dark ones. Every screen declares its own, and nothing is restored on
 * leaving: during a navigation transition the outgoing screen is disposed
 * *after* the incoming one has set its colour, so a restore would undo it.
 */
@Composable
fun StatusBarIcons(darkIcons: Boolean) {
    val view = LocalView.current
    if (view.isInEditMode) return
    DisposableEffect(view, darkIcons) {
        val window = (view.context as? Activity)?.window
        window?.let { WindowCompat.getInsetsController(it, view).isAppearanceLightStatusBars = darkIcons }
        onDispose { }
    }
}

/** The colour behind a status chip and the word on it. */
internal data class ChipColors(val container: Color, val content: Color)
