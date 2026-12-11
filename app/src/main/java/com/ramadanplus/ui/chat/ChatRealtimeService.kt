package com.ramadanplus.ui.chat

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat

/**
 * Keeps the realtime connection alive while the app is not on screen.
 *
 * Without it "استقبال فوري" and "إشعارات" would be true only while a chat screen was open, which
 * is not what the prompt asks for. The service shows one quiet, ongoing notification - Android
 * requires one for a foreground service - and it is the only thing this app does in the
 * background besides the adhan.
 */
class ChatRealtimeService : Service() {

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
        val notification = ongoing()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        ChatRealtimeHub.start(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ChatRealtimeHub.start(this)
        return START_STICKY
    }

    override fun onDestroy() {
        ChatRealtimeHub.stop()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "اتصال الدردشة", NotificationManager.IMPORTANCE_MIN).apply {
                description = "يبقي استقبال رسائل RAMADAN CHAT فوريًا"
                setShowBadge(false)
            },
        )
    }

    private fun ongoing(): Notification = NotificationCompat.Builder(this, CHANNEL_ID)
        .setSmallIcon(android.R.drawable.stat_notify_chat)
        .setContentTitle("RAMADAN CHAT")
        .setContentText("متصل لاستقبال الرسائل")
        .setOngoing(true)
        .setPriority(NotificationCompat.PRIORITY_MIN)
        .build()

    companion object {
        private const val CHANNEL_ID = "chat_connection"
        private const val NOTIFICATION_ID = 4_242
    }
}
