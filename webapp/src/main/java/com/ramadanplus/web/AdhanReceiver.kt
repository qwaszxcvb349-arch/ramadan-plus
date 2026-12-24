package com.ramadanplus.web

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build

/**
 * The alarm ringing. It posts on the adhan channel, which carries the recording, so the sound comes
 * from the notification and not from a page that may not even be running.
 *
 * It also re-arms the window on the way out. That is what makes the adhan self-sustaining: every
 * ring tops the next seven days back up, so nothing depends on the app being opened.
 */
class AdhanReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val prayer = intent.getStringExtra(AdhanScheduler.EXTRA_PRAYER) ?: return
        AdhanScheduler.ensureChannel(context)
        AdhanVoice.ensureChannel(context)
        val posted = post(context, prayer)
        val rearmed = AdhanEngine.rearm(context)
        // What actually happened, not what was attempted: when the notification permission is missing
        // the sound comes from the service instead, and a line that says "posted" either way is the
        // line that makes the next measurement believe a notification exists.
        val how = if (posted) "posted" else "played from the app, no notification"
        android.util.Log.i("RamadanPlusAdhan", "adhan for " + prayer + " " + how + "; rearmed=" + rearmed)
    }

    /** True when a notification was posted, false when the app played it itself. */
    private fun post(context: Context, prayer: String): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            // The channel cannot ring without the permission, and this used to be the end of it: the
            // adhan became a log line. It plays from the app itself instead, so a refused
            // notification switch costs the notification and not the prayer.
            android.util.Log.w("RamadanPlusAdhan", "adhan for " + prayer + " has no notification permission; playing it from the app")
            val play = Intent(context, AdhanSoundService::class.java).apply {
                action = AdhanSoundService.ACTION_PLAY
                putExtra(AdhanSoundService.EXTRA_PRAYER, prayer)
            }
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) context.startForegroundService(play) else context.startService(play)
            } catch (refused: Exception) {
                android.util.Log.w("RamadanPlusAdhan", "the adhan service could not start: " + refused.message)
            }
            return false
        }
        val open = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val content = PendingIntent.getActivity(
            context,
            3000,
            open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            // The chosen recording has its own channel, because a channel's sound is fixed when it
            // is created - and the choice is per prayer, so the channel is asked for by prayer. A
            // prayer the person made silent lands on the silent channel: it shows, and says nothing.
            Notification.Builder(context, AdhanVoice.channelFor(context, prayer))
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(context).setPriority(Notification.PRIORITY_HIGH)
        }
        // A late adhan is worse than a named one: when the phone will not give exact alarms, the
        // notification says so instead of arriving quietly and looking on time.
        val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            (context.getSystemService(android.app.AlarmManager::class.java)?.canScheduleExactAlarms() ?: false)
        val body = if (exact) "رمضان بلس — الأذان" else "رمضان بلس — المنبهات الدقيقة مقفولة، الأذان ممكن يتأخر"
        android.util.Log.i(
            "RamadanPlusAdhan",
            "adhan for " + prayer + " rings on " + AdhanVoice.channelFor(context, prayer) +
                " (choice=" + AdhanVoice.choiceFor(context, prayer) + ")",
        )
        val id = 3000 + prayer.hashCode()
        val notification = builder
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(if (prayer == "Test") "تجربة الأذان" else "حان وقت " + arabicPrayer(prayer))
            .setContentText(body)
            .setContentIntent(content)
            .setAutoCancel(true)
            // The adhan plays from the channel, and the channel plays for as long as this
            // notification is there: «إيقاف» takes it away, which is what stops it.
            .addAction(Reminders.stopAction(context, id))
            .build()
        (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
            .notify(id, notification)
        return true
    }

    private fun arabicPrayer(prayer: String): String = when (prayer) {
        "Fajr" -> "الفجر"
        "Dhuhr" -> "الظهر"
        "Asr" -> "العصر"
        "Maghrib" -> "المغرب"
        "Isha" -> "العشاء"
        else -> prayer
    }
}
