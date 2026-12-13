package com.patulod.core.designsystem

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/*
 * Plus Jakarta Sans, the face of the ride reference (design/reference), bundled
 * as one variable font in res/font (SIL Open Font License; see
 * android/licenses). It is bundled rather than downloadable because
 * downloadable fonts go through Play Services.
 */

/**
 * One weight of the variable font. The weight axis has to be set explicitly:
 * the plain `Font(resId, weight)` overload only labels the entry and leaves the
 * file at its default instance, so every weight would draw as Regular.
 */
@OptIn(ExperimentalTextApi::class)
private fun jakarta(weight: FontWeight) = Font(
    resId = R.font.plus_jakarta_sans,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)

val PlusJakartaSans = FontFamily(
    jakarta(FontWeight.Normal),
    jakarta(FontWeight.Medium),
    jakarta(FontWeight.SemiBold),
    jakarta(FontWeight.Bold),
)

private fun style(size: Int, line: Int, weight: FontWeight, tracking: Double = 0.0) = TextStyle(
    fontFamily = PlusJakartaSans,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = tracking.em,
)

val PatulodTypography = Typography(
    // "Errands and rides, done locally." — the onboarding headline.
    displayLarge = style(40, 44, FontWeight.Bold, -0.03),
    displayMedium = style(34, 40, FontWeight.Bold, -0.02),
    displaySmall = style(30, 36, FontWeight.SemiBold, -0.02),
    // A page's own title: "You've arrived", "Plan your ride".
    headlineLarge = style(30, 36, FontWeight.SemiBold, -0.02),
    // A sheet's headline: "Jun is on the way".
    headlineMedium = style(25, 31, FontWeight.SemiBold, -0.015),
    headlineSmall = style(21, 27, FontWeight.SemiBold, -0.01),
    // Screen titles in a top bar: "My errands".
    titleLarge = style(19, 24, FontWeight.SemiBold, -0.01),
    // Section headings: "Suggestions".
    titleMedium = style(17, 22, FontWeight.SemiBold),
    // List rows and card names: "Home", "Jun Dela Cruz".
    titleSmall = style(16, 21, FontWeight.Medium),
    bodyLarge = style(16, 22, FontWeight.Normal),
    bodyMedium = style(14, 20, FontWeight.Normal),
    bodySmall = style(12, 16, FontWeight.Normal),
    // Buttons.
    labelLarge = style(16, 20, FontWeight.SemiBold),
    // Chips.
    labelMedium = style(13, 16, FontWeight.Medium),
    labelSmall = style(11, 14, FontWeight.Medium),
)

/** Styles the Material scale has no slot for. */
object PatulodTextStyles {
    /** What an errand pays. The largest figure on a card, read first and often alone. */
    val money = style(24, 30, FontWeight.Bold, -0.02)

    /** "5" over "min" in the black arrival badge. */
    val estimate = style(26, 30, FontWeight.Bold, -0.02)

    /** The plate number, as stamped: "NBC 1234". */
    val plate = style(24, 28, FontWeight.Bold, 0.04)

    /** The small capitals over a plate and other tags: "PILIPINAS". */
    val overline = style(9, 12, FontWeight.SemiBold, 0.14)
}
