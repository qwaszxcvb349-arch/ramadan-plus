package com.ramadanplus.core.design

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlin.math.pow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The glass levels, held still.
 *
 * Two things go wrong with a frosted surface and neither of them shows up in a diff: the numbers
 * drift, so one screen's pane is a little more solid than the next, and the pane is drawn so pale
 * that the text on it stops being readable. The first is pinned value by value; the second is
 * measured, by compositing each level over the scheme it is drawn on and reading the text against
 * the result the way an eye would.
 */
class GlassSpecTest {

    @Test
    fun `the levels are the numbers in the reference`() {
        assertEquals(0.72f, GlassLevel.Row.alpha, 0.001f)
        assertEquals(0.10f, GlassLevel.Row.borderAlpha, 0.001f)
        assertEquals(0, GlassLevel.Row.blurDp)
        assertEquals(20, GlassLevel.Row.cornerDp)

        assertEquals(0.92f, GlassLevel.Hero.alpha, 0.001f)
        assertEquals(0.16f, GlassLevel.Hero.borderAlpha, 0.001f)
        assertEquals(0, GlassLevel.Hero.blurDp)
        assertEquals(28, GlassLevel.Hero.cornerDp)

        assertEquals(0.55f, GlassLevel.Chip.alpha, 0.001f)
        assertEquals(0.18f, GlassLevel.Chip.borderAlpha, 0.001f)
        assertEquals(16, GlassLevel.Chip.blurDp)

        assertEquals(0.70f, GlassLevel.Bar.alpha, 0.001f)
        assertEquals(0.14f, GlassLevel.Bar.borderAlpha, 0.001f)
        assertEquals(24, GlassLevel.Bar.blurDp)
        assertEquals(0.22f, GlassLevel.Bar.topHighlightAlpha, 0.001f)

        assertEquals(0.94f, GlassLevel.Sheet.alpha, 0.001f)
        assertEquals(0.12f, GlassLevel.Sheet.borderAlpha, 0.001f)
        assertEquals(32, GlassLevel.Sheet.blurDp)
    }

    /** Rows and the hero must never blur: a list of blurred rows shimmers while it scrolls. */
    @Test
    fun `only the bar, the sheet and a chip on a photograph carry a blur`() {
        val blurred = GlassLevel.entries.filter { it.blurDp > 0 }.toSet()
        assertEquals(setOf(GlassLevel.Chip, GlassLevel.Bar, GlassLevel.Sheet), blurred)
        assertEquals(0, Glass.backdropBlurDp(GlassLevel.Row, blurSupported = true))
        assertEquals(24, Glass.backdropBlurDp(GlassLevel.Bar, blurSupported = true))
        // An old phone draws the same pane, without the blur.
        assertEquals(0, Glass.backdropBlurDp(GlassLevel.Bar, blurSupported = false))
    }

    @Test
    fun `a pane without a backdrop blur gains opacity instead of disappearing`() {
        for (level in GlassLevel.entries) {
            val without = Glass.alpha(level, backdropBlur = false)
            val with = Glass.alpha(level, backdropBlur = true)
            assertEquals(level.alpha, with, 0.001f)
            // The correction never takes a pane past fully opaque, so the hero and the sheet gain
            // less than the full boost.
            val expected = minOf(1f, level.alpha + Glass.NO_BLUR_ALPHA_BOOST)
            assertEquals("$level without a blur", expected, without, 0.001f)
            assertTrue("$level must stay a pane, not a solid block", without <= 1f)
        }
        // The hero is already 0.92, so the correction cannot take it past fully opaque.
        assertEquals(1f, Glass.alpha(GlassLevel.Sheet, backdropBlur = false), 0.001f)
    }

    @Test
    fun `the chip is the only pill`() {
        assertEquals(listOf(GlassLevel.Chip), GlassLevel.entries.filter { it.isPill })
        assertTrue(GlassLevel.Chip.isPill)
        assertTrue(!GlassLevel.Row.isPill && !GlassLevel.Hero.isPill && !GlassLevel.Bar.isPill)
    }

