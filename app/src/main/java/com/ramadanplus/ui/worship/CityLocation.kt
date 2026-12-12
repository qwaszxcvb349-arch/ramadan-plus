package com.ramadanplus.ui.worship

import android.content.Context
import com.ramadanplus.prayer.PrayerCity
import com.ramadanplus.prayer.PrayerCities
import com.ramadanplus.prayer.PrayerCityStore
import com.ramadanplus.prayer.PrayerPlace
import com.ramadanplus.prayer.PrayerPlaces
import com.ramadanplus.prayer.Position
import com.ramadanplus.prayer.alarmPlaceSettled
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Which city the times belong to: the one the phone is standing in, or the one the person picked.
 *
 * The old behaviour was a fixed list of sixteen cities with Cairo assumed. That is wrong for anyone
 * outside those sixteen and wrong by half an hour for anyone between them, so the city is now taken
 * from the device's own position when the person allows it, and the list stays as the manual
 * override. Nothing here guesses: with no permission and no fix the saved city stands, and the
 * screen says which of the two it is showing.
 */

/** Where the times come from: the phone's position, or the person's own pick. */
enum class CityMode { AUTO, MANUAL }

/** A position the device reported, and when it reported it. */
data class Fix(val latitude: Double, val longitude: Double, val atMillis: Long)

/**
 * Distance between two points on the earth, in kilometres.
 *
 * Haversine on a sphere of radius 6371 km. Over the few hundred kilometres that separate one
 * Egyptian governorate from the next this is accurate to a few metres, which is far finer than the
 * minute the times are shown in.
 */
fun distanceKm(latitude1: Double, longitude1: Double, latitude2: Double, longitude2: Double): Double {
    val radians = Math.PI / 180.0
    val dLat = (latitude2 - latitude1) * radians
    val dLon = (longitude2 - longitude1) * radians
    val a = sin(dLat / 2).pow(2) +
        cos(latitude1 * radians) * cos(latitude2 * radians) * sin(dLon / 2).pow(2)
    return 2 * EARTH_RADIUS_KM * asin(sqrt(a))
}

private const val EARTH_RADIUS_KM = 6371.0

/** The nearest city in the catalogue, which is how a position becomes a timetable. */
fun nearestCity(
    latitude: Double,
    longitude: Double,
    cities: List<PrayerCity> = PrayerCities.all,
): PrayerCity = cities.minBy { distanceKm(latitude, longitude, it.latitude, it.longitude) }

/**
 * The city the screen should show.
 *
 * Auto mode uses the fix only when there is one; without it the saved city stands, so a phone with
 * location switched off keeps showing the times it showed yesterday instead of jumping to Cairo.
 */
fun resolveCity(mode: CityMode, fix: Fix?, savedCity: PrayerCity): PrayerCity =
    if (mode == CityMode.AUTO && fix != null) nearestCity(fix.latitude, fix.longitude) else savedCity

/**
 * The mode and the last position, kept on the device.
 *
 * The city itself stays in the prayer module's own store because the adhan scheduler reads it from
 * there: one place decides which city rings the alarm and which city is on the screen.
 */
