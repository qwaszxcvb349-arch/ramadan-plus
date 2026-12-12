package com.ramadanplus.core.prayer

import java.time.Instant
import kotlin.math.abs
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Checks the offline calculation against published timetables.
 *
 * Expected values were fetched from the AlAdhan timetable API (api.aladhan.com) for
 * 2026-12-10 and converted to UTC. They are the published civil times for each city,
 * so a mismatch means our calculation drifts from what people there actually see.
 */
class PrayerScheduleTest {

    private fun assertNear(expectedUtc: String, actualMillis: Long, label: String, toleranceMinutes: Double) {
        val expected = Instant.parse(expectedUtc).toEpochMilli()
        val offBy = abs(actualMillis - expected) / 60_000.0
        assertTrue("$label off by $offBy min (expected $expectedUtc)", offBy <= toleranceMinutes)
    }

    @Test fun cairoMatchesPublishedTimetable() {
        val s = PrayerCalculator.forDate(30.0444, 31.2357, 2026, 12, 10, CalculationConvention.EGYPTIAN)
        assertNear("2026-12-10T03:08:00Z", s.fajr, "Cairo Fajr", 2.0)
        assertNear("2026-12-10T04:40:00Z", s.sunrise, "Cairo Sunrise", 2.0)
        assertNear("2026-12-10T09:48:00Z", s.dhuhr, "Cairo Dhuhr", 2.0)
        assertNear("2026-12-10T12:37:00Z", s.asr, "Cairo Asr", 2.0)
        assertNear("2026-12-10T14:56:00Z", s.maghrib, "Cairo Maghrib", 2.0)
        assertNear("2026-12-10T16:18:00Z", s.isha, "Cairo Isha", 2.0)
    }

    @Test fun alexandriaMatchesPublishedTimetable() {
        val s = PrayerCalculator.forDate(31.2001, 29.9187, 2026, 12, 10, CalculationConvention.EGYPTIAN)
        assertNear("2026-12-10T03:14:00Z", s.fajr, "Alexandria Fajr", 2.0)
        assertNear("2026-12-10T04:48:00Z", s.sunrise, "Alexandria Sunrise", 2.0)
        assertNear("2026-12-10T09:53:00Z", s.dhuhr, "Alexandria Dhuhr", 2.0)
        assertNear("2026-12-10T12:40:00Z", s.asr, "Alexandria Asr", 2.0)
        assertNear("2026-12-10T14:58:00Z", s.maghrib, "Alexandria Maghrib", 2.0)
        assertNear("2026-12-10T16:22:00Z", s.isha, "Alexandria Isha", 2.0)
    }

    @Test fun makkahMatchesPublishedTimetable() {
        val s = PrayerCalculator.forDate(21.4225, 39.8262, 2026, 12, 10, CalculationConvention.UMM_AL_QURA)
        assertNear("2026-12-10T02:26:00Z", s.fajr, "Makkah Fajr", 3.0)
        assertNear("2026-12-10T03:48:00Z", s.sunrise, "Makkah Sunrise", 3.0)
        assertNear("2026-12-10T09:13:00Z", s.dhuhr, "Makkah Dhuhr", 3.0)
        assertNear("2026-12-10T12:18:00Z", s.asr, "Makkah Asr", 3.0)
        assertNear("2026-12-10T14:39:00Z", s.maghrib, "Makkah Maghrib", 3.0)
        assertNear("2026-12-10T16:09:00Z", s.isha, "Makkah Isha", 3.0)
    }

    /**
     * The phone Ahmed actually holds: Dendera, Qena. Published civil times for 2026-12-10 from the
     * AlAdhan timetable API at these coordinates with the Egyptian General Authority method, which
     * is the app's default.
     */
    @Test fun denderaMatchesPublishedTimetable() {
        val s = PrayerCalculator.forDate(26.1422, 32.6697, 2026, 12, 10, CalculationConvention.EGYPTIAN)
        assertNear("2026-12-10T02:57:00Z", s.fajr, "Dendera Fajr", 2.0)
        assertNear("2026-12-10T04:26:00Z", s.sunrise, "Dendera Sunrise", 2.0)
        assertNear("2026-12-10T09:42:00Z", s.dhuhr, "Dendera Dhuhr", 2.0)
        assertNear("2026-12-10T12:39:00Z", s.asr, "Dendera Asr", 2.0)
        assertNear("2026-12-10T14:58:00Z", s.maghrib, "Dendera Maghrib", 2.0)
        assertNear("2026-12-10T16:18:00Z", s.isha, "Dendera Isha", 2.0)
    }

