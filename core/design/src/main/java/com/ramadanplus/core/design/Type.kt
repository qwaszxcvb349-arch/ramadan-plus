package com.ramadanplus.core.design

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Arabic-first type scale for the whole app, built from the numbers in [TypeScale].
 *
 * The system font family for now: a bundled Arabic typeface is a licensing decision (which face,
 * under which licence, shipped how), not something to hardcode here. The Quran's own faces stay in
 * the Quran module, next to their licence files.
 */
private fun TypeStep.asTextStyle(): TextStyle = TextStyle(
    fontFamily = FontFamily.Default,
    fontWeight = FontWeight(weight),
    fontSize = sizeSp.sp,
    lineHeight = lineHeightSp.sp,
    letterSpacing = 0.sp,
)

val RamadanTypography = Typography(
    displaySmall = TypeScale.displaySmall.asTextStyle(),
    headlineMedium = TypeScale.headlineMedium.asTextStyle(),
    headlineSmall = TypeScale.headlineSmall.asTextStyle(),
    titleLarge = TypeScale.titleLarge.asTextStyle(),
    titleMedium = TypeScale.titleMedium.asTextStyle(),
    bodyLarge = TypeScale.bodyLarge.asTextStyle(),
    bodyMedium = TypeScale.bodyMedium.asTextStyle(),
    bodySmall = TypeScale.bodySmall.asTextStyle(),
    labelLarge = TypeScale.labelLarge.asTextStyle(),
    labelMedium = TypeScale.labelMedium.asTextStyle(),
    labelSmall = TypeScale.labelSmall.asTextStyle(),
)
