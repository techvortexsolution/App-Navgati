package com.vortex.pumpkhoj.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.vortex.pumpkhoj.R

/** Plus Jakarta Sans (SIL OFL 1.1), a variable font. Weights map onto the wght axis (API 26+). */
@OptIn(ExperimentalTextApi::class)
private fun jakarta(w: Int) = Font(
    R.font.jakarta, FontWeight(w),
    variationSettings = FontVariation.Settings(FontVariation.weight(w)),
)

val Jakarta = FontFamily(jakarta(400), jakarta(500), jakarta(600), jakarta(700), jakarta(800))

private fun style(size: Int, line: Int, weight: Int, tracking: Double = 0.0) = TextStyle(
    fontFamily = Jakarta, fontSize = size.sp, lineHeight = line.sp,
    fontWeight = FontWeight(weight), letterSpacing = tracking.sp,
)

/** Scales every style by the ssp factor (see Dimens.kt). */
fun Typography.scaled(f: Float): Typography = if (f == 1f) this else Typography(
    displayLarge.x(f), displayMedium.x(f), displaySmall.x(f), headlineLarge.x(f), headlineMedium.x(f), headlineSmall.x(f),
    titleLarge.x(f), titleMedium.x(f), titleSmall.x(f), bodyLarge.x(f), bodyMedium.x(f), bodySmall.x(f),
    labelLarge.x(f), labelMedium.x(f), labelSmall.x(f),
)

private fun TextStyle.x(f: Float) = copy(fontSize = fontSize * f, lineHeight = lineHeight * f, letterSpacing = letterSpacing * f)

val AppTypography = Typography(
    displayLarge = style(56, 62, 800, -1.5),
    displayMedium = style(44, 50, 800, -1.0),
    displaySmall = style(36, 42, 800, -0.8),
    headlineLarge = style(32, 38, 800, -0.6),
    headlineMedium = style(28, 34, 800, -0.5),
    headlineSmall = style(23, 29, 700, -0.3),
    titleLarge = style(20, 26, 700, -0.2),
    titleMedium = style(16, 22, 700, -0.1),
    titleSmall = style(14, 20, 700),
    bodyLarge = style(16, 24, 400, 0.1),
    bodyMedium = style(14, 21, 400, 0.1),
    bodySmall = style(12, 17, 500, 0.1),
    labelLarge = style(14, 18, 700, 0.1),
    labelMedium = style(12, 16, 700, 0.3),
    labelSmall = style(11, 14, 600, 0.3),
)
