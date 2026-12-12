package com.ramadanplus

import com.ramadanplus.core.quran.Ayah
import com.ramadanplus.ui.quran.arabicIndic
import com.ramadanplus.ui.quran.buildAyahFlow
import com.ramadanplus.ui.quran.formatPosition
import com.ramadanplus.ui.quran.formatTimesAr
import com.ramadanplus.ui.quran.isolate
import com.ramadanplus.ui.quran.nextSpeed
import com.ramadanplus.ui.quran.speedLabel
import com.ramadanplus.ui.quran.fractionToMillis
import com.ramadanplus.ui.quran.progressFraction
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
    fun `the position and the total read as one Arabic sentence`() {
        // The bar used to put the two numbers at opposite ends of a row, and the design review read
        // the total as the position. One sentence cannot be read backwards.
        assertEquals("٠:٠٦ من ٠:٠٨", formatTimesAr(6_000, 8_000))
        assertEquals("١٢:٣٤ من ١٢:٣٤", formatTimesAr(754_000, 754_000))
        assertEquals("negative positions read as the start", "٠:٠٠ من ٠:٠٧", formatTimesAr(-500, 7_400))
    }

    @Test
    fun `each time is isolated so bidi cannot reorder its digits`() {
        // LRI ... PDI around each number. The row places position and total itself, so the
        // paragraph direction cannot swap them either.
        assertEquals("\u20660:04\u2069", isolate(formatPosition(4_000)))
        assertEquals("\u20660:51\u2069", isolate(formatPosition(51_000)))
    }

    @Test
    fun `the speed control cycles through the four speeds and wraps`() {
        assertEquals(1f, nextSpeed(0.75f), 0.001f)
        assertEquals(1.25f, nextSpeed(1f), 0.001f)
        assertEquals(1.5f, nextSpeed(1.25f), 0.001f)
        assertEquals("after the fastest it starts again", 0.75f, nextSpeed(1.5f), 0.001f)
    }

    @Test
    fun `the speed reads the way the bar shows it`() {
        assertEquals("0.75×", speedLabel(0.75f))
        assertEquals("1.0×", speedLabel(1f))
        assertEquals("1.25×", speedLabel(1.25f))
        assertEquals("1.5×", speedLabel(1.5f))
    }

    @Test
    fun `the highlight covers exactly the ayah the bar names, and its number cannot wrap away`() {
        val ayahs = listOf(
            Ayah(surah = 2, number = 1, text = "الم"),
            Ayah(surah = 2, number = 2, text = "ذلك الكتاب لا ريب فيه"),
            Ayah(surah = 2, number = 3, text = "الذين يؤمنون بالغيب"),
        )
        val flow = buildAyahFlow(ayahs, playingAyah = 3, currentWord = null)
        // The bar shows the number of the playing ayah, and the highlight must be that same ayah,
        // not the one before it: a learner who pauses reads the label and the colour as one fact.
        val highlighted = flow.text.spanStyles.filter { it.item.background == Color(0x33C9A227) }
        assertEquals("exactly one ayah is highlighted", 1, highlighted.size)
        val (start, end, ayah) = flow.ranges[2]
        assertEquals(3, ayah.number)
        assertEquals(start, highlighted[0].start)
        assertEquals(end, highlighted[0].end)

        // Every marker is glued to the ayah it closes, so a wrapped marker cannot appear at the
        // start of the next ayah's line looking like that ayah's number.
        ayahs.forEach { each ->
            val marker = "\u06DD" + arabicIndic(each.number)
            assertTrue("marker for ${each.number} is not glued", flow.text.text.contains("\u00A0" + marker))
        }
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
