package com.ramadanplus.ui.extras.radio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.IBinder
import androidx.core.content.ContextCompat
import com.ramadanplus.MainActivity
import com.ramadanplus.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Keeps the radio playing when the app is not on screen.
 *
 * A live station is listened to while doing something else, so a player that stopped when the
 * screen closed would be half a feature. The player itself is [RadioPlayback]; this service exists
 * only to hold the process up while it plays and to put a stop control in the notification.
 *
 * There is no media session here: a live stream has no next, no previous and no position to seek,
 * and a lock-screen scrubber over a stream that cannot be scrubbed would be a control that lies.
 */
class RadioPlaybackService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var watcher: Job? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel(this)
        startForeground(NOTIFICATION_ID, build(RadioPlayback.state.value))
        watcher = scope.launch {
            var lastSignature = ""
            RadioPlayback.state.collectLatest { state ->
                if (state.status == RadioPlayback.Status.Idle) {
                    stopSelf()
                    return@collectLatest
                }
                val signature = state.stationId + "|" + state.status
                if (signature != lastSignature) {
                    lastSignature = signature
                    getSystemService(NotificationManager::class.java)
                        ?.notify(NOTIFICATION_ID, build(state))
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) RadioPlayback.stop()
        return START_STICKY
    }

    override fun onDestroy() {
        watcher?.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun build(state: RadioPlayback.RadioState): Notification {
        val station = QuranRadioStations.byId(state.stationId)
        val title = station?.titleAr ?: "إذاعة القرآن"
        val text = when (state.status) {
            RadioPlayback.Status.Playing -> "تُبَث الآن"
            RadioPlayback.Status.Connecting -> "جارٍ الاتصال بالإذاعة"
            RadioPlayback.Status.Failed -> state.noticeAr ?: "تعذّر التشغيل"
            RadioPlayback.Status.Idle -> "متوقفة"
        }
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val stop = PendingIntent.getService(
            this,
            1,
            Intent(this, RadioPlaybackService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val icon = Icon.createWithResource(this, R.mipmap.ic_launcher_foreground)
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(open)
            .setOngoing(state.status == RadioPlayback.Status.Playing)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .addAction(Notification.Action.Builder(icon, "إيقاف", stop).build())
            .build()
    }

    companion object {
        /** The channel this service posts on. */
        internal const val CHANNEL_ID = "quran_radio"

        internal fun ensureChannel(context: Context) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) != null) return
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "إذاعة القرآن", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "تشغيل إذاعة القرآن خارج التطبيق"
                    setShowBadge(false)
                },
            )
        }

        private const val NOTIFICATION_ID = 102
        const val ACTION_STOP = "com.ramadanplus.extras.radio.STOP"

        /** Brings the service up while a station is connecting or playing. */
        fun start(context: Context) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, RadioPlaybackService::class.java),
            )
        }

        /** Takes it down when the radio is stopped. Harmless when it is not running. */
        fun stop(context: Context) {
            context.stopService(Intent(context, RadioPlaybackService::class.java))
        }
    }
}
