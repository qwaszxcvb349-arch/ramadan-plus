package com.ramadanplus.core.design

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

internal val OnDarkPrimary = Color(0xFFF3F6FB)
internal val OnDarkSecondary = Color(0xFFA9B7CC)

/**
 * Every role of both schemes is set here on purpose, including the ones no screen draws yet.
 *
 * Material fills anything a scheme leaves unset with its own baseline palette, and the baseline is
 * purple. That is not a colour that reads as "wrong" in review; it reads as wrong on the phone. It
 * happened once already: `FilterChip` takes its selected fill from `secondaryContainer`, nothing
 * set `secondaryContainer`, so the first chips in the app came out lavender on cream. `ThemeRolesTest`
 * now fails if any role in either scheme is still the baseline value, so the next component with a
 * container colour cannot do this quietly.
 *
 * The rule that decides each value: text that a person reads has to clear 4.5:1 against what sits
 * behind it, and the pairs that matter are asserted in `ThemeRolesTest`.
 */

/**
 * The night scheme: navy behind everything, gold as the accent, cream text.
 *
 * Chips are the accent surface here, so they are gold with navy on them (9.71:1), which mirrors the
 * cream scheme's gold chip with ink on it (8.72:1).
 */
val NightScheme = darkColorScheme(
    primary = GoldSoft,
    onPrimary = NavyDeep,
    primaryContainer = NavySurfaceHigh,
    onPrimaryContainer = GoldSoft,
    inversePrimary = GoldDeep,
    secondary = GoldDeep,
    onSecondary = NavyDeep,
    secondaryContainer = GoldSoft,
    onSecondaryContainer = NavyDeep,
    tertiary = OnDarkSecondary,
    onTertiary = NavyDeep,
    tertiaryContainer = NavySurface,
    onTertiaryContainer = OnDarkPrimary,
    background = NavyDeep,
    onBackground = OnDarkPrimary,
    surface = NavySurface,
    onSurface = OnDarkPrimary,
    surfaceVariant = NavySurfaceHigh,
    onSurfaceVariant = OnDarkSecondary,
    surfaceTint = GoldSoft,
    inverseSurface = OnDarkPrimary,
    inverseOnSurface = NavyDeep,
    error = AlertRed,
    onError = CreamSurface,
    errorContainer = AlertRedSoft,
    onErrorContainer = AlertRedDeep,
    outline = NavyLine,
    outlineVariant = NavyLine,
    scrim = Color.Black,
    surfaceBright = NavySurfaceHigh,
    surfaceDim = NavyDeep,
    surfaceContainer = NavySurface,
    surfaceContainerLow = NavyDeep,
    surfaceContainerLowest = NavyDeep,
    surfaceContainerHigh = NavySurfaceHigh,
    surfaceContainerHighest = NavySurfaceHigh,
)

/**
 * The scheme the Quran screens were approved on: cream behind everything, gold as the accent, ink
 * for text, white cards on the cream.
 *
 * Public so a screen that must stay cream can ask for it, and so a test can measure its contrast.
 */
val CreamScheme = lightColorScheme(
    // GoldInk, not GoldDeep: primary is the role text is drawn in on paper, and GoldDeep measures
    // 2.95:1 there. The decorative gold (GoldSoft surfaces, GoldBright, GoldAccent) is unchanged.
    primary = GoldInk,
    onPrimary = CreamSurface,
    primaryContainer = GoldBright,
    onPrimaryContainer = InkPrimary,
    inversePrimary = GoldSoft,
    secondary = GoldSoft,
    onSecondary = InkPrimary,
    secondaryContainer = GoldSoft,
    onSecondaryContainer = InkPrimary,
    tertiary = InkSecondary,
    onTertiary = CreamSurface,
    tertiaryContainer = CreamLine,
    onTertiaryContainer = InkPrimary,
    background = CreamBackground,
    onBackground = InkPrimary,
    surface = CreamSurface,
    onSurface = InkPrimary,
    surfaceVariant = CreamLine,
    onSurfaceVariant = InkSecondary,
    surfaceTint = GoldDeep,
    inverseSurface = NavyDeep,
    inverseOnSurface = OnDarkPrimary,
    error = AlertRed,
    onError = CreamSurface,
    errorContainer = AlertRedSoft,
    onErrorContainer = AlertRedDeep,
    outline = CreamOutline,
    outlineVariant = CreamLine,
    scrim = Color.Black,
    surfaceBright = CreamSurface,
    surfaceDim = CreamLine,
    surfaceContainer = CreamBackground,
    surfaceContainerLow = CreamBackground,
    surfaceContainerLowest = CreamSurface,
    surfaceContainerHigh = CreamLine,
    surfaceContainerHighest = CreamLine,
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
    /**
     * What the person chose, or null when they have chosen nothing.
     *
     * Null is not "no theme": it is the app exactly as it shipped, which is the values the approved
     * screens were photographed with. A choice that names a palette this build does not have resolves
     * to null too, so an old stored value cannot leave the app without colours.
     */
    choice: com.ramadanplus.core.design.theme.ThemeChoice? = null,
    content: @Composable () -> Unit,
) {
    val scheme = choice?.resolve(darkTheme) ?: if (darkTheme) NightScheme else CreamScheme
    MaterialTheme(
        colorScheme = scheme,
        typography = RamadanTypography,
        content = content,
    )
}
