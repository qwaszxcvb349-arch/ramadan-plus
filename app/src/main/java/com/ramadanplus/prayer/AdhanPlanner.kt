package com.ramadanplus.prayer

import com.ramadanplus.core.prayer.PrayerName
import com.ramadanplus.core.prayer.PrayerSchedule

/**
 * Which prayer the next alarm is for.
 *
 * Pure, so the choice can be tested without a device: given today's and tomorrow's times and the
 * current moment, the answer is the first prayer still ahead, sunrise never counts, and after Isha
 * the answer comes from tomorrow's Fajr. A day with no prayer left and no tomorrow is null rather
 * than a guess.
 */
object AdhanPlanner {

    data class Alarm(val name: PrayerName, val atMillis: Long)

    fun next(
        today: PrayerSchedule,
        tomorrow: PrayerSchedule,
        nowMillis: Long,
        wanted: (PrayerName) -> Boolean = { it != PrayerName.SUNRISE },
    ): Alarm? {
        val later = today.all().firstOrNull { wanted(it.name) && it.epochMillis > nowMillis }
        if (later != null) return Alarm(later.name, later.epochMillis)
        val firstTomorrow = tomorrow.all().firstOrNull { wanted(it.name) }
        return firstTomorrow?.let { Alarm(it.name, it.epochMillis) }
    }
}
