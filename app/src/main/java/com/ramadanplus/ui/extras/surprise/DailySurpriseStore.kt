package com.ramadanplus.ui.extras.surprise

import android.content.Context

/**
 * Which days the surprise was opened on.
 *
 * On the device: the surprise is one a day per person, and the app has to know that on a phone
 * that never signed in. The set is stored with [DailySurprise]'s own format.
 */
class DailySurpriseStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("daily_surprise", Context.MODE_PRIVATE)

    fun openedDays(): Set<String> = DailySurprise.decodeOpenedDays(prefs.getString(KEY_OPENED, null))

    fun openedToday(todayKey: String): Boolean = todayKey in openedDays()

    fun markOpened(todayKey: String) {
        val days = openedDays() + todayKey
        prefs.edit().putString(KEY_OPENED, DailySurprise.encodeOpenedDays(days)).apply()
    }

    fun streak(todayKey: String): Int = DailySurprise.openedStreak(openedDays(), todayKey)

    private companion object {
        const val KEY_OPENED = "opened_days"
    }
}
