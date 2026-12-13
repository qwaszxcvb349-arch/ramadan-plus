package com.ramadanplus

import com.ramadanplus.core.prayer.PrayerName
import com.ramadanplus.core.prayer.PrayerSchedule
import com.ramadanplus.prayer.PrayerCities
import com.ramadanplus.ui.worship.CityMode
import com.ramadanplus.ui.worship.Fix
import com.ramadanplus.ui.worship.IqamaOffsets
import com.ramadanplus.ui.worship.arabicDigits
import com.ramadanplus.ui.worship.distanceKm
import com.ramadanplus.ui.worship.formatCountdown
import com.ramadanplus.ui.worship.iqamaMillis
import com.ramadanplus.ui.worship.millisUntil
import com.ramadanplus.ui.worship.nearestCity
import com.ramadanplus.ui.worship.nextIqama
import com.ramadanplus.ui.worship.resolveCity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The screen's own arithmetic: the iqama gaps, the countdown text, and which city a position lands
 * on. The astronomy is not here - the prayer module's tests already hold that against published
 * timetables, and this file takes those times as given.
 */
class WorshipStateTest {

    // One hour apart on a day, so a twenty-minute iqama gap stays inside the day it belongs to.
    private val today = PrayerSchedule(
        fajr = 1_000_000_000,
        sunrise = 1_003_600_000,
        dhuhr = 1_007_200_000,
        asr = 1_010_800_000,
        maghrib = 1_014_400_000,
        isha = 1_018_000_000,
    )
    private val tomorrow = PrayerSchedule(
        fajr = 1_086_400_000,
        sunrise = 1_090_000_000,
        dhuhr = 1_093_600_000,
        asr = 1_097_200_000,
        maghrib = 1_100_800_000,
        isha = 1_104_400_000,
    )

    // ---- iqama ---------------------------------------------------------------------------------

    @Test
    fun theStartingGapsAreTheEgyptianOnesAndSunriseHasNone() {
        val offsets = IqamaOffsets.DEFAULT
        assertEquals(20, offsets.fajr)
        assertEquals(10, offsets.dhuhr)
        assertEquals(10, offsets.asr)
        assertEquals(5, offsets.maghrib)
        assertEquals(10, offsets.isha)
        assertNull("sunrise is a time, not a prayer", offsets.minutesFor(PrayerName.SUNRISE))
        assertEquals(20, offsets.minutesFor(PrayerName.FAJR))
    }

    @Test
    fun aGapCannotBeSetOutsideWhatTheStoreWouldKeep() {
        assertEquals(60, IqamaOffsets.DEFAULT.with(PrayerName.FAJR, 100).fajr)
        assertEquals(0, IqamaOffsets.DEFAULT.with(PrayerName.FAJR, -5).fajr)
        assertEquals(15, IqamaOffsets.DEFAULT.with(PrayerName.ISHA, 15).isha)
        assertEquals(
            "sunrise has no gap to change",
            IqamaOffsets.DEFAULT,
            IqamaOffsets.DEFAULT.with(PrayerName.SUNRISE, 30),
        )
    }

    @Test
    fun theIqamaStandsTheGapAfterThePrintedAdhan() {
        // The gap is counted from the minute the prayer is PRINTED at, not from the raw instant: the
        // row reads "الظهر ١١:٤٤ · الإقامة ١١:٥٤", and an iqama built from 11:43:05 would print 11:53
        // under a prayer printed 11:44. One second past a minute therefore lands on the next minute
        // before the gap is added.
        assertEquals(60_000L + 20 * 60_000L, iqamaMillis(1_000L, 20))
        assertEquals(60_000L, iqamaMillis(1_000L, 0))
        assertEquals("a base already on the minute does not move", 120_000L, iqamaMillis(120_000L, 0))
        assertEquals(
            "an impossible gap is clamped, not multiplied",
            60_000L + 60 * 60_000L,
            iqamaMillis(1_000L, 500),
        )
    }

    @Test
    fun theNextIqamaIsTheFirstOneStillAheadAndNeverSunrise() {
        val offsets = IqamaOffsets.DEFAULT
        val fajrIqama = iqamaMillis(today.fajr, offsets.fajr)
        assertEquals(PrayerName.FAJR, nextIqama(today, tomorrow, offsets, 0)!!.name)
        // Just after Fajr's iqama, Dhuhr's is next, and sunrise is skipped over.
        assertEquals(PrayerName.DHUHR, nextIqama(today, tomorrow, offsets, fajrIqama + 1)!!.name)
        // The exact moment of an iqama is not still ahead of itself.
        assertEquals(PrayerName.DHUHR, nextIqama(today, tomorrow, offsets, fajrIqama)!!.name)
    }

