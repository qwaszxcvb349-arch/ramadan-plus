package com.ramadanplus.ui.worship

import com.ramadanplus.prayer.PrayerCities
import com.ramadanplus.prayer.PrayerDay
import java.time.LocalDate
import java.time.ZoneId
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The one rule about which clock the prayer times are printed on, held by tests that fail if it is
 * ever broken.
 *
 * The incident: a CI emulator runs on UTC, and the screen printed Cairo's Fajr as ٠٣:٠٨ instead of
 * ٠٥:٠٨. The instant was right; the clock it was printed on was not the clock beside it, and
 * nothing on the screen said so. These tests pin both halves of the answer.
 */
class PrayerClockTest {

    private val cairo = PrayerClock.cityZone
    private val utc: TimeZone = TimeZone.getTimeZone("UTC")

    /** Noon on 11 December 2026 in Cairo, so the day's schedule is the published one. */
    private val noonCairo = LocalDate.of(2026, 12, 11)
        .atTime(12, 0)
        .atZone(ZoneId.of("Africa/Cairo"))
        .toInstant()
        .toEpochMilli()

    @Test
    fun oneInstantOnTwoClocksDiffersByExactlyTheOffset() {
        val schedule = PrayerDay.scheduleFor(PrayerCities.byId("cairo"), noonCairo)

        assertEquals("٠٥:٠٨", clockTime(schedule.fajr, cairo))
        assertEquals("٠٣:٠٨", clockTime(schedule.fajr, utc))
        assertEquals("١٦:٥٦", clockTime(schedule.maghrib, cairo))
        assertEquals("١٤:٥٦", clockTime(schedule.maghrib, utc))
    }

    @Test
    fun aDeviceOnTheCitysClockGetsNoNotice() {
        assertNull(PrayerClock.zoneNotice(cairo, noonCairo))
    }

    @Test
    fun aDeviceInAnotherZoneIsToldWhichClockItIsReading() {
        val notice = PrayerClock.zoneNotice(utc, noonCairo)
        assertTrue("expected a notice on a UTC device, got none", notice != null)
        assertTrue("the notice must name the device's clock: $notice", notice!!.contains("UTC+٠"))
        assertTrue("the notice must name Cairo's clock: $notice", notice.contains("UTC+٢"))
    }

    @Test
    fun theOffsetTextKeepsHalfHourZonesReadable() {
        assertEquals("UTC+٢", PrayerClock.offsetText(120))
        assertEquals("UTC+٠", PrayerClock.offsetText(0))
        assertEquals("UTC-٥", PrayerClock.offsetText(-300))
        assertEquals("UTC+٥:٣٠", PrayerClock.offsetText(330))
    }
}
