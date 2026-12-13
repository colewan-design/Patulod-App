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

/** The reference rounds everything generously, and its sheets most of all. */
val PatulodShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/** Radii the screens are built from. */
object Radii {
    /** Chips and small tags: "Verified", "1 passenger". */
    val chip = 8.dp

    /** Buttons, the search bar, tiles, cards and highlight blocks. */
    val tile = 16.dp

    /** Cards that hold several rows: the rider card, the stops card. */
    val card = 18.dp

    /** Sheets over a map and the hero's curve. */
    val sheet = 28.dp

    /** The slider thumb. */
    val thumb = 12.dp
}

/*
 * Material's `primary` is the action colour: near-black in light theme and
 * near-white in dark. Stock controls that reach for it (a checked switch, a
 * cursor, a spinner) then match the primary button.
 */
private val LightScheme = lightColorScheme(
    primary = LightPatulodColors.action,
    onPrimary = LightPatulodColors.onAction,
    primaryContainer = LightPatulodColors.mist,
    onPrimaryContainer = LightPatulodColors.ink,
    secondary = LightPatulodColors.accent,
    onSecondary = LightPatulodColors.onAccent,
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
    primary = DarkPatulodColors.action,
    onPrimary = DarkPatulodColors.onAction,
    primaryContainer = DarkPatulodColors.mist,
    onPrimaryContainer = DarkPatulodColors.ink,
    secondary = DarkPatulodColors.accent,
    onSecondary = DarkPatulodColors.onAccent,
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

/** `PatulodTheme.colors.pickup`: the tokens Material has no slot for. */
object PatulodTheme {
    val colors: PatulodColors
        @Composable get() = LocalPatulodColors.current
}

/**
 * Sets the status-bar icon colour when the calling screen arrives.
 *
 * Most screens are white and want dark icons; the black hero of "Plan your
 * ride" wants light ones. Every screen declares its own, and nothing is restored on
 * leaving: during a navigation transition the outgoing screen is disposed
 * *after* the incoming one has set its colour, so a restore would undo it.
 */
@Composable
fun StatusBarIcons(darkIcons: Boolean = !PatulodTheme.colors.isDark) {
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