    @Test
    fun afterTheLastIqamaTheNextOneIsTomorrowsFajr() {
        val offsets = IqamaOffsets.DEFAULT
        val ishaIqama = iqamaMillis(today.isha, offsets.isha)
        val next = nextIqama(today, tomorrow, offsets, ishaIqama + 1)
        assertEquals(PrayerName.FAJR, next!!.name)
        assertEquals(iqamaMillis(tomorrow.fajr, offsets.fajr), next.atMillis)
    }

    // ---- countdown -----------------------------------------------------------------------------

    @Test
    fun numbersAreWrittenInArabicIndicDigits() {
        assertEquals("١٤٤٧", arabicDigits(1447))
        assertEquals("٠", arabicDigits(0))
        assertEquals("١٢:٣٠", arabicDigits("12:30"))
        assertEquals("لا أرقام", arabicDigits("لا أرقام"))
    }

    @Test
    fun theCountdownReadsInHoursMinutesAndSeconds() {
        assertEquals("٩ ث", formatCountdown(9_000))
        assertEquals("١ د ٠٥ ث", formatCountdown(65_000))
        assertEquals("٢ س ١٤ د ٠٩ ث", formatCountdown(2 * 3_600_000L + 14 * 60_000L + 9_000L))
        assertEquals("٠ ث", formatCountdown(0))
        assertEquals("a clock that has passed reads zero, not a negative", "٠ ث", formatCountdown(-5_000))
    }

    @Test
    fun timeLeftNeverGoesNegative() {
        assertEquals(0L, millisUntil(1_000, 2_000))
        assertEquals(500L, millisUntil(2_000, 1_500))
    }

    // ---- city ----------------------------------------------------------------------------------

    @Test
    fun distanceIsMeasuredOnTheEarthAndNotOnAFlatMap() {
        val cairoAlexandria = distanceKm(30.0444, 31.2358, 31.1975, 29.8925)
        assertTrue("Cairo to Alexandria is about 180 km, got $cairoAlexandria", cairoAlexandria in 165.0..195.0)
        assertEquals(0.0, distanceKm(30.0, 31.0, 30.0, 31.0), 0.001)
    }

    @Test
    fun aPositionLandsOnTheNearestGovernorate() {
        assertEquals("qena", nearestCity(26.16, 32.72).id)
        assertEquals("cairo", nearestCity(30.05, 31.24).id)
        assertEquals("alexandria", nearestCity(31.20, 29.90).id)
        assertEquals("aswan", nearestCity(24.09, 32.90).id)
        // Between Zagazig and Benha the nearer of the two wins rather than Cairo.
        assertEquals("zagazig", nearestCity(30.57, 31.50).id)
    }

    @Test
    fun autoModeFollowsThePositionAndFallsBackToThePick() {
        val saved = PrayerCities.byId("cairo")
        val qenaFix = Fix(26.16, 32.72, 1_000L)
        assertEquals("qena", resolveCity(CityMode.AUTO, qenaFix, saved).id)
        assertEquals("without a fix the saved city stands", "cairo", resolveCity(CityMode.AUTO, null, saved).id)
        assertEquals(
            "a manual pick is not overridden by the position",
            "cairo",
            resolveCity(CityMode.MANUAL, qenaFix, saved).id,
        )
    }

    @Test
    fun everyGovernorateHasOneEntryInsideEgypt() {
        val cities = PrayerCities.all
        assertEquals("one entry per governorate", 27, cities.size)
        assertEquals("ids must be unique", cities.size, cities.map { it.id }.toSet().size)
        cities.forEach { city ->
            assertTrue("blank id", city.id.isNotBlank())
            assertTrue("no Arabic name for ${city.id}", city.nameAr.any { it.code in 0x0600..0x06FF })
            assertTrue("${city.id} is not inside Egypt: ${city.latitude}", city.latitude in 21.9..31.7)
            assertTrue("${city.id} is not inside Egypt: ${city.longitude}", city.longitude in 24.6..36.9)
            assertEquals("byId must resolve ${city.id}", city.id, PrayerCities.byId(city.id).id)
        }
        assertEquals("every city must be reachable from a position", cities.size, cities.map {
            nearestCity(it.latitude, it.longitude).id
        }.toSet().size)
    }
}
