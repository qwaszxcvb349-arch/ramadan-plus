package com.ramadanplus.chat

import androidx.compose.ui.graphics.Color
import com.ramadanplus.ui.statuses.StatusBackgrounds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * §3.2's four status backgrounds, checked as the spec's own numbers.
 *
 * A status is white text on a dark ground, so the one failure that matters is a background that
 * cannot carry white ink. The other is a theme that quietly becomes another theme: four entries that
 * are all the same navy are four choices that are not choices.
 */
class StatusBackgroundsTest {

    private fun luminance(color: Color): Double {
        fun channel(v: Float): Double {
            val c = v.toDouble()
            return if (c <= 0.04045) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * channel(color.red) + 0.7152 * channel(color.green) + 0.0722 * channel(color.blue)
    }

    private fun contrast(a: Color, b: Color): Double {
        val la = luminance(a)
        val lb = luminance(b)
        return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
    }

    @Test
    fun thereAreFourAndEachIsNamed() {
        assertEquals(4, StatusBackgrounds.ALL.size)
        assertEquals(4, StatusBackgrounds.ALL.map { it.id }.toSet().size)
        assertEquals(
            listOf("هلال الفجر", "نور المصحف", "سماء رمضان", "محراب الأندلس"),
            StatusBackgrounds.ALL.map { it.name },
        )
    }

    @Test
    fun theEndpointsAreTheSpecsHexValues() {
        val byId = StatusBackgrounds.ALL.associateBy { it.id }
        assertEquals(Color(0xFF142E27), byId.getValue("fajr_crescent").start)
        assertEquals(Color(0xFF1F473C), byId.getValue("fajr_crescent").end)
        assertEquals(Color(0xFF241E16), byId.getValue("mushaf_light").start)
        assertEquals(Color(0xFF3A2F22), byId.getValue("mushaf_light").end)
        assertEquals(Color(0xFF0F192B), byId.getValue("ramadan_sky").start)
        assertEquals(Color(0xFF1B2D4A), byId.getValue("ramadan_sky").end)
        assertEquals(Color(0xFF26181E), byId.getValue("andalus_mihrab").start)
        assertEquals(Color(0xFF3D242E), byId.getValue("andalus_mihrab").end)
    }

    @Test
    fun whiteInkReadsOnBothEndsOfEveryBackground() {
        val failures = mutableListOf<String>()
        for (background in StatusBackgrounds.ALL) {
            listOf("start" to background.start, "end" to background.end).forEach { (end, colour) ->
                val ratio = contrast(Color.White, colour)
                if (ratio < 4.5) failures += "${background.id} $end is ${"%.2f".format(ratio)}:1"
            }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @Test
    fun noTwoBackgroundsShareTheirColours() {
        val starts = StatusBackgrounds.ALL.map { it.start }
        val ends = StatusBackgrounds.ALL.map { it.end }
        assertEquals(4, starts.toSet().size)
        assertEquals(4, ends.toSet().size)
        StatusBackgrounds.ALL.forEach { assertTrue("${it.id} has no gradient", it.start != it.end) }
    }

    @Test
    fun aStatusWithNoStoredChoiceAlwaysGetsTheSameBackgroundForTheSameId() {
        val first = StatusBackgrounds.forId("status-123")
        val again = StatusBackgrounds.forId("status-123")
        assertEquals(first.id, again.id)
        assertTrue(StatusBackgrounds.ALL.contains(first))
    }

    @Test
    fun theMotifIsDrawnAtSixPercentInkOverAFortyEightDpTile() {
        assertEquals(0.06f, StatusBackgrounds.MOTIF_ALPHA, 0.0001f)
        assertEquals(48f, StatusBackgrounds.MOTIF_TILE.value, 0.01f)
    }
}
