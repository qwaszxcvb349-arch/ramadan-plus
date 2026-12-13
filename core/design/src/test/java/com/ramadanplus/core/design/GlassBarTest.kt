package com.ramadanplus.core.design

import kotlin.math.pow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The glass pass over the bottom bar, checked without a device.
 *
 * What can go wrong with a surface treatment is that it quietly costs the text its contrast, and
 * that is measurable: the bar's labels are drawn in the theme's `primary` (the text gold,
 * [RamadanPalette.GoldInk]) and its `onSurfaceVariant` ([RamadanPalette.InkSecondary]), and the
 * glass moves between two papers. Both colours have to clear 4.5:1 against both ends of the
 * gradient, not only against the middle of it.
 *
 * The contrast arithmetic is repeated from `PaletteTest` on purpose: two test files that share a
 * helper can drift into agreeing with each other, and the number that matters here is the one this
 * file measures.
 */
class GlassBarTest {

    @Test
    fun `the glass moves between the app's own two papers`() {
        assertEquals(RamadanPalette.CreamSurface, GlassBarStops.lightTop)
        assertEquals(RamadanPalette.CreamBackground, GlassBarStops.lightBottom)
        assertEquals(RamadanPalette.GoldSoft, GlassBarStops.rim)
    }

    @Test
    fun `the bar's labels clear the body-text bar at both ends of the gradient`() {
        val papers = listOf(GlassBarStops.lightTop, GlassBarStops.lightBottom)
        for (paper in papers) {
            val ink = contrast(RamadanPalette.InkSecondary, paper)
            val gold = contrast(RamadanPalette.GoldInk, paper)
            assertTrue("secondary ink on ${hex(paper)} reads at $ink:1", ink >= 4.5)
            assertTrue("text gold on ${hex(paper)} reads at $gold:1", gold >= 4.5)
        }
    }

    @Test
    fun `the rim is visible against the top of the gradient and quiet enough to stay an edge`() {
        val measured = contrast(RamadanPalette.GoldSoft, GlassBarStops.lightTop)
        assertTrue("the rim on white reads at $measured:1", measured >= 1.4)
        assertTrue("the rim is not a divider: it reads at $measured:1", measured < 2.5)
    }

    private fun hex(argb: Int) = "0x%08X".format(argb)

    private fun channel(value: Int): Double {
        val c = value / 255.0
        return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }

    private fun luminance(argb: Int): Double =
        0.2126 * channel((argb shr 16) and 0xFF) +
            0.7152 * channel((argb shr 8) and 0xFF) +
            0.0722 * channel(argb and 0xFF)

    private fun contrast(a: Int, b: Int): Double {
        val la = luminance(a)
        val lb = luminance(b)
        val lighter = maxOf(la, lb)
        val darker = minOf(la, lb)
        return (lighter + 0.05) / (darker + 0.05)
    }
}
