package com.ramadanplus.prayer

import com.ramadanplus.core.prayer.PrayerName

/**
 * A place the app can compute prayer times for.
 *
 * One entry per Egyptian governorate capital, twenty-seven in all, because that is the finest
 * division the country has and every one of them is somebody's home. The list is the manual
 * override; the screen normally takes the city from the device's own position (see
 * ui/worship/CityLocation.kt) and lands on the nearest of these.
 *
 * Coordinates are city-centre values from the English Wikipedia article for each city (its
 * `coordinates` field), checked on 2026-12-11 against OpenStreetMap's point for the same city; the
 * two agreed within 3 km everywhere except where noted, and where Wikipedia carries no city
 * coordinate the OpenStreetMap point is used and the entry says so. They are good to about a
 * kilometre, which moves a prayer time by a few seconds - well inside the minute the times are
 * shown in. No geocoding service is called at runtime and nothing here needs a network.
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
        PrayerCity("damanhur", "دمنهور", 31.0361, 30.4694),
        PrayerCity("beni_suef", "بني سويف", 29.0667, 31.0833),
        PrayerCity("faiyum", "الفيوم", 29.3084, 30.8441),
        PrayerCity("kafr_el_sheikh", "كفر الشيخ", 31.1117, 30.9458),
        // OpenStreetMap's city point: the Wikipedia article for the city carries no coordinate.
        PrayerCity("marsa_matruh", "مرسى مطروح", 31.3529, 27.2395),
        PrayerCity("minya", "المنيا", 28.1194, 30.7444),
        PrayerCity("shebin_el_kom", "شبين الكوم", 30.5586, 31.0100),
        PrayerCity("kharga", "الخارجة", 25.4383, 30.5583),
        PrayerCity("arish", "العريش", 31.1321, 33.8034),
        // OpenStreetMap's city point: the Wikipedia search returns the university, not the city.
        PrayerCity("benha", "بنها", 30.4625, 31.1841),
        PrayerCity("sharm_el_sheikh", "شرم الشيخ", 27.9150, 34.3275),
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

    /** True once the person has answered where they are: allowed the position, or picked a city. */
    fun explicitChoice(): Boolean = prefs.getBoolean(KEY_CHOSEN, false)

    fun markChosen() {
        prefs.edit().putBoolean(KEY_CHOSEN, true).apply()
    }

    /**
     * The exact place the timetable was last computed for, when it came from the phone's position.
     *
     * Kept beside the city because the alarm scheduler runs with no screen and no fix of its own: it
     * has to ring at the same minute the screen showed, so it reads the coordinates the screen used.
     */
    fun place(): PrayerPlace? {
        val lat = prefs.getFloat(KEY_PLACE_LAT, Float.NaN)
        val lon = prefs.getFloat(KEY_PLACE_LON, Float.NaN)
        if (lat.isNaN() || lon.isNaN()) return null
        val label = prefs.getString(KEY_PLACE_LABEL, null) ?: PrayerPlaces.FROM_DEVICE_LABEL
        return PrayerPlace(label, lat.toDouble(), lon.toDouble(), fromDevice = true)
    }

    fun savePlace(place: PrayerPlace?) {
        prefs.edit().apply {
            if (place == null || !place.fromDevice) {
                remove(KEY_PLACE_LAT)
                remove(KEY_PLACE_LON)
                remove(KEY_PLACE_LABEL)
            } else {
                putFloat(KEY_PLACE_LAT, place.latitude.toFloat())
                putFloat(KEY_PLACE_LON, place.longitude.toFloat())
                putString(KEY_PLACE_LABEL, place.labelAr)
            }
        }.apply()
    }

    /** Whether the adhan should sound. On until the person turns it off, and the screen says so. */
    fun adhanEnabled(): Boolean = prefs.getBoolean(KEY_ADHAN, true)

    fun setAdhanEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ADHAN, enabled).apply()
    }

    private companion object {
        const val KEY_CITY = "city_id"
        const val KEY_PLACE_LAT = "place_lat"
        const val KEY_PLACE_LON = "place_lon"
        const val KEY_PLACE_LABEL = "place_label"
        const val KEY_ADHAN = "adhan_enabled"
        const val KEY_CHOSEN = "place_chosen"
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

/**
 * Whether the place is settled enough to arm an alarm on.
 *
 * The default city is Cairo, and an alarm computed for Cairo rings at the wrong minute for anyone
 * standing somewhere else - up to eleven minutes wrong between Cairo and Qena. So the alarm waits
 * for an answer: a position the person allowed, or a city they picked.
 *
 * A city that is not the default counts as an answer even without the flag, because that is what an
 * install from before the flag existed looks like, and stopping the adhan for those people to make a
 * new rule tidy would be a worse defect than the one being fixed.
 */
fun alarmPlaceSettled(city: PrayerCity, explicitChoice: Boolean): Boolean =
    explicitChoice || city.id != PrayerCities.default.id
