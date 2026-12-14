package com.ramadanplus.core.design.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.ramadanplus.core.design.AlertRed
import com.ramadanplus.core.design.AlertRedDeep
import com.ramadanplus.core.design.AlertRedSoft
import com.ramadanplus.core.design.CreamBackground
import com.ramadanplus.core.design.CreamLine
import com.ramadanplus.core.design.CreamOutline
import com.ramadanplus.core.design.CreamSurface
import com.ramadanplus.core.design.GoldBright
import com.ramadanplus.core.design.GoldDeep
import com.ramadanplus.core.design.GoldInk
import com.ramadanplus.core.design.GoldSoft
import com.ramadanplus.core.design.InkPrimary
import com.ramadanplus.core.design.InkSecondary
import com.ramadanplus.core.design.NavyDeep
import com.ramadanplus.core.design.NavyLine
import com.ramadanplus.core.design.NavySurface
import com.ramadanplus.core.design.NavySurfaceHigh
import com.ramadanplus.core.design.OnDarkPrimary
import com.ramadanplus.core.design.OnDarkSecondary

/**
 * A palette the person can pick: a name in their language, and the roles to draw by day and by night.
 *
 * A palette is a complete set of roles, not one accent colour, because the surfaces are what make the
 * app look like itself. The accent is the part they can change freely on top, and that lives in
 * [scheme] rather than here.
 */
data class PalettePreset(
    val id: String,
    val nameAr: String,
    val day: PaletteTokens,
    val night: PaletteTokens,
) {

    fun tokens(dark: Boolean): PaletteTokens = if (dark) night else day

    /**
     * The scheme for this palette, with [accentHue] replacing its accent when one is given.
     *
     * A hue that cannot clear the text floor on this palette's paper is refused by returning the
     * palette's own scheme unchanged; the picker never calls this with a hue it has not validated,
     * and `AccentSchemeTest` checks the pair either way.
     */
    fun scheme(dark: Boolean, accentHue: Double? = null): ColorScheme {
        val base = tokens(dark)
        if (accentHue == null) return base.scheme()
        val accent = AccentMath.accentFor(accentHue, base.background) ?: return base.scheme()
        val fill = AccentMath.accentFor(accentHue, base.background, AccentMath.LARGE_FLOOR) ?: accent
        val container = AccentMath.inGamut(
            Oklch(l = if (base.dark) 0.26 else 0.93, c = 0.045, h = accentHue),
        ) ?: base.primaryContainer
        val onContainer = AccentMath.accentFor(accentHue, container) ?: base.onPrimaryContainer
        return base.copy(
            primary = accent,
            onPrimary = AccentMath.inkOn(accent, base.surface, base.background),
            inversePrimary = fill,
            secondary = fill,
            onSecondary = AccentMath.inkOn(fill, base.surface, base.background),
            primaryContainer = container,
            onPrimaryContainer = onContainer,
            secondaryContainer = container,
            onSecondaryContainer = onContainer,
            surfaceTint = accent,
        ).scheme()
    }
}

/**
 * The palettes that ship.
 *
 * [PaperAndGold] is not a new palette: it is the values the approved screens were photographed with,
 * copied role for role, so an install that never opens the picker looks exactly as it does today.
 * `PaletteIdentityTest` compares it with [com.ramadanplus.core.design.CreamScheme] and
 * [com.ramadanplus.core.design.NightScheme] and fails on any difference.
 */
object Palettes {

    val PaperAndGold = PalettePreset(
        id = "paper_gold",
        nameAr = "ورق وذهب",
        day = PaletteTokens(
            background = CreamBackground.argb,
            onBackground = InkPrimary.argb,
            surface = CreamSurface.argb,
            onSurface = InkPrimary.argb,
            surfaceVariant = CreamLine.argb,
            onSurfaceVariant = InkSecondary.argb,
            primary = GoldInk.argb,
            onPrimary = CreamSurface.argb,
            primaryContainer = GoldBright.argb,
            onPrimaryContainer = InkPrimary.argb,
            inversePrimary = GoldSoft.argb,
            secondary = GoldSoft.argb,
            onSecondary = InkPrimary.argb,
            secondaryContainer = GoldSoft.argb,
            onSecondaryContainer = InkPrimary.argb,
            tertiary = InkSecondary.argb,
            onTertiary = CreamSurface.argb,
            tertiaryContainer = CreamLine.argb,
            onTertiaryContainer = InkPrimary.argb,
            surfaceTint = GoldDeep.argb,
            inverseSurface = NavyDeep.argb,
            inverseOnSurface = OnDarkPrimary.argb,
            error = AlertRed.argb,
            onError = CreamSurface.argb,
            errorContainer = AlertRedSoft.argb,
            onErrorContainer = AlertRedDeep.argb,
            outline = CreamOutline.argb,
            outlineVariant = CreamLine.argb,
            scrim = Color.Black.argb,
            surfaceBright = CreamSurface.argb,
            surfaceDim = CreamLine.argb,
            surfaceContainer = CreamBackground.argb,
            surfaceContainerLow = CreamBackground.argb,
            surfaceContainerLowest = CreamSurface.argb,
            surfaceContainerHigh = CreamLine.argb,
            surfaceContainerHighest = CreamLine.argb,
            dark = false,
        ),
        night = PaletteTokens(
            background = NavyDeep.argb,
            onBackground = OnDarkPrimary.argb,
            surface = NavySurface.argb,
            onSurface = OnDarkPrimary.argb,
            surfaceVariant = NavySurfaceHigh.argb,
            onSurfaceVariant = OnDarkSecondary.argb,
            primary = GoldSoft.argb,
            onPrimary = NavyDeep.argb,
            primaryContainer = NavySurfaceHigh.argb,
            onPrimaryContainer = GoldSoft.argb,
            inversePrimary = GoldDeep.argb,
            secondary = GoldDeep.argb,
            onSecondary = NavyDeep.argb,
            secondaryContainer = GoldSoft.argb,
            onSecondaryContainer = NavyDeep.argb,
            tertiary = OnDarkSecondary.argb,
            onTertiary = NavyDeep.argb,
            tertiaryContainer = NavySurface.argb,
            onTertiaryContainer = OnDarkPrimary.argb,
            surfaceTint = GoldSoft.argb,
            inverseSurface = OnDarkPrimary.argb,
            inverseOnSurface = NavyDeep.argb,
            error = AlertRed.argb,
            onError = CreamSurface.argb,
            errorContainer = AlertRedSoft.argb,
            onErrorContainer = AlertRedDeep.argb,
            outline = NavyLine.argb,
            outlineVariant = NavyLine.argb,
            scrim = Color.Black.argb,
            surfaceBright = NavySurfaceHigh.argb,
            surfaceDim = NavyDeep.argb,
            surfaceContainer = NavySurface.argb,
            surfaceContainerLow = NavyDeep.argb,
            surfaceContainerLowest = NavyDeep.argb,
            surfaceContainerHigh = NavySurfaceHigh.argb,
            surfaceContainerHighest = NavySurfaceHigh.argb,
            dark = true,
        ),
    )

    /** Every palette the picker offers, in the order it offers them. */
    val all: List<PalettePreset> = listOf(PaperAndGold)

    val default: PalettePreset = PaperAndGold
}

private val Color.argb: Int get() = toArgb()
