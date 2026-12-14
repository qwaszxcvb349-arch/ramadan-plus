package com.ramadanplus.core.design.theme

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Every shipped palette, every pair a person actually reads, at the floor the design names.
 *
 * The spec that supplied the values claims the ratios were computed; this is the check that they are
 * still true once the values are mapped onto this app's roles, which is where a table turns into a
 * screen. A palette that fails is a build failure naming the palette and the pair, not a note.
 */
class PaletteContrastTest {

    private data class Pair(val name: String, val fg: Int, val bg: Int, val floor: Double)

    private fun pairs(t: PaletteTokens): List<Pair> = listOf(
        Pair("ink on paper", t.onBackground, t.background, 4.5),
        Pair("ink on surface", t.onSurface, t.surface, 4.5),
        Pair("soft ink on sunk", t.onSurfaceVariant, t.surfaceVariant, 4.5),
        Pair("accent on paper", t.primary, t.background, 4.5),
        Pair("onAccent on accent", t.onPrimary, t.primary, 4.5),
        Pair("onAccentCont on accentCont", t.onPrimaryContainer, t.primaryContainer, 4.5),
        Pair("error on paper", t.error, t.background, 3.0),
        Pair("onError on error", t.onError, t.error, 4.5),
        Pair("onErrorContainer on errorContainer", t.onErrorContainer, t.errorContainer, 4.5),
        Pair("onHero on hero", t.inverseOnSurface, t.inverseSurface, 7.0),
        Pair("hairline on paper", t.outline, t.background, 1.2),
    )

    @Test
    fun everyPaletteClearsItsFloorsInBothHalves() {
        for (palette in Palettes.all) {
            for (dark in listOf(false, true)) {
                val tokens = palette.tokens(dark)
                for (pair in pairs(tokens)) {
                    val ratio = AccentMath.contrast(pair.fg, pair.bg)
                    assertTrue(
                        "${palette.id} ${if (dark) "night" else "day"}: ${pair.name} is " +
                            "${"%.2f".format(ratio)}:1, floor ${pair.floor}",
                        ratio >= pair.floor,
                    )
                }
            }
        }
    }

    @Test
    fun theDefaultAccentOfEachPaletteIsItsOwnAndNotACopyOfTheGold() {
        // A copy-paste that left one preset with another's accent would pass every contrast check
        // and give the person two palettes that look the same.
        val accents = Palettes.all.map { it.day.primary }
        assertTrue("two palettes share an accent", accents.toSet().size == accents.size)
    }
}
