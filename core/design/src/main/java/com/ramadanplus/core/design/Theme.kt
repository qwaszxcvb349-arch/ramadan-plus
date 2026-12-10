package com.ramadanplus.core.design

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val OnDarkPrimary = Color(0xFFF3F6FB)
private val OnDarkSecondary = Color(0xFFA9B7CC)

/**
 * The night scheme: navy behind everything, gold as the accent, cream text.
 *
 * Public so a screen that must stay on navy can ask for it, instead of copying the colours.
 */
val NightScheme = darkColorScheme(
    primary = GoldSoft,
    onPrimary = NavyDeep,
    secondary = GoldDeep,
    onSecondary = NavyDeep,
    background = NavyDeep,
    onBackground = OnDarkPrimary,
    surface = NavySurface,
    onSurface = OnDarkPrimary,
    surfaceVariant = NavySurfaceHigh,
    onSurfaceVariant = OnDarkSecondary,
    outline = NavyLine,
    error = AlertRed,
)

/**
 * The scheme the Quran screens were approved on: cream behind everything, gold as the accent, ink
 * for text, white cards on the cream.
 *
 * Public so a screen that must stay cream can ask for it, and so a test can measure its contrast.
 */
val CreamScheme = lightColorScheme(
    primary = GoldDeep,
    onPrimary = CreamSurface,
    secondary = GoldSoft,
    onSecondary = InkPrimary,
    background = CreamBackground,
    onBackground = InkPrimary,
    surface = CreamSurface,
    onSurface = InkPrimary,
    surfaceVariant = CreamLine,
    onSurfaceVariant = InkSecondary,
    outline = CreamLine,
    error = AlertRed,
)

/**
 * Navy-night and soft-gold theme with a cream counterpart (spec Phase 2). It follows the system's
 * dark setting, which is how the approved screens were photographed.
 *
 * The app is Arabic and RTL; layout direction is set once at the activity level, not here.
 */
@Composable
fun RamadanPlusTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) NightScheme else CreamScheme,
        typography = RamadanTypography,
        content = content,
    )
}
