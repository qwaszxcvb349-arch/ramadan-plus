package com.ramadanplus.prayer

import com.ramadanplus.core.prayer.PrayerName

/**
 * A place the app can compute prayer times for.
 *
 * Coordinates are city-centre values taken from the English Wikipedia summary endpoint for each
 * city (the `coordinates` field), recorded on 2026-12-11. They are good to about a kilometre, which
 * moves a prayer time by a few seconds - well inside the minute the times are shown in. No
 * geocoding service is called at runtime and nothing here needs a network.
 */
data class PrayerCity(
    val id: String,
    val nameAr: String,
    val latitude: Double,
    val longitude: Double,
)

object PrayerCities {

    val all: List<PrayerCity> = listOf(
        PrayerCity("cairo", "القاهرة", 30.0444, 31.2358),
        PrayerCity("alexandria", "الإسكندرية", 31.1975, 29.8925),
        PrayerCity("giza", "الجيزة", 29.9870, 31.2118),
        PrayerCity("qena", "قنا", 26.1667, 32.7167),
        PrayerCity("aswan", "أسوان", 24.0889, 32.8997),
        PrayerCity("luxor", "الأقصر", 25.6967, 32.6444),
        PrayerCity("mansoura", "المنصورة", 31.0500, 31.3833),
        PrayerCity("tanta", "طنطا", 30.7833, 31.0000),
        PrayerCity("port_said", "بورسعيد", 31.2625, 32.3061),
        PrayerCity("suez", "السويس", 29.9667, 32.5500),
        PrayerCity("asyut", "أسيوط", 27.1833, 31.1667),
        PrayerCity("sohag", "سوهاج", 26.5576, 31.6969),
        PrayerCity("hurghada", "الغردقة", 27.2578, 33.8117),
        PrayerCity("damietta", "دمياط", 31.4167, 31.8214),
        PrayerCity("zagazig", "الزقازيق", 30.5667, 31.5000),
        PrayerCity("ismailia", "الإسماعيلية", 30.5833, 32.2667),
    )

    val default: PrayerCity = byId("cairo")

    fun byId(id: String?): PrayerCity = all.firstOrNull { it.id == id } ?: all.first()
}

/** Which city the person chose. Kept on the device; the app works offline from it. */
class PrayerCityStore(context: android.content.Context) {

    private val prefs = context.applicationContext.getSharedPreferences("prayer", android.content.Context.MODE_PRIVATE)

    fun city(): PrayerCity = PrayerCities.byId(prefs.getString(KEY_CITY, null))

    fun save(city: PrayerCity) {
        prefs.edit().putString(KEY_CITY, city.id).apply()
    }

    /** Whether the adhan should sound. On until the person turns it off, and the screen says so. */
    fun adhanEnabled(): Boolean = prefs.getBoolean(KEY_ADHAN, true)

    fun setAdhanEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ADHAN, enabled).apply()
    }

    private companion object {
        const val KEY_CITY = "city_id"
        const val KEY_ADHAN = "adhan_enabled"
    }
}

/** The Arabic name of each prayer, for the screen and the notification. */
object PrayerNames {
    fun arabic(name: PrayerName): String = when (name) {
        PrayerName.FAJR -> "الفجر"
        PrayerName.SUNRISE -> "الشروق"
        PrayerName.DHUHR -> "الظهر"
        PrayerName.ASR -> "العصر"
        PrayerName.MAGHRIB -> "المغرب"
        PrayerName.ISHA -> "العشاء"
    }

    fun fromKey(key: String?): PrayerName? = PrayerName.entries.firstOrNull { it.name == key }
}
