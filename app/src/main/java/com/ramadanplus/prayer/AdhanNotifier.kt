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
 * Three adhan recordings ship in the APK, each under a licence that allows it (see the credits
 * page). The notification that accompanies the playback service is deliberately silent: the sound
 * comes from the player, so the recording a person chose is the one that rings. When the chosen
 * sound is the phone's own alarm there is nothing for the player to do, and this notification rings
 * with the alarm instead.
 */
object AdhanNotifier {

    const val CHANNEL_ID = "adhan"
    const val CHANNEL_SILENT_ID = "adhan_silent"
    private const val NOTIFICATION_ID = 7711

    /** The foreground notification of the service that plays the adhan. */
    const val SERVICE_NOTIFICATION_ID = 7712

    /** The reminders (suhoor, adhkar, wird, the deed) share one id: only the latest matters. */
    const val REMINDER_NOTIFICATION_ID = 7713
    private const val TAG = "RamadanAdhan"

    fun show(context: Context, name: PrayerName, silent: Boolean = false) {
        ensureChannels(context)
        val manager = NotificationManagerCompat.from(context)
        ensureChannels(context)
        val notification = build(context, name, silent)
        if (!manager.areNotificationsEnabled()) {
            Log.w(TAG, "notification not shown: notifications are disabled for this app")
            return
        }
        manager.notify(NOTIFICATION_ID, notification)
        Log.i(TAG, "notification posted for ${name.name}")
    }

    /** Creates both channels. Safe to call as often as anything likes; the system ignores repeats. */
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

    /**
     * A reminder that is not a prayer: suhoor, imsak, the adhkar, the wird, the deed.
     *
     * Silent, on the same quiet channel as the adhan's foreground notification, and with the kind's
     * own name as the title. It never rings like the adhan, because it is not one.
     */
    fun showReminder(context: Context, kind: com.ramadanplus.notifications.NotificationKind) {
        ensureChannels(context)
        val notification = NotificationCompat.Builder(context, CHANNEL_SILENT_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(kind.labelAr)
            .setContentText("تذكير من رمضان بلس.")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setSilent(true)
            .setContentIntent(
                PendingIntent.getActivity(
                    context,
                    0,
                    Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
            .build()
        NotificationManagerCompat.from(context).notify(REMINDER_NOTIFICATION_ID, notification)
    }

    /**
     * The notification on its own, for the service that plays the adhan and has to show something
     * while it does. It is the same notification, so the person sees one thing whether the sound comes
     * from the channel or from the player.
     */
    /**
     * The notification that goes with a playing adhan: media-style, with the two controls a person
     * asked for - hold it where it is, or stop it - reachable from the lock screen.
     *
     * MediaStyle needs a session token so the system treats it as playback rather than as an alarm
     * that cannot be touched; on API 26 and up the platform builder carries it. Below that the same
     * actions are posted without the media shell, because a working stop button matters more than
     * the shape of the card.
     */
    fun buildPlaying(
        context: Context,
        name: PrayerName,
        paused: Boolean,
        sessionToken: android.media.session.MediaSession.Token?,
    ): android.app.Notification {
        ensureChannels(context)
        val arabic = PrayerNames.arabic(name)
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_OPEN_WORSHIP, true),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val hold = PendingIntent.getService(
            context,
            2,
            Intent(context, AdhanPlaybackService::class.java)
                .setAction(if (paused) AdhanPlaybackService.ACTION_RESUME else AdhanPlaybackService.ACTION_PAUSE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stop = PendingIntent.getService(
            context,
            1,
            Intent(context, AdhanPlaybackService::class.java)
                .setAction(AdhanPlaybackService.ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val style = android.app.Notification.MediaStyle().setShowActionsInCompactView(0, 1)
            if (sessionToken != null) style.setMediaSession(sessionToken)
            return android.app.Notification.Builder(context, CHANNEL_SILENT_ID)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle("حان وقت صلاة $arabic")
                .setContentText(if (paused) "الأذان متوقف مؤقتًا" else "الأذان شغال")
                .setContentIntent(open)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setVisibility(android.app.Notification.VISIBILITY_PUBLIC)
                .addAction(
                    android.app.Notification.Action.Builder(
                        null,
                        if (paused) "استكمال" else "إيقاف مؤقت",
                        hold,
                    ).build(),
                )
                .addAction(
                    android.app.Notification.Action.Builder(null, "إيقاف الأذان", stop).build(),
                )
                .setStyle(style)
                .build()
        }
        return NotificationCompat.Builder(context, CHANNEL_SILENT_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("حان وقت صلاة $arabic")
            .setContentText(if (paused) "الأذان متوقف مؤقتًا" else "الأذان شغال")
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .addAction(0, if (paused) "استكمال" else "إيقاف مؤقت", hold)
            .addAction(0, "إيقاف الأذان", stop)
            .build()
    }

    fun build(
        context: Context,
        name: PrayerName,
        silent: Boolean,
        withStop: Boolean = false,
    ): android.app.Notification {
        // A notification on a channel that does not exist yet is refused, and for a foreground
        // service that refusal is a crash - which is a silent adhan at Fajr. The service calls this
        // before the first `show()` has ever run, so the channels are made here, not only there.
        ensureChannels(context)
        val arabic = PrayerNames.arabic(name)
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_OPEN_WORSHIP, true),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val channelId = if (silent) CHANNEL_SILENT_ID else CHANNEL_ID
        // The adhan can play for minutes. Without this the only way to silence it is to find the app
        // and stop it there, and swiping the notification away leaves the sound running.
        val stop = if (withStop) {
            PendingIntent.getService(
                context,
                1,
                Intent(context, AdhanPlaybackService::class.java)
                    .setAction(AdhanPlaybackService.ACTION_STOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        } else {
            null
        }
        return NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("حان وقت صلاة $arabic")
            .setContentText("الله أكبر. حان الآن وقت الصلاة.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setSilent(silent)
            .setContentIntent(open)
            .apply { if (stop != null) addAction(0, "إيقاف الأذان", stop) }
            .build()
    }

    /** Whether the channel exists on this device. Always true below Android 8, which has none. */
    fun channelExists(context: Context, id: String): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return true
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        return manager.getNotificationChannel(id) != null
    }
}
