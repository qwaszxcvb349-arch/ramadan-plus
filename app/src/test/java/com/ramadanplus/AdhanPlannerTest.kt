package com.ramadanplus

import com.ramadanplus.core.prayer.PrayerName
import com.ramadanplus.core.prayer.PrayerSchedule
import com.ramadanplus.prayer.AdhanPlanner
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The choice of which prayer rings next, without a device.
 *
 * The times here are made up on purpose: the point is the rule, not the astronomy, which the prayer
 * module's own tests already check against published timetables.
 */
class AdhanPlannerTest {

    private val today = PrayerSchedule(fajr = 1_000, sunrise = 2_000, dhuhr = 3_000, asr = 4_000, maghrib = 5_000, isha = 6_000)
    private val tomorrow = PrayerSchedule(fajr = 10_000, sunrise = 11_000, dhuhr = 12_000, asr = 13_000, maghrib = 14_000, isha = 15_000)

    @Test
    fun picksTheFirstPrayerStillAhead() {
        val alarm = AdhanPlanner.next(today, tomorrow, 3_500)!!
        assertEquals(PrayerName.ASR, alarm.name)
        assertEquals(4_000L, alarm.atMillis)
    }

    @Test
    fun sunriseNeverRings() {
        // Between Fajr and Dhuhr the next prayer is Dhuhr, not the sunrise in between.
        assertEquals(PrayerName.DHUHR, AdhanPlanner.next(today, tomorrow, 1_500)!!.name)
    }

    @Test
    fun afterIshaTheNextAlarmIsTomorrowsFajr() {
        val alarm = AdhanPlanner.next(today, tomorrow, 6_500)!!
        assertEquals(PrayerName.FAJR, alarm.name)
        assertEquals(10_000L, alarm.atMillis)
    }

    @Test
    fun theExactMomentOfAPrayerIsNotItsOwnNextAlarm() {
        assertEquals(PrayerName.MAGHRIB, AdhanPlanner.next(today, tomorrow, 4_000)!!.name)
    }
}
