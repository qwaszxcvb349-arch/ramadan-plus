package com.ramadanplus.core.prayer

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The three choices the prayer screen offers, checked against what they are supposed to do.
 *
 * Each test names the behaviour a person would notice: a different convention moves Fajr and Isha
 * and leaves the sun's own times alone; the madhab moves Asr and nothing else; the high-latitude
 * rule decides Fajr and Isha where the sun never reaches the angle, and cannot touch Egypt.
 *
 * The expected values are the times this calculation prints for Cairo on 2026-12-10 and London on
 * 2026-06-21, read off the same library the app ships. They are here to catch a change of defaults
 * or a parameter that leaks from one call into the next, not to re-derive astronomy.
 */
class PrayerSettingsTest {

    private val cairoLat = 30.0444
    private val cairoLon = 31.2357

    private fun minutes(a: Long, b: Long): Double = abs(a - b) / 60_000.0

    private fun assertSame(label: String, expected: Long, actual: Long) =
        assertTrue("$label moved by ${minutes(expected, actual)} min", minutes(expected, actual) <= 1.0)

    private fun assertNear(label: String, expected: Long, actual: Long, toleranceMinutes: Double) {
        val offBy = minutes(expected, actual)
        assertTrue("$label off by $offBy min", offBy <= toleranceMinutes)
    }

    private fun cairo(settings: PrayerSettings): PrayerSchedule =
        PrayerCalculator.forDate(cairoLat, cairoLon, 2026, 12, 10, settings)

    @Test
    fun `the shipped default is the Egyptian angles with the Shafi Asr`() {
        val settings = PrayerSettings.DEFAULT
        assertEquals(CalculationConvention.EGYPTIAN, settings.convention)
        assertEquals(AsrMadhab.SHAFI, settings.madhab)
        assertEquals(HighLatitudePolicy.MIDDLE_OF_NIGHT, settings.highLatitude)

        // The same times the published-timetable test asserts, reached through the default.
        val s = PrayerCalculator.forDate(cairoLat, cairoLon, 2026, 12, 10)
        assertSame("Fajr", cairo(settings).fajr, s.fajr)
    }

    @Test
    fun `each convention uses its own angles for Fajr and Isha`() {
        val egyptian = cairo(PrayerSettings(CalculationConvention.EGYPTIAN))
        val league = cairo(PrayerSettings(CalculationConvention.MUSLIM_WORLD_LEAGUE))
        val ummAlQura = cairo(PrayerSettings(CalculationConvention.UMM_AL_QURA))
        val karachi = cairo(PrayerSettings(CalculationConvention.KARACHI))
        val northAmerica = cairo(PrayerSettings(CalculationConvention.NORTH_AMERICA))

        // 19.5 degrees against 18: the deeper angle is the earlier Fajr, by about seven minutes here.
        assertTrue(
            "the league's 18 degrees must put Fajr later than Egypt's 19.5",
            league.fajr > egyptian.fajr,
        )
        assertNear("league Fajr", egyptian.fajr + 7 * 60_000L, league.fajr, 1.0)
        assertNear("Umm al-Qura Fajr", egyptian.fajr + 4 * 60_000L, ummAlQura.fajr, 1.0)
        assertNear("Karachi Fajr", egyptian.fajr + 7 * 60_000L, karachi.fajr, 1.0)
        assertNear("North America Fajr", egyptian.fajr + 21 * 60_000L, northAmerica.fajr, 1.0)

        // 17.5 degrees for Egypt against 17 for the league: two minutes apart on Isha.
        assertNear("league Isha", egyptian.isha - 2 * 60_000L, league.isha, 1.0)
        assertNear("Umm al-Qura Isha", egyptian.isha + 7 * 60_000L, ummAlQura.isha, 1.0)

        // The angles are Fajr and Isha only: sunrise and maghrib are the sun's own crossings.
        listOf(league, ummAlQura, karachi, northAmerica).forEach { other ->
            assertSame("sunrise", egyptian.sunrise, other.sunrise)
            assertSame("maghrib", egyptian.maghrib, other.maghrib)
        }
    }

    @Test
    fun `the Hanafi madhab puts Asr later and moves nothing else`() {
        val shafi = cairo(PrayerSettings(madhab = AsrMadhab.SHAFI))
        val hanafi = cairo(PrayerSettings(madhab = AsrMadhab.HANAFI))

        assertTrue("Hanafi Asr must be after the Shafi one", hanafi.asr > shafi.asr)
        // Two shadow lengths against one: forty-two minutes in Cairo in December.
        assertNear("Hanafi Asr", shafi.asr + 42 * 60_000L, hanafi.asr, 1.0)

        assertSame("Fajr", shafi.fajr, hanafi.fajr)
        assertSame("sunrise", shafi.sunrise, hanafi.sunrise)
        assertSame("Dhuhr", shafi.dhuhr, hanafi.dhuhr)
        assertSame("Maghrib", shafi.maghrib, hanafi.maghrib)
        assertSame("Isha", shafi.isha, hanafi.isha)
    }

