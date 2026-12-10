package com.ramadanplus.core.design

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val OnDarkPrimary = Color(0xFFF3F6FB)
private val OnDarkSecondary = Color(0xFFA9B7CC)

private val DarkColors = darkColorScheme(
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

private val LightColors = lightColorScheme(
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
 * Navy-night and soft-gold theme with a light counterpart (spec Phase 2).
 * The app is Arabic and RTL; layout direction is set once at the activity level.
 */
@Composable
fun RamadanPlusTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = RamadanTypography,
        content = content,
    )
}
