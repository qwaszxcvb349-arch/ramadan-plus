package com.ramadanplus.core.prayer

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

/**
 * Egypt changes its clocks, and an adhan that moves by an hour is a missed prayer.
 *
 * The wrapper computes a week of prayer times ahead and registers an alarm for each one, so a
 * transition inside that window is the case that matters: the instants for the days after it have to
 * carry the new offset, not the offset the phone happened to be on when it computed.
 *
 * The check is deliberately about the offset and not about the astronomy: for the same city and the
 * same date, the instant computed while the phone's zone is Cairo has to sit exactly one offset
 * (two hours in winter, three in summer) away from the same calculation done in UTC, and the wall
 * clock in Cairo has to come out the same either way. A calculation that ignored the transition
 * would fail both.
 */
class PrayerDstTest {

    private lateinit var original: TimeZone

    @Before
    fun remember() {
        original = TimeZone.getDefault()
    }

    @After
    fun restore() {
        TimeZone.setDefault(original)
    }

    private fun fajrIn(zone: String, year: Int, month: Int, day: Int): Long {
        TimeZone.setDefault(TimeZone.getTimeZone(zone))
        return PrayerCalculator.forDate(CAIRO_LAT, CAIRO_LNG, year, month, day).fajr
    }

    private fun wallClock(instant: Long, zone: String): String {
        val calendar = Calendar.getInstance(TimeZone.getTimeZone(zone))
        calendar.timeInMillis = instant
        return String.format(
            "%02d:%02d",
            calendar.get(Calendar.HOUR_OF_DAY),
            calendar.get(Calendar.MINUTE),
        )
    }

    @Test
    fun summerTimeInCairoIsOneHourFurtherFromUtcThanWinter() {
        val winter = fajrIn("Africa/Cairo", 2027, 1, 10)
        val winterUtc = fajrIn("UTC", 2027, 1, 10)
        val summer = fajrIn("Africa/Cairo", 2027, 5, 10)
        val summerUtc = fajrIn("UTC", 2027, 5, 10)

        // Winter in Egypt is UTC+2 and summer is UTC+3, so the Cairo-computed instant sits two
        // hours before the UTC-computed one in January and three in May.
        assertEquals(2 * HOUR, winterUtc - winter)
        assertEquals(3 * HOUR, summerUtc - summer)

        // Same city, same date: the wall clock is the same whether the phone is set to Cairo or to
        // UTC. The instant is what moves, and it moves by the offset of that day.
        assertEquals(wallClock(winter, "Africa/Cairo"), wallClock(winterUtc, "UTC"))
        assertEquals(wallClock(summer, "Africa/Cairo"), wallClock(summerUtc, "UTC"))
    }

    @Test
    fun aWeekAroundTheOctoberTransitionKeepsTheRightWallClock() {
        // Egypt goes back to winter time in the last week of October. Every day of a seven-day
        // window that straddles it has to keep its published wall clock.
        for (day in 24..31) {
            val inCairo = fajrIn("Africa/Cairo", 2027, 10, day)
            val inUtc = fajrIn("UTC", 2027, 10, day)
            assertEquals(
                "October " + day,
                wallClock(inCairo, "Africa/Cairo"),
                wallClock(inUtc, "UTC"),
            )
            val gap = inUtc - inCairo
            assertTrue("October " + day + " offset " + gap, gap == 2 * HOUR || gap == 3 * HOUR)
        }
    }

    private companion object {
        const val HOUR = 3_600_000L
        const val CAIRO_LAT = 30.0444
        const val CAIRO_LNG = 31.2357
    }
}
