package com.ramadanplus.core.prayer

import com.batoulapps.adhan.CalculationMethod
import com.batoulapps.adhan.CalculationParameters
import com.batoulapps.adhan.Coordinates
import com.batoulapps.adhan.HighLatitudeRule
import com.batoulapps.adhan.Madhab
import com.batoulapps.adhan.PrayerTimes
import com.batoulapps.adhan.Qibla
import com.batoulapps.adhan.data.DateComponents

/**
 * Which calculation convention to use.
 *
 * [EGYPTIAN] is spelled out here rather than taken from the library preset on purpose: the
 * library's Egyptian preset uses 20/18 degrees, while the Egyptian General Authority of Survey
 * angles that Egyptian timetables are published with are 19.5/17.5. Using the preset put us
 * several minutes off the published times, which the Cairo and Alexandria tests caught.
 */
enum class CalculationConvention {
    EGYPTIAN,
    UMM_AL_QURA,
    MUSLIM_WORLD_LEAGUE,
    KARACHI,
    NORTH_AMERICA,
    ;

    /**
     * The library parameters for this convention, with the two choices the prompt asks for on top:
     * the madhab that times Asr, and the rule that bounds Fajr and Isha where the sun never reaches
     * the twilight angle.
     *
     * A fresh object every call. The library's presets are built fresh by `getParameters()` too, but
     * this does not lean on that: writing a madhab onto a shared instance would change the next
     * calculation in the same process as well, and the person would see the Asr of a choice they
     * did not make.
     */
    fun parameters(
        madhab: AsrMadhab = AsrMadhab.SHAFI,
        highLatitude: HighLatitudePolicy = HighLatitudePolicy.MIDDLE_OF_NIGHT,
        custom: CustomAngles? = null,
    ): CalculationParameters {
        val base = when (this) {
            EGYPTIAN -> CalculationParameters(19.5, 17.5, CalculationMethod.OTHER)
            UMM_AL_QURA -> CalculationMethod.UMM_AL_QURA.parameters
            MUSLIM_WORLD_LEAGUE -> CalculationMethod.MUSLIM_WORLD_LEAGUE.parameters
            KARACHI -> CalculationMethod.KARACHI.parameters
            NORTH_AMERICA -> CalculationMethod.NORTH_AMERICA.parameters
        }
        val resolved = custom?.let { angles ->
            CalculationParameters(angles.fajrAngle, angles.ishaAngle, CalculationMethod.OTHER)
        } ?: base
        return resolved.also { parameters ->
            parameters.madhab = when (madhab) {
                AsrMadhab.SHAFI -> Madhab.SHAFI
                AsrMadhab.HANAFI -> Madhab.HANAFI
            }
            parameters.highLatitudeRule = when (highLatitude) {
                HighLatitudePolicy.MIDDLE_OF_NIGHT -> HighLatitudeRule.MIDDLE_OF_THE_NIGHT
                HighLatitudePolicy.SEVENTH_OF_NIGHT -> HighLatitudeRule.SEVENTH_OF_THE_NIGHT
                HighLatitudePolicy.TWILIGHT_ANGLE -> HighLatitudeRule.TWILIGHT_ANGLE
            }
        }
    }
}

/**
 * How Asr is timed: the shadow a thing casts.
 *
 * [SHAFI] is one shadow length, which is also how the Maliki and Hanbali schools time it. [HANAFI]
 * is two, which puts Asr later in the afternoon by roughly the length of the shadow. Nothing else
 * on the timetable moves.
 */
enum class AsrMadhab { SHAFI, HANAFI }

/** Two twilight angles in degrees, for a convention that is not one of the named presets. */
data class CustomAngles(val fajrAngle: Double, val ishaAngle: Double)

/**
 * What to do with Fajr and Isha at a latitude where the sun never gets far enough below the horizon
 * to reach the convention's angle.
 *
 * The three are the ones the calculation libraries and the timetables they follow use. Which one is
 * right is a decision for the person and their mosque, so it is a choice and not a constant. In
 * Egypt the sun is far enough down on every night of the year for none of them to apply; they
 * matter for a phone that computes for a city further north.
 */
