package com.ramadanplus.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import com.ramadanplus.MainActivity
import com.ramadanplus.prayer.ReminderReceiver

/**
 * Puts a reminder in the system's alarm clock, one alarm per kind.
 *
 * One request code per kind is the whole trick behind "changing a time reschedules rather than
 * adding a second alarm": the same request code replaces the pending intent, so a person who moves
 * the suhoor reminder from 60 to 30 minutes before Fajr ends up with one alarm at the new time, not
 * two alarms that both fire.
 *
 * `setAlarmClock` rather than `setExactAndAllowWhileIdle` for the same reason the adhan uses it: the
 * system grants a background-start exemption for alarms the person can see in their clock app, and a
 * reminder Android refuses to deliver at Fajr is the bug this app exists to avoid.
 */
object ReminderScheduler {

    private const val TAG = "RamadanReminders"

    /** A stable request code per kind, so the same kind always replaces its own alarm. */
    fun requestCode(kind: NotificationKind): Int = 5_100 + kind.ordinal

    fun scheduleAt(context: Context, kind: NotificationKind, fireAtMillis: Long) {
        val manager = context.getSystemService(AlarmManager::class.java) ?: return
        val fire = PendingIntent.getBroadcast(
            context,
            requestCode(kind),
            Intent(context, ReminderReceiver::class.java).putExtra(ReminderReceiver.EXTRA_KIND, kind.key),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val show = PendingIntent.getActivity(
            context,
            requestCode(kind),
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        try {
            manager.setAlarmClock(AlarmManager.AlarmClockInfo(fireAtMillis, show), fire)
            Log.i(TAG, "scheduled ${kind.key} for $fireAtMillis")
        } catch (denied: SecurityException) {
            // Without the exact-alarm permission the app cannot promise the minute; the screen says so.
            Log.w(TAG, "could not schedule ${kind.key}: ${denied.message}")
        }
    }

    /** Takes the kind's alarm away, for a switch that was turned off. */
    fun cancel(context: Context, kind: NotificationKind) {
        val manager = context.getSystemService(AlarmManager::class.java) ?: return
        val fire = PendingIntent.getBroadcast(
            context,
            requestCode(kind),
            Intent(context, ReminderReceiver::class.java).putExtra(ReminderReceiver.EXTRA_KIND, kind.key),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        manager.cancel(fire)
        fire.cancel()
        Log.i(TAG, "cancelled ${kind.key}")
    }
}
