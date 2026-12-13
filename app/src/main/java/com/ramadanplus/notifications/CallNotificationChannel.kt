package com.ramadanplus.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build

/**
 * The channel an incoming call rings on.
 *
 * The server already targets `ramadan_plus_calls` by id. Until the app creates a channel with that
 * exact id, Android silently falls back to the default one - and a call would arrive at default
 * importance, with no ringtone of its own and no way for a person to silence calls while keeping
 * messages. So this exists, it is created at process start rather than at the first call, and
 * creating it twice is a no-op because the manager keeps the person's own settings once it exists.
 *
 * Nothing here decides whether a call rings: the ring comes from the server's push, and the screen
 * that draws it reads the call back from `GET /v1/calls/{id}` first, so a late tap lands on the
 * truth rather than on a ringing screen.
 */
object CallNotificationChannel {

    /** The id the server targets. Changing it would silently unroute every call push. */
    const val ID = "ramadan_plus_calls"

    fun ensure(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(ID) != null) return
        val ringtone = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        val channel = NotificationChannel(ID, "المكالمات", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "مكالمة داخلة من صاحب أو مجموعة"
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 400, 300, 400)
            setSound(
                ringtone,
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            setShowBadge(true)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
        }
        manager.createNotificationChannel(channel)
    }
}
