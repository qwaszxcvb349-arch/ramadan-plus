package com.ramadanplus.prayer

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.ramadanplus.MainActivity
import com.ramadanplus.core.prayer.PrayerName

/**
 * The adhan notification.
 *
 * There is no adhan recording bundled: an adhan voice is someone's recitation and shipping one
 * needs a licence this project does not have. The notification uses the phone's own alarm sound and
 * the screen says exactly that, rather than playing something that is not an adhan and calling it one.
 */
object AdhanNotifier {

    const val CHANNEL_ID = "adhan"
    const val CHANNEL_SILENT_ID = "adhan_silent"
    private const val NOTIFICATION_ID = 7711
    private const val TAG = "RamadanAdhan"

    fun show(context: Context, name: PrayerName, silent: Boolean = false) {
        ensureChannels(context)
        val manager = NotificationManagerCompat.from(context)
        val channelId = if (silent) CHANNEL_SILENT_ID else CHANNEL_ID
        val arabic = PrayerNames.arabic(name)
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_OPEN_WORSHIP, true),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("حان وقت صلاة $arabic")
            .setContentText("الله أكبر. حان الآن وقت الصلاة.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setSilent(silent)
            .setContentIntent(open)
            .build()
        if (!manager.areNotificationsEnabled()) {
            Log.w(TAG, "notification not shown: notifications are disabled for this app")
            return
        }
        manager.notify(NOTIFICATION_ID, notification)
        Log.i(TAG, "notification posted for ${name.name}")
    }

    /**
     * Creates the two channels. Idempotent and silent, so it is safe to call on every notification
     * and safe for the self-heal layer to call on its own: creating a channel that already exists
     * changes nothing, and creating one that does not exist is exactly the repair for the crash
     * Android raises when a notification is posted into a channel that was never created.
     */
    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = NotificationManagerCompat.from(context)
        val channel = NotificationChannel(CHANNEL_ID, "الأذان", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "تنبيه وقت كل صلاة"
            enableVibration(true)
        }
        manager.createNotificationChannel(channel)
        val quiet = NotificationChannel(
            CHANNEL_SILENT_ID,
            "الأذان الصامت",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "إشعار وقت الصلاة بدون صوت"
            setSound(null, null)
        }
        manager.createNotificationChannel(quiet)
    }

    /** Whether the channel exists on this device. Always true below Android 8, which has none. */
    fun channelExists(context: Context, id: String): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return true
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        return manager.getNotificationChannel(id) != null
    }
}
