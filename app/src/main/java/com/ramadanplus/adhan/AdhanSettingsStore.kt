package com.ramadanplus.adhan

import android.content.Context
import android.content.SharedPreferences

/**
 * The four calls the settings need from storage.
 *
 * An interface rather than [SharedPreferences] directly, so the migration and mirroring rules below
 * can be tested on the JVM with a map instead of a device.
 */
interface KeyValuePrefs {
    fun getString(key: String): String?
    fun putString(key: String, value: String)
    fun getBoolean(key: String): Boolean?
    fun putBoolean(key: String, value: Boolean)
}

class SharedPreferencesKeys(private val prefs: SharedPreferences) : KeyValuePrefs {

    override fun getString(key: String): String? = prefs.getString(key, null)

    override fun putString(key: String, value: String) {
        prefs.edit().putString(key, value).apply()
    }

    /** Null when the key was never written, which is what the migration rule turns on. */
    override fun getBoolean(key: String): Boolean? =
        if (prefs.contains(key)) prefs.getBoolean(key, false) else null

    override fun putBoolean(key: String, value: Boolean) {
        prefs.edit().putBoolean(key, value).apply()
    }
}

/**
 * Where the adhan settings live.
 *
 * Two files on purpose. The per-prayer choices are ours, in `adhan_settings`. The master switch is
 * also mirrored into the `prayer` file under the key the engine already reads, so the existing
 * scheduler keeps working unchanged and there is exactly one master switch in the app, not two that
 * can disagree. [KEY_MASTER] must stay equal to the key in `PrayerCityStore`; a test pins it.
 */
class AdhanSettingsStore(
    private val own: KeyValuePrefs,
    private val prayer: KeyValuePrefs,
) {

    constructor(context: Context) : this(
        SharedPreferencesKeys(
            context.applicationContext.getSharedPreferences(OWN_FILE, Context.MODE_PRIVATE),
        ),
        SharedPreferencesKeys(
            context.applicationContext.getSharedPreferences(PRAYER_FILE, Context.MODE_PRIVATE),
        ),
    )

    fun load(): AdhanSettings = AdhanSettings.decode(
        stored = own.getString(KEY_SETTINGS),
        legacyMasterEnabled = prayer.getBoolean(KEY_MASTER),
    )

    fun save(settings: AdhanSettings) {
        own.putString(KEY_SETTINGS, settings.encode())
        prayer.putBoolean(KEY_MASTER, settings.masterEnabled)
    }

    /**
     * Which sound plays. One choice for the whole app: the prayer notification and the in-app player
     * both read it from here, so they cannot end up playing different things.
     */
    fun loadSound(): AdhanSound = AdhanSound.decode(own.getString(KEY_SOUND))

    fun saveSound(sound: AdhanSound) {
        own.putString(KEY_SOUND, sound.encode())
    }

    companion object {
        const val OWN_FILE = "adhan_settings"
        const val PRAYER_FILE = "prayer"
        const val KEY_SETTINGS = "settings_v1"
        const val KEY_SOUND = "sound_v1"

        /** Read by `AdhanScheduler` through `PrayerCityStore`. Keep the two in step. */
        const val KEY_MASTER = "adhan_enabled"
    }
}
