package com.ramadanplus.ui.worship

import android.content.Context
import com.ramadanplus.prayer.PrayerCity
import com.ramadanplus.prayer.PrayerCities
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
