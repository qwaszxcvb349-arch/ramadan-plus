package com.ramadanplus.prayer

import android.content.Context
import com.ramadanplus.core.prayer.AsrMadhab
import com.ramadanplus.core.prayer.CalculationConvention
import com.ramadanplus.core.prayer.HighLatitudePolicy
import com.ramadanplus.core.prayer.PrayerSettings

/**
 * The three choices about how the times are worked out, kept on the phone.
 *
 * They live in the same preferences file as the city, because the adhan scheduler already reads the
 * city from here and the alarm has to ring for the same Asr the screen shows: two stores for one
 * timetable is how the card and the alarm end up naming different times.
 */
class PrayerSettingsStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("prayer", Context.MODE_PRIVATE)

    fun load(): PrayerSettings = PrayerSettingsCodec.decode(prefs.getString(KEY_SETTINGS, null))

    fun save(settings: PrayerSettings) {
        prefs.edit().putString(KEY_SETTINGS, PrayerSettingsCodec.encode(settings)).apply()
    }

    private companion object {
        const val KEY_SETTINGS = "calculation_settings"
    }
}

/**
 * How the three choices are written down.
 *
 * One line, three names, in a fixed order. A value the app does not recognise - an older build, a
 * name that was renamed - falls back to the shipped default for that field alone instead of losing
 * the other two, so a person who chose the Hanafi Asr keeps it when a later version adds a
 * convention.
 */
object PrayerSettingsCodec {

    fun encode(settings: PrayerSettings): String = listOf(
        settings.convention.name,
        settings.madhab.name,
        settings.highLatitude.name,
    ).joinToString(SEPARATOR)

    fun decode(raw: String?): PrayerSettings {
        if (raw.isNullOrBlank()) return PrayerSettings.DEFAULT
        val parts = raw.split(SEPARATOR)
        val default = PrayerSettings.DEFAULT
        val convention = parts.getOrNull(0)
            ?.let { name -> CalculationConvention.entries.firstOrNull { it.name == name } }
            ?: default.convention
        val madhab = parts.getOrNull(1)
            ?.let { name -> AsrMadhab.entries.firstOrNull { it.name == name } }
            ?: default.madhab
        val highLatitude = parts.getOrNull(2)
            ?.let { name -> HighLatitudePolicy.entries.firstOrNull { it.name == name } }
            ?: default.highLatitude
        return PrayerSettings(convention, madhab, highLatitude)
    }

    private const val SEPARATOR = "|"
}
