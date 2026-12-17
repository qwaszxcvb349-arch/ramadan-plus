package com.ramadanplus.web

import android.content.Context

/**
 * The last times the page computed, kept on the phone.
 *
 * Only so a reboot can put the alarms back without the page running. It is a copy of what the page
 * said, never a second calculation: if the page changes its city, the next open overwrites this.
 */
object AdhanTimesStore {

    private const val PREFS = "adhan_times"

    fun save(context: Context, times: Map<String, Double>) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val editor = prefs.edit()
        times.forEach { (prayer, hours) -> editor.putString(prayer, hours.toString()) }
        editor.apply()
    }

    fun today(context: Context): Map<String, Double> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return prefs.all.mapNotNull { (key, value) ->
            val hours = (value as? String)?.toDoubleOrNull() ?: return@mapNotNull null
            key to hours
        }.toMap()
    }
}
