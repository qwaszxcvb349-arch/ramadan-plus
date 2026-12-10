package com.ramadanplus.core.prayer

import com.batoulapps.adhan.CalculationMethod
import com.batoulapps.adhan.Coordinates
import com.batoulapps.adhan.PrayerTimes
import com.batoulapps.adhan.Qibla
import com.batoulapps.adhan.data.DateComponents

/**
 * Which calculation convention to use. The default is the Egyptian General Authority of Survey,
 * which is the convention used for prayer timetables in Egypt.
 */
enum class CalculationConvention(internal val method: CalculationMethod) {
    EGYPTIAN(CalculationMethod.EGYPTIAN),
    UMM_AL_QURA(CalculationMethod.UMM_AL_QURA),
    MUSLIM_WORLD_LEAGUE(CalculationMethod.MUSLIM_WORLD_LEAGUE),
    KARACHI(CalculationMethod.KARACHI),
    NORTH_AMERICA(CalculationMethod.NORTH_AMERICA),
}

enum class PrayerName { FAJR, SUNRISE, DHUHR, ASR, MAGHRIB, ISHA }

data class PrayerInstant(val name: PrayerName, val epochMillis: Long)

/** One day of prayer times for one place, as UTC instants. Times are computed on the device, offline. */
data class PrayerSchedule(
    val fajr: Long,
    val sunrise: Long,
    val dhuhr: Long,
    val asr: Long,
    val maghrib: Long,
    val isha: Long,
) {
    fun all(): List<PrayerInstant> = listOf(
        PrayerInstant(PrayerName.FAJR, fajr),
        PrayerInstant(PrayerName.SUNRISE, sunrise),
        PrayerInstant(PrayerName.DHUHR, dhuhr),
        PrayerInstant(PrayerName.ASR, asr),
        PrayerInstant(PrayerName.MAGHRIB, maghrib),
        PrayerInstant(PrayerName.ISHA, isha),
    )

    /** The first prayer strictly after [nowMillis], or null once the day's prayers are over. */
    fun nextAfter(nowMillis: Long): PrayerInstant? = all().firstOrNull { it.epochMillis > nowMillis }

    /** The prayer whose window contains [nowMillis], or null before Fajr. */
    fun currentAt(nowMillis: Long): PrayerName? =
        all().lastOrNull { it.epochMillis <= nowMillis }?.name
}

object PrayerCalculator {

    fun forDate(
        latitude: Double,
        longitude: Double,
        year: Int,
        month: Int,
        day: Int,
        convention: CalculationConvention = CalculationConvention.EGYPTIAN,
    ): PrayerSchedule {
        val coordinates = Coordinates(latitude, longitude)
        val times = PrayerTimes(coordinates, DateComponents(year, month, day), convention.method.parameters)
        return PrayerSchedule(
            fajr = times.fajr.time,
            sunrise = times.sunrise.time,
            dhuhr = times.dhuhr.time,
            asr = times.asr.time,
            maghrib = times.maghrib.time,
            isha = times.isha.time,
        )
    }

    /** Qibla direction in degrees clockwise from true north. */
    fun qiblaDirection(latitude: Double, longitude: Double): Double =
        Qibla(Coordinates(latitude, longitude)).direction
}
