package com.ramadanplus.core.design.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The stored look: what a choice means, and what a broken or outdated one falls back to.
 *
 * A stored value outlives the build that wrote it, so the cases that matter are the ugly ones - an id
 * this build no longer has, a half-written string, a hue outside the circle - and the guarantee that
 * none of them can leave the app without a scheme to draw.
 */
class ThemeChoiceTest {

    @Test
    fun theDefaultIsThePaletteTheAppShippedWith() {
        assertEquals("paper_gold", ThemeChoice.Default.paletteId)
        assertNull(ThemeChoice.Default.accentHue)
        assertNotNull(ThemeChoice.Default.resolve(dark = false))
        assertNotNull(ThemeChoice.Default.resolve(dark = true))
    }

    @Test
    fun everyPaletteResolvesByDayAndByNight() {
        Palettes.all.forEach { preset ->
            val choice = ThemeChoice(preset.id)
            assertNotNull("${preset.id} has no day scheme", choice.resolve(dark = false))
            assertNotNull("${preset.id} has no night scheme", choice.resolve(dark = true))
        }
    }

    @Test
    fun aChoiceSurvivesTheRoundTripThroughItsStoredForm() {
        val withHue = ThemeChoice("palm", 212.4)
        assertEquals(withHue, ThemeChoice.decode(withHue.encode()))
        val withoutHue = ThemeChoice("clay")
        assertEquals(withoutHue, ThemeChoice.decode(withoutHue.encode()))
    }

    @Test
    fun anUnknownPaletteFallsBackInsteadOfFailing() {
        assertEquals(ThemeChoice.Default, ThemeChoice.decode("no_such_palette"))
        assertEquals(ThemeChoice.Default, ThemeChoice.decode("no_such_palette#120"))
        assertEquals(ThemeChoice.Default, ThemeChoice.decode(""))
        assertEquals(ThemeChoice.Default, ThemeChoice.decode(null))
    }

    @Test
    fun aHalfWrittenHueKeepsThePaletteAndDropsTheNumber() {
        assertEquals(ThemeChoice("palm", null), ThemeChoice.decode("palm#"))
        assertEquals(ThemeChoice("palm", null), ThemeChoice.decode("palm#abc"))
    }

    @Test
    fun aHueOutsideTheCircleIsWrappedRatherThanRefused() {
        assertEquals(10.0, ThemeChoice.decode("palm#370").accentHue!!, 0.001)
        assertEquals(350.0, ThemeChoice.decode("palm#-10").accentHue!!, 0.001)
    }
}
