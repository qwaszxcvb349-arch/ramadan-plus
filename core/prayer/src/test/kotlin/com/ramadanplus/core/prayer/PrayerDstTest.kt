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
 * The wrapper registers a week of alarms ahead, so a transition can fall inside the window it has
 * already scheduled. Two things have to hold: the instant the calculator returns must not depend on
 * the phone's zone (the astronomy does not), and the clock that instant shows in Cairo must be the
 * published one, on both sides of the change.
 *
 * The published values below are from the Aladhan timings API for Cairo (30.0444, 31.2357), method 5
 * (Egyptian General Authority, 19.5/17.5) and school 0, fetched on 17 December 2026. January is
 * winter time (UTC+2), May and October are summer time (UTC+3); the October date is before the
 * change on the last Thursday of the month, which is the case a fixed-offset calculation gets wrong.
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

    private fun scheduleIn(zone: String, year: Int, month: Int, day: Int): PrayerSchedule {
        TimeZone.setDefault(TimeZone.getTimeZone(zone))
        return PrayerCalculator.forDate(CAIRO_LAT, CAIRO_LNG, year, month, day)
    }

    private fun clock(instant: Long): String {
        val calendar = Calendar.getInstance(TimeZone.getTimeZone("Africa/Cairo"))
        calendar.timeInMillis = instant
        return String.format("%02d:%02d", calendar.get(Calendar.HOUR_OF_DAY), calendar.get(Calendar.MINUTE))
    }

    private fun minutes(clock: String): Int {
        val parts = clock.split(":")
        return parts[0].toInt() * 60 + parts[1].toInt()
    }

    private fun assertPublished(date: String, year: Int, month: Int, day: Int, fajr: String, maghrib: String) {
        val schedule = scheduleIn("Africa/Cairo", year, month, day)
        for ((name, expected) in listOf("Fajr" to fajr, "Maghrib" to maghrib)) {
            val actual = clock(if (name == "Fajr") schedule.fajr else schedule.maghrib)
            val gap = Math.abs(minutes(actual) - minutes(expected))
            assertTrue(
                date + " " + name + " expected " + expected + " but was " + actual,
                gap <= 2,
            )
        }
    }

    @Test
    fun publishedCairoTimesMatchOnBothSidesOfTheClockChange() {
        assertPublished("2027-01-10 winter", 2027, 1, 10, fajr = "05:20", maghrib = "17:13")
        assertPublished("2027-05-10 summer", 2027, 5, 10, fajr = "04:28", maghrib = "19:38")
        assertPublished("2027-10-24 summer, days before the change", 2027, 10, 24, fajr = "05:36", maghrib = "18:15")
    }

    @Test
    fun theInstantDoesNotDependOnThePhonesZone() {
        // A phone that travels, or an emulator set to UTC, must compute the same instant: the sun
        // does not read the settings screen. Anything larger than rounding means a zone leaked in.
        val cairo = scheduleIn("Africa/Cairo", 2027, 10, 24).fajr
        val utc = scheduleIn("UTC", 2027, 10, 24).fajr
        assertTrue("cairo=" + cairo + " utc=" + utc, Math.abs(cairo - utc) <= 1_000)
    }

    @Test
    fun theWindowStraddlingTheChangeKeepsEveryDayOnThePublishedClock() {
        // Aladhan's own numbers: the clocks go back on the night of the 28th, so Fajr is 05:38 on
        // the 28th and 04:39 on the 29th. A calculation that carried one offset across the window
        // would be an hour out on one side of that line, which is the failure this catches.
        val published = mapOf(
            26 to "05:37",
            27 to "05:37",
            28 to "05:38",
            29 to "04:39",
            30 to "04:39",
            31 to "04:40",
        )
        for ((day, fajr) in published) {
            val actual = clock(scheduleIn("Africa/Cairo", 2027, 10, day).fajr)
            val gap = Math.abs(minutes(actual) - minutes(fajr))
            assertTrue("October " + day + " expected " + fajr + " but was " + actual, gap <= 2)
        }
    }

    private companion object {
        const val CAIRO_LAT = 30.0444
        const val CAIRO_LNG = 31.2357
    }
}
