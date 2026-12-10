package com.ramadanplus.core.quran

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MushafPagesTest {

    // Unit tests run with the module directory as the working directory, so the bundled division
    // can be read straight from the source tree - the same file that ships in the APK.
    private val bundled: MushafPages by lazy {
        val file = File("src/main/assets/quran/pages.txt")
        assertTrue("the bundled page division is missing at ${file.absolutePath}", file.exists())
        MushafPages.parse(file.readLines())
    }

    @Test
    fun `the division has 604 pages and starts where the Madani mushaf does`() {
        assertEquals(604, bundled.pageCount)
        assertEquals(1 to 1, bundled.rangeOf(1).first)
        assertEquals("page 2 starts Al-Baqara", 2 to 1, bundled.rangeOf(2).first)
        assertEquals("page 3 starts at 2:6", 2 to 6, bundled.rangeOf(3).first)
        assertEquals("page 2 ends at 2:5", 2 to 5, bundled.rangeOf(2).second)
        assertEquals("the last page starts Al-Ikhlas", 112 to 1, bundled.rangeOf(604).first)
        assertEquals("and ends the mushaf", 114 to 6, bundled.rangeOf(604).second)
    }

    @Test
    fun `every ayah of the Quran appears on exactly one page`() {
        val seen = mutableSetOf<Int>()
        var previous = 0
        for (page in 1..bundled.pageCount) {
            val (first, last) = bundled.rangeOf(page)
            val from = SurahStarts.global(first.first, first.second)
            val to = SurahStarts.global(last.first, last.second)
            assertTrue("page $page starts before the previous page ended", from > previous)
            previous = to
            for (global in from..to) {
                assertTrue("ayah $global appears on two pages", seen.add(global))
            }
        }
        assertEquals("the whole Quran is covered", 6236, seen.size)
        assertEquals(6236, previous)
    }

    @Test
    fun `an ayah maps to its page`() {
        assertEquals(1, bundled.pageOf(1, 1))
        assertEquals(1, bundled.pageOf(1, 7))
        assertEquals(2, bundled.pageOf(2, 1))
        assertEquals(2, bundled.pageOf(2, 5))
        assertEquals(3, bundled.pageOf(2, 6))
        assertEquals(604, bundled.pageOf(114, 6))
        assertEquals("2:255 is the Ayat al-Kursi page", 42, bundled.pageOf(2, 255))
    }

    @Test
    fun `the parser rejects a division that is not 604 pages`() {
        val broken = (1..603).map { "1 1" }
        val failure = runCatching { MushafPages.parse(broken) }.exceptionOrNull()
        assertTrue("expected a clear failure, got $failure", failure is IllegalArgumentException)
    }

    @Test
    fun `global ayah numbers convert back to surah and ayah`() {
        assertEquals(1 to 1, globalToSurahAyah(1))
        assertEquals(1 to 7, globalToSurahAyah(7))
        assertEquals(2 to 1, globalToSurahAyah(8))
        assertEquals(114 to 6, globalToSurahAyah(6236))
        assertEquals("out of range clamps rather than crashing", 114 to 6, globalToSurahAyah(9999))
    }
}
