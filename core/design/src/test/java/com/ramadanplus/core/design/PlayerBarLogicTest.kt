package com.ramadanplus.core.design

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The bar's arithmetic and its labels, with no Compose and no player involved.
 *
 * These are the rules the bar was approved with on the Quran screens; they moved here with it, so
 * the same numbers hold wherever the bar is used.
 */
class PlayerBarLogicTest {

    @Test
    fun `position is shown as minutes and seconds`() {
        assertEquals("0:00", formatPosition(0))
        assertEquals("0:07", formatPosition(7_400))
        assertEquals("1:05", formatPosition(65_000))
        assertEquals("12:34", formatPosition(754_000))
        assertEquals("negative positions read as the start", "0:00", formatPosition(-500))
    }

    @Test
    fun `each time is isolated so bidi cannot reorder its digits`() {
        assertEquals("\u20660:04\u2069", isolate(formatPosition(4_000)))
        assertEquals("\u20660:51\u2069", isolate(formatPosition(51_000)))
    }

    @Test
    fun `progress is a fraction between nothing and everything`() {
        assertEquals(0f, progressFraction(0, 0), 0f)
        assertEquals(0f, progressFraction(0, 1_000), 0f)
        assertEquals(0.5f, progressFraction(500, 1_000), 0f)
        assertEquals(1f, progressFraction(1_000, 1_000), 0f)
        assertEquals("past the end still reads as the end", 1f, progressFraction(4_000, 1_000), 0f)
        assertEquals("a negative position reads as the start", 0f, progressFraction(-20, 1_000), 0f)
    }

    @Test
    fun `a seek fraction turns back into the position it names`() {
        assertEquals(0, fractionToMillis(0f, 1_000))
        assertEquals(500, fractionToMillis(0.5f, 1_000))
        assertEquals(1_000, fractionToMillis(1f, 1_000))
        assertEquals("a fraction past the end stops at the end", 1_000, fractionToMillis(2f, 1_000))
        assertEquals(0, fractionToMillis(-1f, 1_000))
    }

    @Test
    fun `the speed control cycles through the four speeds and wraps`() {
        assertEquals(1f, nextSpeed(0.75f), 0.001f)
        assertEquals(1.25f, nextSpeed(1f), 0.001f)
        assertEquals(1.5f, nextSpeed(1.25f), 0.001f)
        assertEquals("after the fastest it starts again", 0.75f, nextSpeed(1.5f), 0.001f)
    }

    @Test
    fun `a speed the list does not hold still lands on the first one`() {
        assertEquals(0.75f, nextSpeed(3.7f), 0.001f)
    }

    @Test
    fun `the speed reads the way the bar shows it`() {
        assertEquals("0.75×", speedLabel(0.75f))
        assertEquals("1.0×", speedLabel(1f))
        assertEquals("1.25×", speedLabel(1.25f))
        assertEquals("1.5×", speedLabel(1.5f))
    }

    @Test
    fun `the offered speeds are the four he approved`() {
        assertEquals(listOf(0.75f, 1f, 1.25f, 1.5f), PLAYBACK_SPEEDS)
    }
}
