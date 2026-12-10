package com.ramadanplus.ui.deeds

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The day key is the hinge the whole loop turns on, so it is checked against dates worked out
 * outside the app (an independent date calculation), at the edges of the day, and across offsets.
 */
class DayKeyTest {

    @Test
    fun `known dates convert to the right day number and weekday`() {
        // 1970-01-01 is day 0 and was a Thursday.
        assertEquals("1970-01-01", DayKey(0).iso())
        assertEquals("الخميس", DayKey(0).weekdayAr())
        // A leap day.
        assertEquals("2024-02-29", DayKey(19782).iso())
        assertEquals("الخميس", DayKey(19782).weekdayAr())
        // The last day of 2025.
        assertEquals("2025-12-31", DayKey(20453).iso())
        assertEquals("الأربعاء", DayKey(20453).weekdayAr())
        // The day this was written.
        assertEquals("2026-12-11", DayKey(20798).iso())
        assertEquals("الجمعة", DayKey(20798).weekdayAr())
        // A Ramadan day.
        assertEquals("2026-03-01", DayKey(20513).iso())
        assertEquals("الأحد", DayKey(20513).weekdayAr())
    }

    @Test
    fun `every day of a year is a real consecutive date`() {
        var previousMonth = DayKey(20454).month()
        var previousDay = DayKey(20454).dayOfMonth()
        for (ordinal in 20455L..20818L) {
            val key = DayKey(ordinal)
            val month = key.month()
            val day = key.dayOfMonth()
            assertTrue("month out of range: $key", month in 1..12)
            assertTrue("day out of range: $key", day in 1..31)
            if (month == previousMonth) {
                assertEquals("day did not advance at $key", previousDay + 1, day)
            } else {
                assertEquals("month did not advance by one at $key", previousMonth + 1, month)
                assertEquals("a new month must start at day 1: $key", 1, day)
            }
            previousMonth = month
            previousDay = day
        }
    }

    @Test
    fun `the first instant of a day belongs to that day`() {
        val midnight = localMillis(DAY_2026_03_01, hour = 0, minute = 0, second = 0)
        assertEquals(DayKey(DAY_2026_03_01), DayKey.of(midnight, OFFSET_SUMMER))
    }

    @Test
    fun `the last millisecond of a day still belongs to that day`() {
        val lastMilli = localMillis(DAY_2026_03_01, hour = 23, minute = 59, second = 59) + 999L
        assertEquals(DayKey(DAY_2026_03_01), DayKey.of(lastMilli, OFFSET_SUMMER))
    }

    @Test
    fun `the next millisecond starts the next day`() {
        val firstOfNext = localMillis(DAY_2026_03_02, hour = 0, minute = 0, second = 0)
        assertEquals(DayKey(DAY_2026_03_02), DayKey.of(firstOfNext, OFFSET_SUMMER))
        assertEquals(DayKey(DAY_2026_03_02), DayKey.of(firstOfNext - 1L, OFFSET_SUMMER).next())
    }

    @Test
    fun `millis until the next day count down to the boundary`() {
        assertEquals(1L, DayKey.millisUntilNextDay(localMillis(DAY_2026_03_01, 23, 59, 59) + 999L, OFFSET_SUMMER))
        assertEquals(DayKey.MILLIS_PER_DAY, DayKey.millisUntilNextDay(localMillis(DAY_2026_03_01), OFFSET_SUMMER))
        assertEquals(12L * 3_600_000L, DayKey.millisUntilNextDay(localMillis(DAY_2026_03_01, 12), OFFSET_SUMMER))
    }

    @Test
    fun `the same instant is a different day in a different offset`() {
        // 01:00 in Cairo on 2026-03-01 is still 2026-02-28 in New York.
        val instant = localMillis(DAY_2026_03_01, hour = 1)
        assertEquals(DayKey(DAY_2026_03_01), DayKey.of(instant, OFFSET_SUMMER))
        assertEquals(DayKey(DAY_2026_03_01 - 1), DayKey.of(instant, -5 * 3_600_000))
    }

    @Test
    fun `a daylight saving change does not move the boundary`() {
        // Egypt runs +03:00 in October and +02:00 from the end of it. The offset passed with each
        // instant is the one in force then, so both sides of the change land on the right day.
        val lastSummerMinute = localMillis(20755L, hour = 23, minute = 30, zoneOffsetMillis = OFFSET_SUMMER)
        val firstWinterMinute = localMillis(20756L, hour = 0, minute = 30, zoneOffsetMillis = OFFSET_WINTER)
        assertEquals(DayKey(20755), DayKey.of(lastSummerMinute, OFFSET_SUMMER))
        assertEquals(DayKey(20756), DayKey.of(firstWinterMinute, OFFSET_WINTER))
        assertTrue(firstWinterMinute > lastSummerMinute)
    }

    @Test
    fun `a clock before 1970 still yields a day`() {
        assertEquals(DayKey(-1), DayKey.of(-1L, 0))
        assertEquals(DayKey(0), DayKey.of(0L, 0))
        assertEquals("1969-12-31", DayKey(-1).iso())
    }
}
