package com.ramadanplus.web

import android.content.Context

/**
 * The last times the page computed, kept on the phone.
 *
 * Only so a reboot can put the alarms back without the page running. It is a copy of what the page
 * said, never a second calculation: if the page changes its city, the next open overwrites this.
 * The values are absolute instants, because a clock time without a day is exactly the kind of thing
 * that rings at the wrong moment after a reboot the next morning.
 */
object AdhanTimesStore {

    private const val PREFS = "adhan_times"
    private const val TOMORROW_FAJR = "__tomorrow_fajr"

    fun save(context: Context, times: Map<String, Long>, tomorrowFajrAt: Long?) {
        val editor = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear()
        times.forEach { (prayer, at) -> editor.putLong(prayer, at) }
        if (tomorrowFajrAt != null) editor.putLong(TOMORROW_FAJR, tomorrowFajrAt)
        editor.apply()
    }

    fun load(context: Context): Pair<Map<String, Long>, Long?> {
        val all = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).all
        val times = LinkedHashMap<String, Long>()
        var tomorrowFajr: Long? = null
        all.forEach { (key, value) ->
            val at = (value as? Long) ?: return@forEach
            if (key == TOMORROW_FAJR) tomorrowFajr = at else times[key] = at
        }
        return times to tomorrowFajr
    }
}
