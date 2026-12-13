package com.ramadanplus.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.ramadanplus.R

/**
 * What happens when Google wakes the app while it is closed.
 *
 * Two things arrive here and nothing else: a new registration token, which is stored and handed to
 * the server, and a data message, which goes through [PushIntake] before anything is drawn. A
 * payload that is malformed, or of a kind the person switched off, is dropped with the reason named
 * in the log rather than shown.
 *
 * The message is data-only on purpose. A notification message would be drawn by the system while the
 * app is closed, which would skip every check in this file.
 */
class PushMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        PushTokenStore(this).save(token)
        // The address the server holds is now dead until it is told the new one. This runs the same
        // registration the poll runs, immediately, instead of up to a quarter of an hour later.
        PushRegisterWorker.enqueue(this)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val data = message.data
        if (data.isEmpty()) {
            return
        }
        val payload = data["payload"] ?: return
        val intake = PushIntake(
            secret = PushSigning.secretFromBuild(),
            settings = NotificationSettingsStore(AndroidNotificationPrefs(this)),
            channel = PushChannel.Fcm,
        )
        when (val outcome = intake.accept(payload)) {
            is PushOutcome.Drop -> return
            is PushOutcome.Show -> PushNotifier.showOne(this, outcome.message.title, outcome.message.body, outcome.message.sentAtEpochSeconds.toString())
        }
    }

    private fun show(message: PushMessage) {
        ensureChannel()
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher_foreground)
            .setContentTitle(message.title)
            .setContentText(message.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message.body))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        if (NotificationManagerCompat.from(this).areNotificationsEnabled()) {
            NotificationManagerCompat.from(this).notify(message.sentAtEpochSeconds.toInt(), notification)
        }
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "إشعارات من السيرفر", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "الهدايا وتذكيرات المجموعات"
            },
        )
    }

    private companion object {
        const val CHANNEL_ID = "ramadan_plus_push"
    }
}
