package com.ramadanplus.core.design.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * One palette's roles, as ARGB values, with no Material in them yet.
 *
 * The point of this type is that a palette is data: the theme the app draws is built from a set of
 * these, so a new palette is a new value rather than a new copy of the colour scheme. Every role the
 * app's scheme sets is here, including the ones no screen draws yet, for the reason `ThemeRolesTest`
 * already gives: Material fills an unset role with its baseline purple.
 *
 * The default palette encodes the values the approved screens were built on, so a fresh install
 * builds the same scheme it has today; `PaletteIdentityTest` proves that role for role.
 */
data class PaletteTokens(
    val background: Int,
    val onBackground: Int,
    val surface: Int,
    val onSurface: Int,
    val surfaceVariant: Int,
    val onSurfaceVariant: Int,
    val primary: Int,
    val onPrimary: Int,
    val primaryContainer: Int,
    val onPrimaryContainer: Int,
    val inversePrimary: Int,
    val secondary: Int,
    val onSecondary: Int,
    val secondaryContainer: Int,
    val onSecondaryContainer: Int,
    val tertiary: Int,
    val onTertiary: Int,
    val tertiaryContainer: Int,
    val onTertiaryContainer: Int,
    val surfaceTint: Int,
    val inverseSurface: Int,
    val inverseOnSurface: Int,
    val error: Int,
    val onError: Int,
    val errorContainer: Int,
    val onErrorContainer: Int,
    val outline: Int,
    val outlineVariant: Int,
    val scrim: Int,
    val surfaceBright: Int,
    val surfaceDim: Int,
    val surfaceContainer: Int,
    val surfaceContainerLow: Int,
    val surfaceContainerLowest: Int,
    val surfaceContainerHigh: Int,
    val surfaceContainerHighest: Int,
    /** True for a palette meant to be drawn on a dark ground. */
    val dark: Boolean,
) {

    /** This palette as a Material scheme. Every role is set; nothing is left to the baseline. */
    fun scheme(): ColorScheme {
        val builder = if (dark) darkColorScheme() else lightColorScheme()
        return builder.copy(
            background = background.color,
            onBackground = onBackground.color,
            surface = surface.color,
            onSurface = onSurface.color,
            surfaceVariant = surfaceVariant.color,
            onSurfaceVariant = onSurfaceVariant.color,
            primary = primary.color,
            onPrimary = onPrimary.color,
            primaryContainer = primaryContainer.color,
            onPrimaryContainer = onPrimaryContainer.color,
            inversePrimary = inversePrimary.color,
            secondary = secondary.color,
            onSecondary = onSecondary.color,
            secondaryContainer = secondaryContainer.color,
            onSecondaryContainer = onSecondaryContainer.color,
            tertiary = tertiary.color,
            onTertiary = onTertiary.color,
            tertiaryContainer = tertiaryContainer.color,
            onTertiaryContainer = onTertiaryContainer.color,
            surfaceTint = surfaceTint.color,
            inverseSurface = inverseSurface.color,
            inverseOnSurface = inverseOnSurface.color,
            error = error.color,
            onError = onError.color,
            errorContainer = errorContainer.color,
            onErrorContainer = onErrorContainer.color,
            outline = outline.color,
            outlineVariant = outlineVariant.color,
            scrim = scrim.color,
            surfaceBright = surfaceBright.color,
            surfaceDim = surfaceDim.color,
            surfaceContainer = surfaceContainer.color,
            surfaceContainerLow = surfaceContainerLow.color,
            surfaceContainerLowest = surfaceContainerLowest.color,
            surfaceContainerHigh = surfaceContainerHigh.color,
            surfaceContainerHighest = surfaceContainerHighest.color,
        )
    }
}

private val Int.color: Color get() = Color(this)
