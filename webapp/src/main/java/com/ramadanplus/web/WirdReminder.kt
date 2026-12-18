package com.ramadanplus.web

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.util.Log
import org.json.JSONObject
import java.util.Calendar

/**
 * The daily wird reminder: a page count and a clock time, ringing whether or not the app is open.
 *
 * It is the adhan's engine with the adhan's discipline - an exact alarm, a notification that does
 * not need the page, and a re-arm on every fire and on boot - because the failure the adhan taught
 * is the same one here: a reminder that only exists while the app is running is not a reminder. The
 * sound is the phone's own notification tone, deliberately not the adhan recording.
 *
 * The page owns the number: it passes "21:30" and 20, and this stores and rings them. Nothing here
 * computes a reading plan.
 */
object WirdReminder {

    const val CHANNEL_ID = "wird"
    private const val TAG = "RamadanPlusWird"
    private const val PREFS = "wird_reminder"
    private const val EXTRA_ALARM = "wird"

    fun plan(context: Context): JSONObject? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val hhmm = prefs.getString("hhmm", null) ?: return null
        return JSONObject().put("hhmm", hhmm).put("pages", prefs.getInt("pages", 0))
    }

    fun json(context: Context): String = plan(context)?.toString() ?: "null"

    /** Stores the plan and puts the next ring in the system's alarm clock. */
    fun set(context: Context, hhmm: String, pages: Int): Boolean {
        val at = nextAt(hhmm) ?: return false
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("hhmm", hhmm)
            .putInt("pages", pages)
            .apply()
        ensureChannel(context)
        val placed = place(context, at)
        Log.i(TAG, "wird reminder at " + hhmm + " (" + pages + " pages), next ring " + at + " placed=" + placed)
        return placed
    }

    fun clear(context: Context): Boolean {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
        val alarm = context.getSystemService(AlarmManager::class.java)
        alarm?.cancel(pending(context))
        Log.i(TAG, "wird reminder cleared")
        return true
    }

    /** After a fire or a reboot: the same plan, the next day's ring. */
    fun rearm(context: Context): Boolean {
        val saved = plan(context) ?: return false
        val at = nextAt(saved.optString("hhmm")) ?: return false
        ensureChannel(context)
        return place(context, at)
    }

    /** One ring a few seconds out, for the emulator to prove the path with the screen off. */
    fun scheduleIn(context: Context, seconds: Int, pages: Int): Boolean {
        ensureChannel(context)
        val at = System.currentTimeMillis() + seconds * 1000L
        val placed = place(context, at)
        Log.i(TAG, "test wird reminder in " + seconds + "s (" + pages + " pages) placed=" + placed)
        return placed
    }

    private fun place(context: Context, at: Long): Boolean {
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return false
        return try {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarm.canScheduleExactAlarms()) {
                alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending(context))
            } else {
                alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending(context))
                Log.w(TAG, "no exact-alarm permission; the wird reminder may be late")
            }
            true
        } catch (refused: SecurityException) {
            Log.w(TAG, "the system refused the wird alarm", refused)
            false
        }
    }

    private fun pending(context: Context): PendingIntent {
        val intent = Intent(context, WirdReceiver::class.java).putExtra(EXTRA_ALARM, true)
        return PendingIntent.getBroadcast(
            context,
            4200,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /** The next time this clock reads hh:mm, today or tomorrow. */
    fun nextAt(hhmm: String): Long? {
        val parts = hhmm.trim().split(":")
        if (parts.size != 2) return null
        val hour = parts[0].toIntOrNull() ?: return null
        val minute = parts[1].toIntOrNull() ?: return null
        if (hour !in 0..23 || minute !in 0..59) return null
        val now = Calendar.getInstance()
        val at = (now.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= now.timeInMillis) add(Calendar.DAY_OF_YEAR, 1)
        }
        return at.timeInMillis
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        // The phone's own notification tone, not the adhan: a reminder to read should not sound
        // like a call to prayer.
        val sound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "منبه الورد", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "تنبيه يومي بورد القرآن"
                setSound(sound, attributes)
                enableVibration(true)
            },
        )
    }
}