enum class HighLatitudePolicy { MIDDLE_OF_NIGHT, SEVENTH_OF_NIGHT, TWILIGHT_ANGLE }

/**
 * Everything the person can choose about how the times are worked out, in one value.
 *
 * The defaults are the ones Egyptian timetables are published with, so a fresh install is right
 * before anyone opens the settings.
 */
data class PrayerSettings(
    val convention: CalculationConvention = CalculationConvention.EGYPTIAN,
    val madhab: AsrMadhab = AsrMadhab.SHAFI,
    val highLatitude: HighLatitudePolicy = HighLatitudePolicy.MIDDLE_OF_NIGHT,
    /**
     * Angles that come from somewhere other than a named convention.
     *
     * The site offers fourteen conventions and the named presets here are five of them, so the
     * wrapper that must agree with the site's own timetable carries the site's two angles instead of
     * rounding them to the nearest preset. Null keeps the named convention, which is what every
     * existing caller gets.
     */
    val custom: CustomAngles? = null,
) {
    companion object {
        val DEFAULT = PrayerSettings()
    }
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

    /**
     * The last entry on the timetable whose time has passed, or null before Fajr.
     *
     * Deliberately not "the prayer whose window contains now": sunrise is on this list and has no
     * window, and the row this marks says where the day has reached, not that anything is happening.
     * The screen labels it أنت هنا for that reason.
     */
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
        settings: PrayerSettings = PrayerSettings.DEFAULT,
    ): PrayerSchedule = forDateOrNull(latitude, longitude, year, month, day, settings)
        ?: throw PrayerCalculationException(latitude, longitude, year, month, day)

    /**
     * The same calculation, answering null instead of throwing when the day cannot be computed.
     *
     * Some latitudes have days the sun never sets on, and the library answers those with no times at
     * all. Reaching into a null time would crash on someone's Fajr, so the failure is caught here
     * and named. The city list is Egyptian governorates today, which is why this has never fired;
     * it fires the moment a city north of the arctic circle is added.
     */
    fun forDateOrNull(
        latitude: Double,
        longitude: Double,
        year: Int,
        month: Int,
        day: Int,
        settings: PrayerSettings = PrayerSettings.DEFAULT,
    ): PrayerSchedule? = try {
        val coordinates = Coordinates(latitude, longitude)
        val parameters = settings.convention.parameters(
            settings.madhab,
            settings.highLatitude,
            settings.custom,
        )
        val times = PrayerTimes(coordinates, DateComponents(year, month, day), parameters)
        PrayerSchedule(
            fajr = times.fajr.time,
            sunrise = times.sunrise.time,
            dhuhr = times.dhuhr.time,
            asr = times.asr.time,
            maghrib = times.maghrib.time,
            isha = times.isha.time,
        )
    } catch (impossible: RuntimeException) {
        // A null time inside the library arrives as a NullPointerException; the catch is what turns
        // "it crashed" into "this day has no times", which the caller can show.
        null
    }

    /** The same calculation for a caller that only has the convention to hand. */
    fun forDate(
        latitude: Double,
        longitude: Double,
        year: Int,
        month: Int,
        day: Int,
        convention: CalculationConvention,
    ): PrayerSchedule = forDate(latitude, longitude, year, month, day, PrayerSettings(convention))

    /** The day has no prayer times: no sun to reckon by, at that latitude and date. */
    class PrayerCalculationException(
        latitude: Double,
        longitude: Double,
        year: Int,
        month: Int,
        day: Int,
    ) : IllegalStateException(
        "no prayer times for $latitude,$longitude on $year-$month-$day",
    )

    /** Qibla direction in degrees clockwise from true north. */
    fun qiblaDirection(latitude: Double, longitude: Double): Double =
        Qibla(Coordinates(latitude, longitude)).direction
}