    /**
     * A second date, at the exact point the app's own city list holds for Qena, because the times
     * change every day and one date proves one date.
     *
     * Published civil times for 2026-12-13 from the AlAdhan timetable API at 26.1667 / 32.7167 with
     * the Egyptian General Authority of Survey method (19.5 / 17.5) and the Shafi Asr, which is what
     * this app computes with by default: Fajr 04:58, Sunrise 06:27, Dhuhr 11:43, Asr 14:40,
     * Maghrib 16:59, Isha 18:19, Africa/Cairo (UTC+2 in December).
     */
    @Test fun qenaMatchesThePublishedTimetableOnAnotherDay() {
        val s = PrayerCalculator.forDate(26.1667, 32.7167, 2026, 12, 13, CalculationConvention.EGYPTIAN)
        assertNear("2026-12-13T02:58:00Z", s.fajr, "Qena Fajr", 2.0)
        assertNear("2026-12-13T04:27:00Z", s.sunrise, "Qena Sunrise", 2.0)
        assertNear("2026-12-13T09:43:00Z", s.dhuhr, "Qena Dhuhr", 2.0)
        assertNear("2026-12-13T12:40:00Z", s.asr, "Qena Asr", 2.0)
        assertNear("2026-12-13T14:59:00Z", s.maghrib, "Qena Maghrib", 2.0)
        assertNear("2026-12-13T16:19:00Z", s.isha, "Qena Isha", 2.0)
        println("Qena 2026-12-13: fajr=${s.fajr} sunrise=${s.sunrise} dhuhr=${s.dhuhr} asr=${s.asr} maghrib=${s.maghrib} isha=${s.isha}")
    }

    /**
     * The next day, against a second independent calculation of the same sun: 14 Dec 2026 at Qena,
     * Fajr 04:59, Sunrise 06:28, Dhuhr 11:43, Asr 14:40, Maghrib 16:59, Isha 18:19.
     *
     * The point of two dates and two sources is that a single agreement can be a coincidence. On
     * 13 Dec the app agrees with this calculation on five of six and puts Sunrise one minute later,
     * which is a seconds-level difference in how the moment is rounded, not a different method.
     */
    @Test fun qenaMatchesASecondIndependentCalculation() {
        val s = PrayerCalculator.forDate(26.16, 32.72, 2026, 12, 14, CalculationConvention.EGYPTIAN)
        assertNear("2026-12-14T02:59:00Z", s.fajr, "Qena Fajr", 2.0)
        assertNear("2026-12-14T04:28:00Z", s.sunrise, "Qena Sunrise", 2.0)
        assertNear("2026-12-14T09:43:00Z", s.dhuhr, "Qena Dhuhr", 2.0)
        assertNear("2026-12-14T12:40:00Z", s.asr, "Qena Asr", 2.0)
        assertNear("2026-12-14T14:59:00Z", s.maghrib, "Qena Maghrib", 2.0)
        assertNear("2026-12-14T16:19:00Z", s.isha, "Qena Isha", 2.0)
        println("Qena 2026-12-14: fajr=${s.fajr} sunrise=${s.sunrise} dhuhr=${s.dhuhr} asr=${s.asr} maghrib=${s.maghrib} isha=${s.isha}")
    }

    /**
     * Egypt's latitude never needs a high-latitude bound, so the two bound rules must leave Fajr and
     * Isha where the twilight angle puts them. Measured on 2026-12-11 they differ by one millisecond,
     * which is the library's minute rounding and not a bound; a bound that fired would move the time
     * by minutes. The message carries all three results so a failure says which rule moved.
     *
     * The third policy, TWILIGHT_ANGLE, is deliberately not compared: it is not a bound on a time
     * that might be impossible, it is a different way of defining the time, so it can differ even
     * where the sun does reach the angle. The default is a bound, and the default is what people get.
     */
    @Test fun theHighLatitudeBoundsDoNothingInEgypt() {
        val midnight = PrayerCalculator.forDate(26.1422, 32.6697, 2026, 12, 10, PrayerSettings(highLatitude = HighLatitudePolicy.MIDDLE_OF_NIGHT))
        val seventh = PrayerCalculator.forDate(26.1422, 32.6697, 2026, 12, 10, PrayerSettings(highLatitude = HighLatitudePolicy.SEVENTH_OF_NIGHT))
        val angle = PrayerCalculator.forDate(26.1422, 32.6697, 2026, 12, 10, PrayerSettings(highLatitude = HighLatitudePolicy.TWILIGHT_ANGLE))
        val detail = "fajr midnight=${midnight.fajr} seventh=${seventh.fajr} angle=${angle.fajr}; " +
            "isha midnight=${midnight.isha} seventh=${seventh.isha} angle=${angle.isha}"
        // Printed as well as asserted: a passing run is then evidence of the numbers too, not only a
        // green line. This test failed once on a run of the same commit, which is what put this here.
        println("Dendera high-latitude bounds: $detail")
        // A bound that bites moves the time by minutes; the library's minute rounding leaves the two
        // rules a millisecond apart on some runs, which is why this allows a second and not zero.
        assertTrue("the high-latitude bound moved Fajr at Dendera: $detail", Math.abs(midnight.fajr - seventh.fajr) <= 1_000)
        assertTrue("the high-latitude bound moved Isha at Dendera: $detail", Math.abs(midnight.isha - seventh.isha) <= 1_000)
        assertTrue("the default rule is not the one the Egyptian timetable is published with", PrayerSettings.DEFAULT.highLatitude == HighLatitudePolicy.MIDDLE_OF_NIGHT)
    }