    @Test
    fun `the high-latitude rule decides Fajr and Isha where the sun never reaches the angle`() {
        // London in June: the sun stops at about -15 degrees, so 18 degrees of twilight never happens
        // and the rule is the only thing that can place Fajr and Isha at all.
        fun london(rule: HighLatitudePolicy): PrayerSchedule = PrayerCalculator.forDate(
            51.5074,
            -0.1278,
            2026,
            6,
            21,
            PrayerSettings(CalculationConvention.MUSLIM_WORLD_LEAGUE, AsrMadhab.SHAFI, rule),
        )

        val middle = london(HighLatitudePolicy.MIDDLE_OF_NIGHT)
        val seventh = london(HighLatitudePolicy.SEVENTH_OF_NIGHT)
        val twilight = london(HighLatitudePolicy.TWILIGHT_ANGLE)

        // Half the night in either direction puts both ends at the middle of the night, which is what
        // this rule means and why it is the one that keeps a summer timetable continuous. The night
        // is sunset today to sunrise tomorrow, so it is measured from the two days themselves.
        val tomorrowSunrise = PrayerCalculator.forDate(
            51.5074,
            -0.1278,
            2026,
            6,
            22,
            PrayerSettings(CalculationConvention.MUSLIM_WORLD_LEAGUE),
        ).sunrise
        val halfNight = (tomorrowSunrise - middle.maghrib) / 2
        assertNear("middle-of-the-night Fajr", middle.sunrise - halfNight, middle.fajr, 2.0)
        assertNear("middle-of-the-night Isha", middle.maghrib + halfNight, middle.isha, 2.0)

        // A seventh of the night keeps Fajr close to sunrise and Isha close to sunset.
        assertNear("seventh-of-the-night Fajr", seventh.sunrise - 63 * 60_000L, seventh.fajr, 2.0)
        assertNear("seventh-of-the-night Isha", seventh.maghrib + 63 * 60_000L, seventh.isha, 2.0)

        // The twilight-angle rule uses the convention's own angle, 18/60 of the night.
        // 18/60 of the night before sunrise: 132 minutes here.
        assertNear("twilight-angle Fajr", twilight.sunrise - 132 * 60_000L, twilight.fajr, 2.0)
        // 17/60 of the night after maghrib: 125 minutes here, the league's own Isha angle.
        assertNear("twilight-angle Isha", twilight.maghrib + 125 * 60_000L, twilight.isha, 2.0)

        // And the three really are three different answers, in the order their names promise.
        assertTrue("seventh is later than twilight, which is later than middle", seventh.fajr > twilight.fajr)
        assertTrue("twilight is later than middle", twilight.fajr > middle.fajr)
        assertTrue("seventh Isha is earlier than twilight", seventh.isha < twilight.isha)
        assertTrue("twilight Isha is earlier than middle", twilight.isha < middle.isha)

        listOf(middle, seventh, twilight).forEach { day ->
            val times = day.all().map { it.epochMillis }
            assertTrue("prayer times must still increase through the day", times == times.sorted())
        }
    }

    @Test
    fun `no high-latitude rule can move an Egyptian timetable`() {
        val middle = cairo(PrayerSettings(highLatitude = HighLatitudePolicy.MIDDLE_OF_NIGHT))
        listOf(HighLatitudePolicy.SEVENTH_OF_NIGHT, HighLatitudePolicy.TWILIGHT_ANGLE).forEach { rule ->
            val other = cairo(PrayerSettings(highLatitude = rule))
            assertSame("Fajr with $rule", middle.fajr, other.fajr)
            assertSame("Isha with $rule", middle.isha, other.isha)
        }
    }

    @Test
    fun `one call cannot leave its madhab behind for the next`() {
        val shafiFirst = cairo(PrayerSettings(madhab = AsrMadhab.SHAFI)).asr
        val hanafi = cairo(PrayerSettings(madhab = AsrMadhab.HANAFI)).asr
        val shafiAgain = cairo(PrayerSettings(madhab = AsrMadhab.SHAFI)).asr

        assertTrue("the Hanafi call must move Asr", hanafi > shafiFirst)
        assertSame("the Shafi Asr must come back unchanged", shafiFirst, shafiAgain)
    }
}
