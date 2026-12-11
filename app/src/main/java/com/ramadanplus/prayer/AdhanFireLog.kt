package com.ramadanplus.prayer

import android.content.Context
import com.ramadanplus.core.prayer.PrayerName

/**
 * When the last adhan alarm actually arrived, and when it was meant to.
 *
 * The two numbers are the only way to answer "did it ring on time" from inside the app: the alarm's
 * delivery is otherwise invisible, and a person reporting a late adhan leaves nothing behind to look
 * at. The receiver writes them, the prayer screen can show them, and the device check reads them.
 *
 * Two longs in the app's own preferences: no account, no network, nothing to sync.
 */
object AdhanFireLog {

    private const val PREFS = "adhan_fire_log"
    private const val KEY_NAME = "name"
    private const val KEY_SCHEDULED = "scheduled_at"
    private const val KEY_FIRED = "fired_at"

    /** One alarm delivery: the prayer, the moment it was set for, and the moment it arrived. */
    data class Fired(val name: PrayerName?, val scheduledAt: Long, val firedAt: Long) {
        /** How late the alarm was, in milliseconds. Negative means it arrived early. */
        val lateBy: Long get() = firedAt - scheduledAt
    }

    fun record(context: Context, name: PrayerName, scheduledAt: Long, firedAt: Long) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_NAME, name.name)
            .putLong(KEY_SCHEDULED, scheduledAt)
            .putLong(KEY_FIRED, firedAt)
            .apply()
    }

    /** The last delivery, or null when no alarm has arrived on this install. */
    fun last(context: Context): Fired? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val firedAt = prefs.getLong(KEY_FIRED, 0L)
        if (firedAt == 0L) return null
        return Fired(
            name = PrayerNames.fromKey(prefs.getString(KEY_NAME, null)),
            scheduledAt = prefs.getLong(KEY_SCHEDULED, 0L),
            firedAt = firedAt,
        )
    }

    /** Forgets the last delivery. Used by the device check so it reads its own alarm, not an older one. */
    fun clear(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    }
}
