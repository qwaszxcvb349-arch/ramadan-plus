package com.ramadanplus.core.design

import kotlin.math.pow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The palette, checked two ways: that each value is the one the approved screens show, and that the
 * pairs of colours that sit on each other can actually be read.
 *
 * A colour drift is invisible in review and obvious on the phone, so the numbers are pinned here.
 */
class PaletteTest {

    @Test
    fun `the cream, gold and ink he approved are the ones the theme gets`() {
        assertEquals(0xFFF7F3EA.toInt(), RamadanPalette.CreamBackground)
        assertEquals(0xFFFFFFFF.toInt(), RamadanPalette.CreamSurface)
        assertEquals(0xFFE4DCCB.toInt(), RamadanPalette.CreamLine)
        assertEquals(0xFF16202E.toInt(), RamadanPalette.InkPrimary)
        assertEquals(0xFF4A5568.toInt(), RamadanPalette.InkSecondary)
        assertEquals(0xFFD9B979.toInt(), RamadanPalette.GoldSoft)
        assertEquals(0xFFF0D9A4.toInt(), RamadanPalette.GoldBright)
        assertEquals(0xFFA98A4B.toInt(), RamadanPalette.GoldDeep)
        assertEquals(0xFFC9A227.toInt(), RamadanPalette.GoldAccent)
    }

    @Test
    fun `the player bar is the charcoal, cream and gold it was on the device`() {
        assertEquals(0xFF4A4A4A.toInt(), RamadanPalette.PlayerBarSurface)
        assertEquals(0xFFFFF3D6.toInt(), RamadanPalette.PlayerBarIcon)
        assertEquals(0xFFC9A227.toInt(), RamadanPalette.PlayerBarGold)
        assertEquals(0xFF6E6E6E.toInt(), RamadanPalette.PlayerBarTrack)
        assertEquals(0xFF9E9E9E.toInt(), RamadanPalette.PlayerBarMuted)
        // The played part of the track and the ayah highlight share one gold, which is why moving
        // them here cannot split them apart.
        assertEquals(RamadanPalette.GoldAccent, RamadanPalette.PlayerBarGold)
    }

    @Test
    fun `the reading colours are the ones the Quran screens drew`() {
        assertEquals(0x33C9A227, RamadanPalette.AyahHighlight)
        assertEquals(0xFFFFE082.toInt(), RamadanPalette.WordHighlight)
        assertEquals(0xFF8A6D1F.toInt(), RamadanPalette.AyahNumberGold)
    }

    @Test
    fun `ink on cream clears the contrast a body text needs`() {
        assertTrue(
            "primary ink on cream should be well past 7:1",
            contrast(RamadanPalette.InkPrimary, RamadanPalette.CreamBackground) >= 7.0,
        )
        assertTrue(
            "secondary ink on cream should still clear 4.5:1",
            contrast(RamadanPalette.InkSecondary, RamadanPalette.CreamBackground) >= 4.5,
        )
    }

    @Test
    fun `cream icons on the charcoal bar are readable`() {
        assertTrue(contrast(RamadanPalette.PlayerBarIcon, RamadanPalette.PlayerBarSurface) >= 7.0)
        // Gold and the muted grey are for state and secondary text, so 3:1 is the bar they must clear.
        assertTrue(contrast(RamadanPalette.PlayerBarGold, RamadanPalette.PlayerBarSurface) >= 3.0)
        assertTrue(contrast(RamadanPalette.PlayerBarMuted, RamadanPalette.PlayerBarSurface) >= 3.0)
    }

    @Test
    fun `the ayah number gold stays readable on cream`() {
        assertTrue(contrast(RamadanPalette.AyahNumberGold, RamadanPalette.CreamBackground) >= 4.0)
    }

    /**
     * Recorded, not passed: this asserts where the decorative gold actually sits, so nobody reads a
     * green suite as "the gold is fine for text". GoldDeep stays as the gold of surfaces, chips and
     * highlights; it is no longer what text is drawn in - `GoldInk` is, and the test above holds it
     * to 4.5:1. The number here is kept so the two cannot be confused again.
     */
    @Test
    fun `gold on cream is recorded at its real contrast, below the body-text bar`() {
        val measured = contrast(RamadanPalette.GoldDeep, RamadanPalette.CreamBackground)
        assertEquals(2.95, measured, 0.05)
        assertTrue(measured < 4.5)
    }

    /**
     * The owner asked for the text gold to be darkened until body text passes 4.5:1 and the big
     * next-prayer name clears it comfortably. This is that value, measured on both papers the text
     * sits on: the cream background and the white cards.
     */
    @Test
    fun `the text gold clears the body-text bar on cream and on white`() {
        assertEquals(0xFF7D6638.toInt(), RamadanPalette.GoldInk)
        val onCream = contrast(RamadanPalette.GoldInk, RamadanPalette.CreamBackground)
        val onWhite = contrast(RamadanPalette.GoldInk, RamadanPalette.CreamSurface)
        assertTrue("text gold on cream reads at $onCream:1", onCream >= 4.5)
        assertTrue("text gold on a white card reads at $onWhite:1", onWhite >= 4.5)
        // Comfortably, not by a hair: the next-prayer name is large text and 3:1 would pass it, but
        // the same colour also carries body-size labels, so it is held to the stricter bar.
        assertTrue("text gold should sit above 4.75:1 on cream, it reads $onCream:1", onCream >= 4.75)
    }

    @Test
    fun `gold on the night background is readable`() {
        assertTrue(contrast(RamadanPalette.GoldSoft, RamadanPalette.NavyDeep) >= 4.5)
        assertTrue(contrast(RamadanPalette.GoldBright, RamadanPalette.NavyDeep) >= 4.5)
    }

    /** WCAG relative luminance of one colour channel, 0..1. */
    private fun channel(value: Int): Double {
        val c = value / 255.0
        return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }

    private fun luminance(argb: Int): Double =
        0.2126 * channel((argb shr 16) and 0xFF) +
            0.7152 * channel((argb shr 8) and 0xFF) +
            0.0722 * channel(argb and 0xFF)

    /** WCAG contrast ratio between two opaque colours, 1.0 .. 21.0. */
    private fun contrast(first: Int, second: Int): Double {
        val a = luminance(first)
        val b = luminance(second)
        return (maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05)
    }
}