    @Test
    fun `the pane is navy at night and cream by day`() {
        for (level in GlassLevel.entries) {
            assertNotEquals(
                "$level must not share one tint between the two schemes",
                Glass.tint(level, night = true),
                Glass.tint(level, night = false),
            )
        }
        assertEquals(0xFF0C1C31.toInt(), Glass.tint(GlassLevel.Row, night = true))
        assertEquals(0xFF0A1A30.toInt(), Glass.tint(GlassLevel.Hero, night = true))
        assertEquals(0xFF0B1A2E.toInt(), Glass.tint(GlassLevel.Bar, night = true))
        assertEquals(0xFFFFFFFF.toInt(), Glass.tint(GlassLevel.Row, night = false))
        // A row and a chip share one tint at two opacities, and so do the bar and the sheet.
        assertEquals(Glass.tint(GlassLevel.Row, night = true), Glass.tint(GlassLevel.Chip, night = true))
        assertEquals(Glass.tint(GlassLevel.Bar, night = true), Glass.tint(GlassLevel.Sheet, night = true))
    }

    @Test
    fun `the edge is white at night and ink by day, at the level's own opacity`() {
        assertEquals(Glass.withAlpha(0xFFFFFF, 0.10f), Glass.border(GlassLevel.Row, night = true))
        assertEquals(Glass.withAlpha(RamadanPalette.InkPrimary, 0.10f), Glass.border(GlassLevel.Row, night = false))
        for (level in GlassLevel.entries) {
            val alphaByte = (Glass.border(level, night = true) ushr 24) and 0xFF
            assertTrue("$level edge is drawn at $alphaByte/255", alphaByte in 1..80)
        }
    }

    /**
     * The measurement that matters: what a reader's text does on the glass.
     *
     * Each level is composited over the scheme background at the opacity it is actually drawn at,
     * with and without a backdrop blur, and both the primary and the secondary text are read
     * against the result. The bars are the ones a body text has to clear: 4.5:1.
     *
     * This is the flat ground the app has today. A pane over a photograph is a different measurement
     * and cannot be made from the palette, which is why the reference's own note about the photo
     * ground stands: no list row ever sits on a photograph.
     */
    @Test
    fun `text on every level is readable in both schemes`() {
        for (level in GlassLevel.entries) {
            for (blur in listOf(true, false)) {
                val nightGlass = compositeOver(Glass.tint(level, night = true), Glass.alpha(level, blur), NightScheme)
                val dayGlass = compositeOver(Glass.tint(level, night = false), Glass.alpha(level, blur), CreamScheme)
                val nightPrimary = contrast(NightScheme.onSurface, nightGlass)
                val nightSecondary = contrast(NightScheme.onSurfaceVariant, nightGlass)
                val dayPrimary = contrast(CreamScheme.onSurface, dayGlass)
                val daySecondary = contrast(CreamScheme.onSurfaceVariant, dayGlass)
                assertTrue("$level night primary reads $nightPrimary:1", nightPrimary >= 7.0)
                assertTrue("$level night secondary reads $nightSecondary:1", nightSecondary >= 4.5)
                assertTrue("$level day primary reads $dayPrimary:1", dayPrimary >= 7.0)
                assertTrue("$level day secondary reads $daySecondary:1", daySecondary >= 4.5)
            }
        }
    }

    /** [tint] at [alpha] over the scheme's own background, as an opaque colour. */
    private fun compositeOver(tint: Int, alpha: Float, scheme: ColorScheme): Color {
        val background = scheme.background.toArgb()
        val red = blend((tint shr 16) and 0xFF, (background shr 16) and 0xFF, alpha)
        val green = blend((tint shr 8) and 0xFF, (background shr 8) and 0xFF, alpha)
        val blue = blend(tint and 0xFF, background and 0xFF, alpha)
        return Color(red, green, blue)
    }

    private fun blend(over: Int, under: Int, alpha: Float): Int =
        (alpha * over + (1f - alpha) * under).toInt().coerceIn(0, 255)

    /** WCAG relative luminance of one colour channel, 0..1. */
    private fun channel(value: Int): Double {
        val c = value / 255.0
        return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }

    private fun luminance(color: Color): Double {
        val argb = color.toArgb()
        return 0.2126 * channel((argb shr 16) and 0xFF) +
            0.7152 * channel((argb shr 8) and 0xFF) +
            0.0722 * channel(argb and 0xFF)
    }

    private fun contrast(first: Color, second: Color): Double {
        val a = luminance(first)
        val b = luminance(second)
        return (maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05)
    }
}
