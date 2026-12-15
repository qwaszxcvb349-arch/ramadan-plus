package com.ramadanplus.ui.chat

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.ramadanplus.data.model.Tokens
import com.ramadanplus.ui.nav.AppDeps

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
        // If the system refuses the foreground start there is nothing this service can do: without a
        // notification it may not run, and the app would be killed for not having posted one. Stopping
        // itself is the only honest answer, and the socket then starts again the next time the app
        // asks for it.
        val posted = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        }.isSuccess
        if (!posted) {
            Log.w(TAG, "the system refused the chat service's foreground start; stopping it")
            stopSelf()
            return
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
        private const val TAG = "RamadanChat"
        private const val CHANNEL_ID = "chat_connection"
        private const val NOTIFICATION_ID = 4_242

        /**
         * Starts the service only when there is a session to keep alive.
         *
         * A guest with no account has no socket, so a foreground service for them is a liability with
         * no job: Android gives it five seconds to post its notification, and on the device run of
         * 15 December that window ran out while the main thread was busy with the app's first
         * composition, which killed the process. Callers pass a point where the main thread is free -
         * after the first frame, or once an account has been ensured.
         */
        fun startIfSignedIn(context: Context) {
            val tokens = runCatching { sessionReader(context)() }.getOrNull()
            if (tokens == null) return
            startsRequested += 1
            runCatching {
                ContextCompat.startForegroundService(context, Intent(context, ChatRealtimeService::class.java))
            }
        }

        /**
         * How many times the service was actually asked to start, for a device test.
         *
         * The gate is the thing worth testing, and a test that starts and stops a foreground service
         * from the background is a test Android punishes: the run of 15 December died inside exactly
         * that. So the gate is measured by this counter, and the notification it posts is measured
         * once, from a foreground screen.
         */
        @Volatile
        var startsRequested: Int = 0
            private set

        /** For tests only: forget the count so each case starts from zero. */
        fun resetStartCounterForTest() {
            startsRequested = 0
        }

        /**
         * For tests only: what the gate reads instead of the real session.
         *
         * The first version of the gate's test cleared the app's token store to have "no session",
         * which put the whole process into a state the next test did not expect: the run of 20:56
         * then hung in ModeSwitchTest, and the same class passed on its own in 17 seconds straight
         * after that hang. So the test reads through this seam instead of changing the app's own
         * state, and nothing outside the test body can see a difference.
         */
        @Volatile
        var sessionReaderForTest: ((Context) -> Tokens?)? = null

        private fun sessionReader(context: Context): () -> Tokens? =
            sessionReaderForTest?.let { reader -> { reader(context) } }
                ?: { AppDeps.session(context).tokens.read() }
    }
}
