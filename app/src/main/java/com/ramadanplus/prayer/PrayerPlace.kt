package com.ramadanplus.prayer

/**
 * The coordinates the timetable is actually computed from, and the words that say which they are.
 *
 * The app used to compute from the nearest governorate capital. That is a good answer for a list of
 * cities and a poor one for a person: Dendera is a few kilometres from Qena's centre, and a coast or
 * a valley can put someone a whole degree away from the capital they are nearest to. The device
 * already knows where it is, so the times are computed from that, and the screen says «موقعك» so the
 * person can see the timetable is theirs and not a governorate's.
 */
data class PrayerPlace(
    val labelAr: String,
    val latitude: Double,
    val longitude: Double,
    /** True when these are the phone's own coordinates rather than a chosen city. */
    val fromDevice: Boolean,
)

/** A position, without any Android type, so the choice can be tested on the JVM. */
data class Position(val latitude: Double, val longitude: Double)

object PrayerPlaces {

    const val FROM_DEVICE_LABEL = "موقعك"

    /**
     * The place to compute from: the phone's own position when the screen is set to automatic and a
     * position exists, the chosen city otherwise.
     *
     * A fix is trusted only when it is a real coordinate: latitude within ±90 and longitude within
     * ±180, and not the null island. A provider that answers 0,0 is a provider that has no fix, and
     * computing a timetable for the Gulf of Guinea would be worse than using the saved city.
     */
    fun resolve(auto: Boolean, position: Position?, city: PrayerCity): PrayerPlace {
        val fix = position?.takeIf { it.isUsable() }
        return if (auto && fix != null) {
            PrayerPlace(
                labelAr = FROM_DEVICE_LABEL,
                latitude = fix.latitude,
                longitude = fix.longitude,
                fromDevice = true,
            )
        } else {
            PrayerPlace(city.nameAr, city.latitude, city.longitude, fromDevice = false)
        }
    }

    private fun Position.isUsable(): Boolean =
        latitude in -90.0..90.0 &&
            longitude in -180.0..180.0 &&
            !(latitude == 0.0 && longitude == 0.0)
}
