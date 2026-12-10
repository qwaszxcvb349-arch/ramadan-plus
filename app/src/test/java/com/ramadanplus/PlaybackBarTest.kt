package com.ramadanplus

import com.ramadanplus.core.quran.Ayah
import com.ramadanplus.ui.quran.buildAyahFlow
import com.ramadanplus.ui.quran.formatPosition
import com.ramadanplus.ui.quran.formatTimes
import com.ramadanplus.ui.quran.fractionToMillis
import com.ramadanplus.ui.quran.progressFraction
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackBarTest {

    @Test
    fun `position is shown as minutes and seconds`() {
        assertEquals("0:00", formatPosition(0))
        assertEquals("0:07", formatPosition(7_400))
        assertEquals("1:05", formatPosition(65_000))
        assertEquals("12:34", formatPosition(754_000))
        assertEquals("negative positions read as the start", "0:00", formatPosition(-500))
    }

    @Test
    fun `the times are isolated so bidi cannot swap position and total`() {
        // Each number is wrapped in LRI ... PDI, so an RTL paragraph cannot reorder them.
        assertEquals("\u2066\u20660:04\u2069 / \u20660:05\u2069\u2069", formatTimes(4_000, 5_590))
        assertEquals("\u2066\u20660:00\u2069 / \u20660:51\u2069\u2069", formatTimes(0, 51_000))
    }

    @Test
    fun `the slider fraction matches the position`() {
        assertEquals(0.5f, progressFraction(5_000, 10_000), 0.001f)
        assertEquals("no duration yet means no progress", 0f, progressFraction(5_000, 0), 0.001f)
        assertEquals("never past the end", 1f, progressFraction(20_000, 10_000), 0.001f)
    }

    @Test
    fun `a tap resolves to the ayah it landed in`() {
        val ayahs = listOf(
            Ayah(surah = 1, number = 2, text = "الحمد لله رب العالمين"),
            Ayah(surah = 1, number = 3, text = "الرحمن الرحيم"),
        )
        val flow = buildAyahFlow(ayahs, playingAyah = null, currentWord = null)
        assertEquals(2, flow.ayahAt(0)?.number)
        assertEquals("inside the first ayah", 2, flow.ayahAt(5)?.number)
        assertEquals("on the boundary after it", 3, flow.ayahAt(flow.ranges[1].first)?.number)
        assertEquals(
            "a tap under the last line still belongs to the last ayah",
            3,
            flow.ayahAt(flow.text.length + 500)?.number,
        )
        assertEquals("the very end of the text", 3, flow.ayahAt(flow.text.length)?.number)
    }

    @Test
    fun `dragging the slider converts back to a position`() {
        assertEquals(5_000, fractionToMillis(0.5f, 10_000))
        assertEquals(0, fractionToMillis(0f, 10_000))
        assertEquals(10_000, fractionToMillis(1f, 10_000))
        assertEquals("a drag past the end is clamped", 10_000, fractionToMillis(1.4f, 10_000))
    }
}
