package com.ramadanplus.ui.worship

import com.ramadanplus.prayer.PrayerCities
import com.ramadanplus.prayer.PrayerDay
import java.time.LocalDate
import java.time.ZoneId
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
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

    private val noonMillis = LocalDate.of(2026, 12, 11).atTime(12, 0)
        .atZone(ZoneId.of("Africa/Cairo")).toInstant().toEpochMilli()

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

    /**
     * The clock prints the nearest minute, not the minute it is in.
     *
     * The incident: Qena's Asr is 14:39:40, the formatter truncated it to ١٤:٣٩, and both AlAdhan
     * and the mosque's printed sheet say 14:40. A minute behind is the kind of difference a person
     * reads as "the app is wrong", so the display rounds and these two instants pin the boundary.
     */
    @Test
    fun theClockRoundsToTheNearestMinute() {
        val zone = TimeZone.getTimeZone("Africa/Cairo")
        fun at(hour: Int, minute: Int, second: Int): Long = LocalDate.of(2026, 12, 13)
            .atTime(hour, minute, second)
            .atZone(ZoneId.of("Africa/Cairo"))
            .toInstant()
            .toEpochMilli()

        assertEquals("١٤:٤٠", clockTime(at(14, 39, 40), zone))
        assertEquals("١٤:٣٩", clockTime(at(14, 39, 20), zone))
        assertEquals("١٥:٠٠", clockTime(at(14, 59, 31), zone))
        assertEquals("١٤:٥٩", clockTime(at(14, 59, 29), zone))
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

    /**
     * The warning that goes at the top of the timetable, and the limit of what it can honestly say.
     *
     * It compares the device's UTC offset with the city's, so it fires exactly when the phone's zone
     * is not Egypt's - which shifts every time on the screen by the difference. It cannot tell that a
     * clock inside the right zone is a few minutes wrong, and it does not pretend to: the message
     * says which two offsets disagree and what to set.
     */
    @Test
    fun theZoneWarningFiresOnlyWhenTheOffsetsReallyDiffer() {
        val cairo = TimeZone.getTimeZone("Africa/Cairo")
        assertNull("same zone must say nothing", PrayerClock.zoneWarning(cairo, noonMillis))
        val utc = TimeZone.getTimeZone("UTC")
        val warning = PrayerClock.zoneWarning(utc, noonMillis)
        assertNotNull("a device on UTC must be warned", warning)
        assertTrue("the warning names the device offset: $warning", warning!!.contains("UTC+٠"))
        assertTrue("the warning names Egypt's offset: $warning", warning.contains("UTC+٢"))
        assertTrue("the warning says what to do: $warning", warning.contains("اضبط"))
    }
}