class WorshipCityStore(private val context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("worship_city", Context.MODE_PRIVATE)

    fun mode(): CityMode =
        if (prefs.getString(KEY_MODE, MODE_AUTO) == MODE_MANUAL) CityMode.MANUAL else CityMode.AUTO

    fun setMode(mode: CityMode) {
        prefs.edit().putString(KEY_MODE, if (mode == CityMode.MANUAL) MODE_MANUAL else MODE_AUTO).apply()
    }

    /**
     * Whether the person has ever told this app where they are, by allowing the position or by
     * picking a city.
     *
     * Without this, a fresh install has a city - Cairo - that nobody chose, and a phone in Qena
     * shows Cairo's times with a note under them. A default is not a choice, and the timetable
     * should not be drawn as if it were.
     */
    fun hasChosen(): Boolean =
        com.ramadanplus.prayer.PrayerCityStore(context).explicitChoice()

    fun markChosen() {
        com.ramadanplus.prayer.PrayerCityStore(context).markChosen()
    }

    /** The last position the device gave us, or null when it never has. */
    fun lastFix(): Fix? {
        if (!prefs.contains(KEY_LAT) || !prefs.contains(KEY_LON)) return null
        return Fix(
            latitude = prefs.getString(KEY_LAT, null)?.toDoubleOrNull() ?: return null,
            longitude = prefs.getString(KEY_LON, null)?.toDoubleOrNull() ?: return null,
            atMillis = prefs.getLong(KEY_AT, 0L),
        )
    }

    fun saveFix(fix: Fix) {
        prefs.edit()
            .putString(KEY_LAT, fix.latitude.toString())
            .putString(KEY_LON, fix.longitude.toString())
            .putLong(KEY_AT, fix.atMillis)
            .apply()
    }

    fun clearFix() {
        prefs.edit().remove(KEY_LAT).remove(KEY_LON).remove(KEY_AT).apply()
    }

    private companion object {
        const val KEY_MODE = "city_mode"
        const val KEY_LAT = "fix_lat"
        const val KEY_LON = "fix_lon"
        const val KEY_AT = "fix_at"
        const val MODE_AUTO = "auto"
        const val MODE_MANUAL = "manual"
    }
}

/**
 * The city and the place that one prayer time is computed from, resolved together.
 *
 * The card, the timetable and the adhan alarm used to resolve this for themselves, from two
 * different stores: the alarm read the saved city and the saved coordinates, the screens resolved
 * the city from the last position. A phone could then hold Qena's coordinates in one store and
 * Cairo in the other, and the home card said Fajr 05:09 while the alarm was set for 04:58 - eleven
 * minutes, on the first screen a person opens. So the resolution happens once, here, and every
 * caller takes the same answer.
 */
data class PrayerAnchor(
    val city: PrayerCity,
    val place: PrayerPlace,
    /**
     * Whether anybody has said where the person is. False means only the catalogue default stands,
     * and a default is not an answer: the timetable asks for a place rather than drawing Cairo.
     */
    val settled: Boolean,
)

/**
 * The anchor from the two answers that decide it: where the phone is, and what the person chose.
 *
 * A position in automatic mode wins over the saved city, because that is the person's actual
 * location; a manual pick wins over the position, because a pick is an answer and a fix is only a
 * hint. The same rule as [resolveCity] and [PrayerPlaces.resolve], applied once so the three
 * screens cannot drift apart.
 */
fun resolveAnchor(
    mode: CityMode,
    fix: Fix?,
    savedCity: PrayerCity,
    chosen: Boolean,
): PrayerAnchor {
    // A provider that answers 0,0 has no fix, and treating the Gulf of Guinea as a position would
    // put a timetable on a place nobody stands in. The same test [PrayerPlaces.resolve] applies.
    val usable = fix?.takeIf {
        it.latitude in -90.0..90.0 &&
            it.longitude in -180.0..180.0 &&
            !(it.latitude == 0.0 && it.longitude == 0.0)
    }
    val city = resolveCity(mode, usable, savedCity)
    val place = PrayerPlaces.resolve(
        auto = mode == CityMode.AUTO,
        position = usable?.let { Position(it.latitude, it.longitude) },
        city = city,
    )
    // The rule the alarm has always used: a position, or a saved city that is not the default.
    val settled = usable != null || alarmPlaceSettled(city, chosen)
    return PrayerAnchor(city, place, settled)
}

/**
 * The anchor for this phone right now.
 *
 * Both stores are read the same way here and nowhere else, so the home card, the timetable and the
 * alarm are looking at one answer instead of three readings of two stores.
 */
fun anchorFor(context: Context): PrayerAnchor {
    val cityStore = WorshipCityStore(context)
    val saved = PrayerCityStore(context)
    val fix = cityStore.lastFix()
        ?: if (DeviceLocation.hasPermission(context)) DeviceLocation.lastFix(context) else null
    return resolveAnchor(cityStore.mode(), fix, saved.city(), saved.explicitChoice())
}
