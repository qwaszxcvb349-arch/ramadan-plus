package com.ramadanplus.adhan

import com.ramadanplus.core.prayer.PrayerName

/**
 * What happens when a prayer time arrives.
 *
 * [RING] posts the adhan notification with the phone's own alarm sound, [NOTIFY] posts the same
 * notification silently, and [OFF] does nothing: the alarm for that prayer is not set at all.
 */
enum class AdhanChoice(val token: String) {
    RING("ring"),
    NOTIFY("notify"),
    OFF("off"),
    ;

    companion object {
        fun fromToken(token: String?): AdhanChoice? = entries.firstOrNull { it.token == token }
    }
}

/**
 * The five prayers that are called.
 *
 * Sunrise is in the timetable the prayer screen shows, but there is no adhan for it, so it is not a
 * setting and it can never ring however the stored settings are edited.
 */
object AdhanPrayers {
    val all: List<PrayerName> = listOf(
        PrayerName.FAJR,
        PrayerName.DHUHR,
        PrayerName.ASR,
        PrayerName.MAGHRIB,
        PrayerName.ISHA,
    )

    fun hasAdhan(name: PrayerName): Boolean = all.any { it == name }
}

/**
 * The adhan settings: one master switch and one choice per prayer.
 *
 * Deliberately pure Kotlin, so the rules can be tested without a device. [choiceFor] is the single
 * place that folds the master switch and the sunrise rule together, and it is what the scheduler and
 * the notifier should ask. [encode] keeps the per-prayer choices exactly as the person left them, so
 * turning the master switch off and on again does not wipe them.
 */
data class AdhanSettings(
    val masterEnabled: Boolean,
    val choices: Map<PrayerName, AdhanChoice>,
) {

    /** What actually happens at [name] right now, master switch and sunrise rule applied. */
    fun choiceFor(name: PrayerName): AdhanChoice {
        if (!masterEnabled) return AdhanChoice.OFF
        if (!AdhanPrayers.hasAdhan(name)) return AdhanChoice.OFF
        return storedChoice(name)
    }

    /** The choice as it is kept, before the master switch is applied. */
    fun storedChoice(name: PrayerName): AdhanChoice = choices[name] ?: AdhanChoice.RING

    fun rings(name: PrayerName): Boolean = choiceFor(name) == AdhanChoice.RING

    fun notifies(name: PrayerName): Boolean = choiceFor(name) != AdhanChoice.OFF

    /** Whether any prayer at all will make a sound. The alarm chain is pointless without one. */
    val ringsAnyPrayer: Boolean get() = AdhanPrayers.all.any { rings(it) }

    val notifiesAnyPrayer: Boolean get() = AdhanPrayers.all.any { notifies(it) }

    fun withChoice(name: PrayerName, choice: AdhanChoice): AdhanSettings =
        copy(choices = choices + (name to choice))

    fun withMaster(enabled: Boolean): AdhanSettings = copy(masterEnabled = enabled)

    fun encode(): String = buildString {
        append(VERSION)
        append(';').append(KEY_MASTER).append('=').append(if (masterEnabled) "1" else "0")
        for (prayer in AdhanPrayers.all) {
            append(';').append(prayer.name.lowercase()).append('=').append(storedChoice(prayer).token)
        }
    }

    companion object {
        const val VERSION = "v1"
        private const val KEY_MASTER = "master"

        fun default(masterEnabled: Boolean = true): AdhanSettings =
            AdhanSettings(masterEnabled, AdhanPrayers.all.associateWith { AdhanChoice.RING })

        /**
         * Reads what was stored, tolerating anything.
         *
         * A missing or unreadable setting is not an error to show the person: it falls back to the
         * default. [legacyMasterEnabled] is the older single on/off switch from the prayer screen,
         * used only when nothing has been saved here yet, so an upgrade does not silently turn the
         * adhan back on for someone who had turned it off.
         */
        fun decode(stored: String?, legacyMasterEnabled: Boolean?): AdhanSettings {
            val fallbackMaster = legacyMasterEnabled ?: true
            if (stored.isNullOrBlank()) return default(fallbackMaster)
            var master: Boolean? = null
            val choices = AdhanPrayers.all.associateWith { AdhanChoice.RING }.toMutableMap()
            for (part in stored.split(';')) {
                val entry = part.trim()
                val equals = entry.indexOf('=')
                if (equals <= 0) continue
                val key = entry.substring(0, equals).trim().lowercase()
                val value = entry.substring(equals + 1).trim().lowercase()
                if (key == KEY_MASTER) {
                    master = parseBoolean(value) ?: master
                    continue
                }
                val prayer = AdhanPrayers.all.firstOrNull { it.name.lowercase() == key } ?: continue
                val choice = AdhanChoice.fromToken(value) ?: continue
                choices[prayer] = choice
            }
            return AdhanSettings(master ?: fallbackMaster, choices)
        }

        private fun parseBoolean(value: String): Boolean? = when (value) {
            "1", "true", "on" -> true
            "0", "false", "off" -> false
            else -> null
        }
    }
}
