package com.ramadanplus.ui.extras.surprise

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Calendar
import java.util.TimeZone

/**
 * مفاجأة اليوم, checked against the mushaf the app actually ships.
 *
 * The file this test reads is `core/quran/src/main/assets/quran/quran_uthmani.txt` - the same
 * Tanzil text the reader draws - so a reference that does not exist there fails here instead of
 * showing a person a card with no verse on it. No verse text is copied into the app or into this
 * test: the card asks the mushaf for the words, and this test proves the reference resolves.
 */
class DailySurpriseTest {

    private val cairo: TimeZone = TimeZone.getTimeZone("Africa/Cairo")

    private val mushaf: Map<String, String> by lazy {
        val candidates = listOf(
            File("../core/quran/src/main/assets/quran/quran_uthmani.txt"),
            File("core/quran/src/main/assets/quran/quran_uthmani.txt"),
            File("app/../core/quran/src/main/assets/quran/quran_uthmani.txt"),
        )
        val file = candidates.firstOrNull { it.exists() }
            ?: error("could not find the Tanzil text; tried ${candidates.map { it.absolutePath }}")
        val map = mutableMapOf<String, String>()
        file.readLines(Charsets.UTF_8).forEach { line ->
            if (line.isBlank() || line.startsWith("#")) return@forEach
            val parts = line.split('|', limit = 3)
            if (parts.size != 3) return@forEach
            val surah = parts[0].toIntOrNull() ?: return@forEach
            val ayah = parts[1].toIntOrNull() ?: return@forEach
            map["$surah:$ayah"] = parts[2]
        }
        map
    }

    private fun millis(year: Int, month: Int, day: Int, hour: Int = 9): Long =
        Calendar.getInstance(cairo).apply {
            clear()
            set(year, month - 1, day, hour, 0, 0)
        }.timeInMillis

    @Test
    fun `the mushaf this test reads is the whole text`() {
        // A guard on the fixture itself: 6236 ayahs is the Tanzil count, so a truncated read is
        // caught before any assertion below is trusted.
        assertEquals(6236, mushaf.size)
    }

    @Test
    fun `every reference the surprise can draw exists in the shipped text`() {
        DailySurprise.references.forEach { reference ->
            val text = mushaf[reference.key]
            assertTrue(
                "${reference.key} is not in the Tanzil text the app ships",
                text != null && text.isNotBlank(),
            )
        }
    }

    @Test
    fun `no reference is listed twice`() {
        val keys = DailySurprise.references.map { it.key }
        assertEquals("a duplicate would make one day's card repeat another's", keys.size, keys.toSet().size)
        assertTrue("the list must be long enough to feel like a month of surprises", keys.size >= 28)
    }

    @Test
    fun `the same day draws the same ayah whatever the hour`() {
        val morning = DailySurprise.forDay(millis(2026, 3, 5, hour = 6), cairo)
        val night = DailySurprise.forDay(millis(2026, 3, 5, hour = 23), cairo)
        assertEquals("a recomposition must not reroll the card", morning, night)
        assertEquals(
            "a clock change inside the day must not reroll it either",
            morning,
            DailySurprise.forDay(millis(2026, 3, 5, hour = 12), cairo),
        )
    }

    @Test
    fun `consecutive days draw different ayahs`() {
        var previous = DailySurprise.forDay(millis(2026, 3, 1), cairo)
        for (day in 2..30) {
            val current = DailySurprise.forDay(millis(2026, 3, day), cairo)
            assertNotEquals("day $day repeated the previous day's ayah", previous, current)
            previous = current
        }
    }

    @Test
    fun `every reference in the list is reachable within one cycle`() {
        val drawn = (0 until DailySurprise.references.size).map { offset ->
            DailySurprise.forDay(millis(2026, 3, 1) + offset * 86_400_000L, cairo)
        }
        assertEquals(
            "each day of a full cycle must open a different reference",
            DailySurprise.references.size,
            drawn.toSet().size,
        )
    }

    @Test
    fun `a clock set before 1970 still lands inside the list`() {
        val old = DailySurprise.forDay(millis(1960, 1, 1), cairo)
        assertTrue("a negative day index must still resolve", DailySurprise.references.contains(old))
    }

    @Test
    fun `the card is unopened once a day and opened for the rest of it`() {
        val today = DailySurprise.dayKey(millis(2026, 3, 5), cairo)
        assertFalse(DailySurprise.isOpenedToday(null, today))
        assertFalse(DailySurprise.isOpenedToday("2026-03-04", today))
        assertTrue(DailySurprise.isOpenedToday(today, today))
    }

    @Test
    fun `the run of opened days counts back from today`() {
        val days = setOf("2026-03-03", "2026-03-04", "2026-03-05")
        assertEquals(3, DailySurprise.openedStreak(days, "2026-03-05"))
        assertEquals(0, DailySurprise.openedStreak(days, "2026-03-06"))
        assertEquals(1, DailySurprise.openedStreak(setOf("2026-03-01", "2026-03-05"), "2026-03-05"))
    }

    @Test
    fun `the opened days survive a round trip`() {
        val days = setOf("2026-03-05", "2026-03-01")
        assertEquals(setOf("2026-03-01", "2026-03-05"), DailySurprise.decodeOpenedDays(DailySurprise.encodeOpenedDays(days)))
        assertEquals("2026-03-01,2026-03-05", DailySurprise.encodeOpenedDays(days))
        assertTrue(DailySurprise.decodeOpenedDays(null).isEmpty())
        assertTrue(DailySurprise.decodeOpenedDays("junk,2026-03-01").contains("2026-03-01"))
    }

    @Test
    fun `the day key is the local calendar day`() {
        assertEquals("2026-03-05", DailySurprise.dayKey(millis(2026, 3, 5), cairo))
        assertEquals("2026-03-05", DailySurprise.dayKey(millis(2026, 3, 5, hour = 23), cairo))
    }
}