    /**
     * The same test one rule further north, so the check above is known to be able to fail: at a
     * summer latitude where the sun never reaches the twilight angle, the rule does move Fajr.
     */
    @Test fun theHighLatitudeRuleDoesMoveFajrWhereTheSunNeverReachesTheAngle() {
        val midnight = PrayerCalculator.forDate(59.91, 10.75, 2026, 6, 21, PrayerSettings(convention = CalculationConvention.MUSLIM_WORLD_LEAGUE, highLatitude = HighLatitudePolicy.MIDDLE_OF_NIGHT))
        val seventh = PrayerCalculator.forDate(59.91, 10.75, 2026, 6, 21, PrayerSettings(convention = CalculationConvention.MUSLIM_WORLD_LEAGUE, highLatitude = HighLatitudePolicy.SEVENTH_OF_NIGHT))
        assertTrue("the high-latitude rule made no difference at Oslo in June", midnight.fajr != seventh.fajr)
    }

    @Test fun nextPrayerIsTheFirstOneAfterNow() {
        val s = PrayerCalculator.forDate(30.0444, 31.2357, 2026, 12, 10)
        val justAfterDhuhr = s.dhuhr + 60_000
        val next = s.nextAfter(justAfterDhuhr)
        assertNotNull(next)
        assertTrue("expected Asr after Dhuhr", next!!.name == PrayerName.ASR)
        assertTrue("before Fajr the next prayer is Fajr", s.nextAfter(s.fajr - 3_600_000)!!.name == PrayerName.FAJR)
        assertTrue("after Isha the day is over", s.nextAfter(s.isha + 60_000) == null)
    }

    @Test fun prayerOrderIsChronological() {
        val s = PrayerCalculator.forDate(30.0444, 31.2357, 2026, 12, 10)
        val times = s.all().map { it.epochMillis }
        assertTrue("prayer times must increase through the day", times == times.sorted())
    }

    @Test fun qiblaFromCairoPointsToMakkah() {
        val direction = PrayerCalculator.qiblaDirection(30.0444, 31.2357)
        assertTrue("Cairo qibla is roughly ESE, got $direction", direction in 130.0..142.0)
    }

    @Test
    fun `a day the sun never sets on answers null instead of crashing`() {
        // Tromso in late December: no sunrise and no sunset, so the library has no times to give.
        // Whatever it answers, it must not be a NullPointerException from inside a library field:
        // that is a crash on someone's Fajr, and the app can only report what it is told.
        val schedule = PrayerCalculator.forDateOrNull(69.6492, 18.9553, 2026, 12, 21)
        if (schedule == null) {
            val thrown = runCatching { PrayerCalculator.forDate(69.6492, 18.9553, 2026, 12, 21) }
            assertTrue(
                "a day with no times fails by name, not by a null",
                thrown.exceptionOrNull() is PrayerCalculator.PrayerCalculationException,
            )
        } else {
            assertTrue("a schedule it did give has a Fajr", schedule.fajr > 0)
        }
    }

    @Test
    fun `an ordinary day still computes`() {
        val cairo = PrayerCalculator.forDateOrNull(30.0444, 31.2357, 2026, 12, 11)
        assertNotNull("Cairo always has a day", cairo)
        assertTrue("Fajr is before sunrise", cairo!!.fajr < cairo.sunrise)
    }
}
