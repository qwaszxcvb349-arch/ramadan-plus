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

/**
 * One palette from the values a designer names, with the rest of the roles derived the same way for
 * every preset - so a new palette is a short table and cannot quietly disagree with the others about
 * what `secondaryContainer` means.
 */
private fun tokens(
    paper: Long, surface: Long, sunk: Long, ink: Long, inkSoft: Long, hairline: Long,
    accent: Long, onAccent: Long, accentFill: Long, accentCont: Long, onAccentCont: Long,
    hero: Long, onHero: Long, error: Long, onError: Long, errorContainer: Long, onErrorContainer: Long,
    dark: Boolean,
): PaletteTokens = PaletteTokens(
    background = paper.toInt(),
    onBackground = ink.toInt(),
    surface = surface.toInt(),
    onSurface = ink.toInt(),
    surfaceVariant = sunk.toInt(),
    onSurfaceVariant = inkSoft.toInt(),
    primary = accent.toInt(),
    onPrimary = onAccent.toInt(),
    primaryContainer = accentCont.toInt(),
    onPrimaryContainer = onAccentCont.toInt(),
    inversePrimary = accentFill.toInt(),
    secondary = accentFill.toInt(),
    onSecondary = onAccent.toInt(),
    secondaryContainer = accentCont.toInt(),
    onSecondaryContainer = onAccentCont.toInt(),
    tertiary = inkSoft.toInt(),
    onTertiary = surface.toInt(),
    tertiaryContainer = sunk.toInt(),
    onTertiaryContainer = ink.toInt(),
    surfaceTint = accent.toInt(),
    inverseSurface = hero.toInt(),
    inverseOnSurface = onHero.toInt(),
    error = error.toInt(),
    onError = onError.toInt(),
    errorContainer = errorContainer.toInt(),
    onErrorContainer = onErrorContainer.toInt(),
    outline = hairline.toInt(),
    outlineVariant = hairline.toInt(),
    scrim = 0xFF000000.toInt(),
    surfaceBright = surface.toInt(),
    surfaceDim = sunk.toInt(),
    surfaceContainer = paper.toInt(),
    surfaceContainerLow = paper.toInt(),
    surfaceContainerLowest = surface.toInt(),
    surfaceContainerHigh = sunk.toInt(),
    surfaceContainerHighest = sunk.toInt(),
    dark = dark,
)


/** An Int ARGB as the Long the token table takes. */
private fun Int.argbLong(): Long = toLong() and 0xFFFFFFFFL

/**
 * The night half of a palette that only defines a day.
 *
 * Palm and clay arrive with one table each; a person who picks one still expects the app to go dark at
 * night. So the night is the shared night ground with the *same hue*, and its lightness comes from
 * [AccentMath] against that ground - the app owns lightness, which is the rule the picker rests on.
 */
