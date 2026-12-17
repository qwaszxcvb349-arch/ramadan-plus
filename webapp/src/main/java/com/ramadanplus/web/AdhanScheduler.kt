package com.ramadanplus.web

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import android.util.Log

/**
 * The adhan, owned by the app rather than by the page.
 *
 * The page has a real adhan - `sounds/adhan_default.mp3` played by an in-page timer - and it fires
 * only while the page is running. An adhan that only rings when the phone is awake and the app is
 * open is not an adhan. The page knows this: `adhanSoundGate()` returns false when
 * `window.RamadanApp.handlesAdhan === true`, with the comment "the bridge owns the adhan, the page
 * does not make a sound". This class is that bridge's other half.
 *
 * The times come from the page itself (`window.state.times`, the five it has already computed for
 * the city it picked), so there is one calculation in the product and not two that can disagree.
 * What this adds is an exact alarm per prayer and a notification that carries the recording, which
 * keeps working when the app is closed.
 */
object AdhanScheduler {

    const val CHANNEL_ID = "adhan"
    const val EXTRA_PRAYER = "prayer"
    private const val TAG = "RamadanPlusAdhan"

    private val PRAYERS = listOf("Fajr", "Dhuhr", "Asr", "Maghrib", "Isha")

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val sound = Uri.parse("android.resource://" + context.packageName + "/" + R.raw.adhan)
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "الأذان", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "صوت الأذان عند دخول وقت الصلاة"
                setSound(sound, attributes)
                enableVibration(true)
            },
        )
    }

    /**
     * Schedules every prayer still to come today.
     *
     * [times] is the page's own map of prayer to hours after midnight, fractional, plus the offset
     * it used. A prayer with no time is skipped rather than guessed: a null in that map means the
     * page could not compute it, and inventing a time would ring at the wrong moment.
     */
    fun scheduleToday(context: Context, times: Map<String, Double>, tomorrowTimes: Map<String, Double> = emptyMap()): Int {
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return 0
        ensureChannel(context)
        var scheduled = 0
        val now = System.currentTimeMillis()
        for ((index, prayer) in PRAYERS.withIndex()) {
            val hours = times[prayer] ?: continue
            var at = startOfToday() + (hours * 3_600_000L).toLong()
            if (at <= now) {
                // Already gone today; tomorrow's copy is what matters for the next ring.
                val tomorrow = tomorrowTimes[prayer] ?: continue
                at = startOfToday() + 86_400_000L + (tomorrow * 3_600_000L).toLong()
            }
            val pending = pendingIntent(context, prayer, index)
            val exact = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarm.canScheduleExactAlarms()) {
                AlarmManager.RTC_WAKEUP
            } else {
                null
            }
            try {
                if (exact != null) {
                    alarm.setExactAndAllowWhileIdle(exact, at, pending)
                } else {
                    // No exact-alarm permission: still scheduled, but Android may move it. Better a
                    // late adhan than none, and the log says which one happened.
                    alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
                }
                scheduled++
            } catch (refused: SecurityException) {
                Log.w(TAG, "the system refused the alarm for " + prayer, refused)
            }
        }
        Log.i(TAG, "scheduled " + scheduled + " adhan alarms")
        return scheduled
    }

    /** One alarm a few seconds out, for the emulator to prove the whole path with the screen off. */
    fun scheduleIn(context: Context, seconds: Int, prayer: String) {
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return
        ensureChannel(context)
        val at = System.currentTimeMillis() + seconds * 1000L
        val pending = pendingIntent(context, prayer, 90)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarm.canScheduleExactAlarms()) {
            alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
        } else {
            alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
        }
        Log.i(TAG, "test adhan scheduled at " + at + " (" + prayer + ")")
    }

    private fun pendingIntent(context: Context, prayer: String, index: Int): PendingIntent {
        val intent = Intent(context, AdhanReceiver::class.java).apply {
            putExtra(EXTRA_PRAYER, prayer)
        }
        return PendingIntent.getBroadcast(
            context,
            1000 + index,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun startOfToday(): Long {
        val calendar = java.util.Calendar.getInstance()
        calendar.set(java.util.Calendar.HOUR_OF_DAY, 0)
        calendar.set(java.util.Calendar.MINUTE, 0)
        calendar.set(java.util.Calendar.SECOND, 0)
        calendar.set(java.util.Calendar.MILLISECOND, 0)
        return calendar.timeInMillis
    }
}
