package com.ramadanplus.prayer

import com.ramadanplus.core.prayer.PrayerCalculator
import com.ramadanplus.core.prayer.PrayerSchedule
import com.ramadanplus.core.prayer.PrayerSettings
import java.util.Calendar

/**
 * One day of times for a city, at an offset in days from the day [nowMillis] falls on.
 *
 * The next day is reached by adding a day on the calendar, not by adding 24 hours: Egypt runs
 * daylight saving from April to October, and the two days a year the clock moves would otherwise
 * ask for the wrong date.
 *
 * It lives here, next to the other prayer helpers, so the prayer screen, the home screen and the
 * adhan alarm all ask the same code for a schedule. Three copies of this arithmetic is three
 * chances for the home card and the alarm to name different times.
 */
object PrayerDay {

    /**
     * [place] is the phone's own position when the screen had one. Passing it here is what keeps the
     * home card, the prayer screen and the alarm on the same coordinates; the city is the fallback.
     */
    fun scheduleFor(
        city: PrayerCity,
        nowMillis: Long,
        dayOffset: Int = 0,
        settings: PrayerSettings = PrayerSettings.DEFAULT,
        place: PrayerPlace? = null,
    ): PrayerSchedule {
        val calendar = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_MONTH, dayOffset)
        }
        return PrayerCalculator.forDate(
            place?.latitude ?: city.latitude,
            place?.longitude ?: city.longitude,
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH) + 1,
            calendar.get(Calendar.DAY_OF_MONTH),
            settings,
        )
    }
}
