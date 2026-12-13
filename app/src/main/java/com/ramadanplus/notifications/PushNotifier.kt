package com.ramadanplus.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.ramadanplus.R

/**
 * The one place a pushed thing becomes a notification, so the poller and the instant channel cannot
 * drift apart in wording, channel or behaviour.
 *
 * A notification is only drawn when the phone has notifications enabled at all; a phone that has
 * switched them off gets nothing rather than a silent queue that looks delivered.
 */
object PushNotifier {

    private const val CHANNEL_ID = "ramadan_plus_push"

    fun show(context: Context, items: List<PollItem>) {
        if (items.isEmpty()) return
        ensureChannel(context)
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return
        val first = items.last()
        val text = if (items.size == 1) first.body else first.body + " و" + (items.size - 1) + " كمان"
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher_foreground)
            .setContentTitle(first.title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        manager.notify(first.id.hashCode(), notification)
    }

    fun showOne(context: Context, title: String, body: String, id: String) {
        show(context, listOf(PollItem(id, NotificationKind.Gifts, title, body, 0L)))
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "إشعارات من السيرفر", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "الهدايا وتذكيرات المجموعات، بتوصل خلال ربع ساعة تقريبًا."
            },
        )
    }
}
