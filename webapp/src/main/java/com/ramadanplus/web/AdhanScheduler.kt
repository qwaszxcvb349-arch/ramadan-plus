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
 * The times come from the page itself (`window.state.times.at`, the instants it already computed
 * for the city it picked), so there is one calculation in the product and not two that can
 * disagree. What this adds is an exact alarm per prayer and a notification that carries the
 * recording, which keeps working when the app is closed.
 */
object AdhanScheduler {

    const val CHANNEL_ID = "adhan"
    const val EXTRA_PRAYER = "prayer"
    private const val TAG = "RamadanPlusAdhan"

    val PRAYERS = listOf("Fajr", "Dhuhr", "Asr", "Maghrib", "Isha")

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
     * Schedules every instant the page gave that is still to come.
     *
     * [times] is the page's own `state.times.at`: prayer to absolute instant. A null in that map
     * means the page could not compute that prayer, and it is skipped rather than guessed - an
     * invented time rings at the wrong moment, which is worse than a missing one. [tomorrowFajrAt]
     * is the one time the page already computed for tomorrow, so the chain does not break overnight.
     */
    fun schedule(times: Map<String, Long>, tomorrowFajrAt: Long?, context: Context): Int {
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return 0
        ensureChannel(context)
        val now = System.currentTimeMillis()
        var scheduled = 0
        for ((index, prayer) in PRAYERS.withIndex()) {
            val at = times[prayer] ?: continue
            if (at <= now) continue
            if (set(alarm, at, pendingIntent(context, prayer, index), prayer)) scheduled++
        }
        if (tomorrowFajrAt != null && tomorrowFajrAt > now) {
            if (set(alarm, tomorrowFajrAt, pendingIntent(context, "Fajr", PRAYERS.size), "Fajr")) {
                scheduled++
            }
        }
        Log.i(TAG, "scheduled " + scheduled + " adhan alarms: " + times + " tomorrowFajr=" + tomorrowFajrAt)
        return scheduled
    }

    /** One alarm a few seconds out, for the emulator to prove the whole path with the screen off. */
    fun scheduleIn(context: Context, seconds: Int, prayer: String) {
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return
        ensureChannel(context)
        val at = System.currentTimeMillis() + seconds * 1000L
        val pending = pendingIntent(context, prayer, 90)
        if (set(alarm, at, pending, prayer)) {
            Log.i(TAG, "test adhan scheduled at " + at + " (" + prayer + ")")
        }
    }

    private fun set(alarm: AlarmManager, at: Long, pending: PendingIntent, prayer: String): Boolean {
        return try {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarm.canScheduleExactAlarms()) {
                alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
            } else {
                // No exact-alarm permission: still scheduled, but Android may move it. Better a late
                // adhan than none, and the log says which of the two happened.
                alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
                Log.w(TAG, "no exact-alarm permission; " + prayer + " may be delayed")
            }
            true
        } catch (refused: SecurityException) {
            Log.w(TAG, "the system refused the alarm for " + prayer, refused)
            false
        }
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
}
