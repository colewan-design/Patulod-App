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
 * Inter Tight, the reference board's face, bundled as one variable font in
 * res/font (SIL Open Font License; see android/licenses). It is bundled rather
 * than downloadable because downloadable fonts go through Play Services.
 */

/**
 * One weight of the variable font. The weight axis has to be set explicitly:
 * the plain `Font(resId, weight)` overload only labels the entry and leaves the
 * file at its default instance, so every weight would draw as Regular.
 */
@OptIn(ExperimentalTextApi::class)
private fun interTight(weight: FontWeight) = Font(
    resId = R.font.inter_tight,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)

val InterTight = FontFamily(
    interTight(FontWeight.Normal),
    interTight(FontWeight.Medium),
    interTight(FontWeight.SemiBold),
    interTight(FontWeight.Bold),
)

private fun style(size: Int, line: Int, weight: FontWeight, tracking: Double = 0.0) = TextStyle(
    fontFamily = InterTight,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = tracking.em,
)

val PatulodTypography = Typography(
    // "Errands. Done locally." — the onboarding headline, set tight.
    displayLarge = style(46, 48, FontWeight.Bold, -0.03),
    displayMedium = style(38, 42, FontWeight.Bold, -0.03),
    displaySmall = style(32, 36, FontWeight.SemiBold, -0.02),
    // The errand code on the current-errand card: "PT-1042".
    headlineLarge = style(30, 36, FontWeight.SemiBold, -0.02),
    headlineMedium = style(26, 32, FontWeight.SemiBold, -0.01),
    headlineSmall = style(22, 28, FontWeight.Medium, -0.01),
    // Screen titles on the frame: "Track errand".
    titleLarge = style(21, 26, FontWeight.Medium),
    // Section headings: "Active errands".
    titleMedium = style(17, 22, FontWeight.Medium),
    titleSmall = style(15, 20, FontWeight.Medium),
    bodyLarge = style(16, 22, FontWeight.Normal),
    bodyMedium = style(14, 20, FontWeight.Normal),
    bodySmall = style(12, 16, FontWeight.Normal),
    // Buttons.
    labelLarge = style(16, 20, FontWeight.Medium),
    // Status chips.
    labelMedium = style(13, 16, FontWeight.Medium),
    labelSmall = style(11, 14, FontWeight.Medium),
)

/** Styles the Material scale has no slot for. */
object PatulodTextStyles {
    /** What an errand pays. The largest figure on a card, read first and often alone. */
    val money = style(28, 32, FontWeight.SemiBold, -0.02)

    /** "25 min" on the floating estimate card. */
    val estimate = style(28, 32, FontWeight.SemiBold, -0.02)
}