private fun nightFor(dayAccent: Int): PaletteTokens {
    val paper = 0xFF0D1524.toInt()
    val hue = AccentMath.hueOf(dayAccent)
    val accent = AccentMath.accentFor(hue, paper) ?: 0xFFE3BE62.toInt()
    val fill = AccentMath.accentFor(hue, paper, AccentMath.LARGE_FLOOR) ?: accent
    val container = AccentMath.inGamut(Oklch(0.26, 0.045, hue)) ?: 0xFF2E3955.toInt()
    val onContainer = AccentMath.accentFor(hue, container) ?: 0xFFF1D58A.toInt()
    return tokens(
        paper = 0xFF0D1524, surface = 0xFF151F35, sunk = 0xFF1D2942,
        ink = 0xFFEEE7D7, inkSoft = 0xFFA8B0C0, hairline = 0xFF26324D,
        accent = accent.argbLong(),
        onAccent = AccentMath.inkOn(accent, 0xFF151F35.toInt(), paper).argbLong(),
        accentFill = fill.argbLong(), accentCont = container.argbLong(), onAccentCont = onContainer.argbLong(),
        hero = 0xFF1E2D4F, onHero = 0xFFF3ECDC,
        error = 0xFFFFB4AB, onError = 0xFF0D1524L,
        errorContainer = 0xFF3A1418, onErrorContainer = 0xFFFFDAD6,
        dark = true,
    )
}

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


    /** نخيل: the spec's own token table, mapped role for role. */
    val Palm = PalettePreset(
        id = "palm",
        nameAr = "نخيل",
        day = tokens(
            paper = 0xFFF4F2E9, surface = 0xFFFFFEF9, sunk = 0xFFE8E6D8,
            ink = 0xFF0E2B24, inkSoft = 0xFF4E6159, hairline = 0xFFD6D8C4,
            accent = 0xFF2A6649, onAccent = 0xFFFFFEF9, accentFill = 0xFF3A845F,
            accentCont = 0xFFD8EBDC, onAccentCont = 0xFF174632,
            hero = 0xFF0F3B31, onHero = 0xFFF4F2E9,
            error = 0xFFB3261E, onError = 0xFFFFFEF9,
            errorContainer = 0xFFFADAD6, onErrorContainer = 0xFF5C120C,
            dark = false,
        ),
        night = nightFor(0xFF2A6649.toInt()),
    )

    /** طين: the spec's own token table, mapped role for role. */
    val Clay = PalettePreset(
        id = "clay",
        nameAr = "طين",
        day = tokens(
            paper = 0xFFF8F0E7, surface = 0xFFFFFBF6, sunk = 0xFFEDE0D1,
            ink = 0xFF2B1722, inkSoft = 0xFF6A5560, hairline = 0xFFE5D6C6,
            accent = 0xFF9A3D28, onAccent = 0xFFFFFBF6, accentFill = 0xFFB24D35,
            accentCont = 0xFFF6DACB, onAccentCont = 0xFF6E2616,
            hero = 0xFF3B1E2E, onHero = 0xFFF8F0E7,
            error = 0xFFB3261E, onError = 0xFFFFFBF6,
            errorContainer = 0xFFFADAD6, onErrorContainer = 0xFF5C120C,
            dark = false,
        ),
        night = nightFor(0xFF9A3D28.toInt()),
    )

    /** ليل: the spec's own token table, mapped role for role. */
    val Night = PalettePreset(
        id = "night",
        nameAr = "ليل",
        day = tokens(
            paper = 0xFF0D1524, surface = 0xFF151F35, sunk = 0xFF1D2942,
            ink = 0xFFEEE7D7, inkSoft = 0xFFA8B0C0, hairline = 0xFF26324D,
            accent = 0xFFE3BE62, onAccent = 0xFF0D1524, accentFill = 0xFFD2A63C,
            accentCont = 0xFF2E3955, onAccentCont = 0xFFF1D58A,
            hero = 0xFF1E2D4F, onHero = 0xFFF3ECDC,
            error = 0xFFFFB4AB, onError = 0xFF151F35,
            errorContainer = 0xFF3A1418, onErrorContainer = 0xFFFFDAD6,
            dark = true,
        ),
        night = tokens(
            paper = 0xFF0D1524, surface = 0xFF151F35, sunk = 0xFF1D2942,
            ink = 0xFFEEE7D7, inkSoft = 0xFFA8B0C0, hairline = 0xFF26324D,
            accent = 0xFFE3BE62, onAccent = 0xFF0D1524, accentFill = 0xFFD2A63C,
            accentCont = 0xFF2E3955, onAccentCont = 0xFFF1D58A,
            hero = 0xFF1E2D4F, onHero = 0xFFF3ECDC,
            error = 0xFFFFB4AB, onError = 0xFF0D1524,
            errorContainer = 0xFF3A1418, onErrorContainer = 0xFFFFDAD6,
            dark = true,
        ),
    )
    /** Every palette the picker offers, in the order it offers them. */
    val all: List<PalettePreset> = listOf(PaperAndGold, Palm, Clay, Night)

    val default: PalettePreset = PaperAndGold

    /** The palette a stored id names, or null when this build does not have it. */
    fun byId(id: String?): PalettePreset? = all.firstOrNull { it.id == id }
}

private val Color.argb: Int get() = toArgb()
