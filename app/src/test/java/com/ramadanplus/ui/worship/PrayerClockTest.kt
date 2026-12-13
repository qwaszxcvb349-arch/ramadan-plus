package com.ramadanplus.ui.worship

import com.ramadanplus.prayer.PrayerCities
import com.ramadanplus.prayer.PrayerDay
import java.time.LocalDate
import java.time.ZoneId
import java.util.Calendar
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

    /**
     * A printed prayer time is never before the prayer begins.
     *
     * Rounding up is the only direction that cannot hurt someone: the printed minute is the minute
     * they can start in, and the error is at most 59 seconds in the safe direction. Sunrise is not a
     * prayer and keeps the ordinary reading, which is why it is checked separately below.
     */
    @Test
    fun aPrintedPrayerTimeIsNeverBeforeItsInstant() {
        val zone = TimeZone.getTimeZone("Africa/Cairo")
        val schedule = PrayerDay.scheduleFor(PrayerCities.byId("qena"), noonCairo)
        listOf(
            "الفجر" to schedule.fajr,
            "الظهر" to schedule.dhuhr,
            "العصر" to schedule.asr,
            "المغرب" to schedule.maghrib,
            "العشاء" to schedule.isha,
        ).forEach { (name, at) ->
            val printed = prayerClockTime(at, zone)
            val printedMillis = printedAt(printed, at, zone)
            assertTrue("$name prints $printed, which is before its instant $at", printedMillis >= at)
            assertTrue(
                "$name prints $printed, which is ${printedMillis - at} ms after $at - more than a minute",
                printedMillis - at < 60_000L,
            )
        }
    }

    /** Sunrise is not a prayer: it keeps the nearest minute and may print slightly before itself. */
    @Test
    fun sunriseKeepsTheOrdinaryReading() {
        val zone = TimeZone.getTimeZone("Africa/Cairo")
        val schedule = PrayerDay.scheduleFor(PrayerCities.byId("qena"), noonCairo)
        val printed = printedAt(clockTime(schedule.sunrise, zone), schedule.sunrise, zone)
        val gap = printed - schedule.sunrise
        assertTrue("sunrise prints ${clockTime(schedule.sunrise, zone)}, $gap ms from the instant", gap in -30_000L..30_000L)
    }

    @Test
    fun thePrintedPrayerTimeRoundsUpToTheNextMinute() {
        val zone = TimeZone.getTimeZone("Africa/Cairo")
        fun at(hour: Int, minute: Int, second: Int): Long = LocalDate.of(2026, 12, 13)
            .atTime(hour, minute, second)
            .atZone(ZoneId.of("Africa/Cairo"))
            .toInstant()
            .toEpochMilli()

        // Qena's Asr on this date is 14:39:24 - the case that started this: it prints ١٤:٤٠, and the
        // prayer has not begun a second before that.
        assertEquals("١٤:٤٠", prayerClockTime(at(14, 39, 24), zone))
        assertEquals("١٤:٣٩", prayerClockTime(at(14, 39, 0), zone))
        assertEquals("١٥:٠٠", prayerClockTime(at(14, 59, 59), zone))
        assertEquals("١١:٤٤", prayerClockTime(at(11, 43, 5), zone))
    }

    /**
     * The countdown and the printed time stand for the same instant.
     *
     * The defect this pins: the card printed ١٤:٤٠ and counted down to 14:39:24, so for 36 seconds
     * it showed a time still in the future while its own countdown read zero. Both now use the
     * rounded minute, which is also the number a person reads.
     */
    @Test
    fun theCountdownTargetIsTheMinuteTheCardPrints() {
        val zone = TimeZone.getTimeZone("Africa/Cairo")
        val schedule = PrayerDay.scheduleFor(PrayerCities.byId("qena"), noonCairo)
        listOf(schedule.fajr, schedule.dhuhr, schedule.asr, schedule.maghrib, schedule.isha).forEach { at ->
            val printedInstant = printedAt(prayerClockTime(at, zone), at, zone)
            assertEquals("the card prints a time it does not count down to", roundUpToMinute(at), printedInstant)
        }
    }

    /** A printed clock string read back as the instant it stands for, on the same day. */
    private fun printedAt(printed: String, day: Long, zone: TimeZone): Long {
        val latin = printed.map { character ->
            if (character in '٠'..'٩') '0' + (character - '٠') else character
        }.joinToString("")
        val parts = latin.split(":")
        val calendar = Calendar.getInstance(zone)
        calendar.timeInMillis = day
        calendar.set(Calendar.HOUR_OF_DAY, parts[0].toInt())
        calendar.set(Calendar.MINUTE, parts[1].toInt())
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        return calendar.timeInMillis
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
