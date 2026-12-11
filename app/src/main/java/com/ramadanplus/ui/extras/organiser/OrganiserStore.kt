package com.ramadanplus.ui.extras.organiser

import android.content.Context
import java.util.Calendar
import java.util.TimeZone

/**
 * Today's ticks, the days that were finished, and which day it is.
 *
 * On the device only: the organiser is the person's own day, and a checklist that needed a login
 * would not be there on the morning it is needed. The stored form is [RamadanOrganiser]'s, so a
 * day that rolls over is dropped in one place rather than in every screen.
 */
class OrganiserStore(
    context: Context,
    private val calendar: () -> Calendar = { Calendar.getInstance() },
) {

    private val prefs = context.applicationContext
        .getSharedPreferences("ramadan_organiser", Context.MODE_PRIVATE)

    fun timeZone(): TimeZone = calendar().timeZone

    fun todayKey(): String = RamadanOrganiser.dayKey(calendar().timeInMillis, timeZone())

    fun loadDay(): OrganiserDay = RamadanOrganiser.forDay(todayKey(), RamadanOrganiser.decode(prefs.getString(KEY_DAY, null)))

    fun saveDay(day: OrganiserDay) {
        prefs.edit().putString(KEY_DAY, RamadanOrganiser.encode(day)).apply()
        if (RamadanOrganiser.isComplete(day)) {
            val days = RamadanOrganiser.decodeCompleteDays(prefs.getString(KEY_COMPLETE, null)) + day.dateKey
            prefs.edit().putString(KEY_COMPLETE, RamadanOrganiser.encodeCompleteDays(days)).apply()
        }
    }

    fun completeDays(): Set<String> = RamadanOrganiser.decodeCompleteDays(prefs.getString(KEY_COMPLETE, null))

    fun streak(): Int = RamadanOrganiser.streakDays(completeDays(), todayKey(), timeZone())

    private companion object {
        const val KEY_DAY = "day"
        const val KEY_COMPLETE = "complete_days"
    }
}
