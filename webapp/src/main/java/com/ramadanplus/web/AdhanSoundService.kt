package com.ramadanplus.web

import android.app.Notification
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log

/**
 * The adhan for a phone that has not allowed notifications.
 *
 * The adhan normally rings from the notification channel, which is the right place for it: one line
 * posts it and the system plays the recording for as long as the notification is up. But the
 * notification permission is a switch a person can refuse - and a refused switch turned the adhan
 * into a log line and nothing else, which is the shape of the report that the adhan does not come at
 * every time. When the permission is missing this service plays the recording itself instead, so the
 * prayer still rings and the person can still turn it off.
 *
 * Started only from [AdhanReceiver], only while the exact alarm is ringing, which is one of the
 * moments Android allows a foreground service to start from the background.
 */
class AdhanSoundService : Service() {

    companion object {
        const val ACTION_PLAY = "com.ramadanplus.web.ADHAN_PLAY"
        const val ACTION_STOP = "com.ramadanplus.web.ADHAN_STOP"
        const val EXTRA_PRAYER = "prayer"
        private const val TAG = "RamadanPlusAdhan"
        private const val NOTIFICATION_ID = 4300
    }

    private var player: MediaPlayer? = null
    private var wake: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopEverything()
            return START_NOT_STICKY
        }
        val prayer = intent?.getStringExtra(EXTRA_PRAYER) ?: "Adhan"
        // A quiet line in the shade: it cannot be seen without the permission anyway, and the sound
        // is this service's job, not the notification's.
        startForeground(NOTIFICATION_ID, quiet(prayer))
        holdAwake()
        play(prayer)
        return START_NOT_STICKY
    }

    private fun play(prayer: String) {
        // The prayer's own recording, and null for a prayer that must stay quiet - either because the
        // person chose «من غير صوت» for it, or because the recording they chose is not on the phone.
        // Silence is the answer in both cases; falling back to another adhan would ring something they
        // did not choose.
        val chosen = AdhanVoice.soundFor(this, prayer)
        if (chosen == null) {
            Log.i(TAG, "the adhan for " + prayer + " stays quiet: " + AdhanVoice.whyQuiet(this, prayer))
            stopEverything()
            return
        }
        val uri = chosen
        Log.i(TAG, "playing the adhan for " + prayer + " from " + uri)
        try {
            val media = MediaPlayer()
            media.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
            )
            media.setDataSource(this, uri)
            media.setOnCompletionListener {
                Log.i(TAG, "the adhan for " + prayer + " finished")
                stopEverything()
            }
            media.setOnErrorListener { _, what, extra ->
                Log.w(TAG, "the adhan for " + prayer + " failed (" + what + "/" + extra + ")")
                stopEverything()
                true
            }
            media.prepare()
            media.start()
            player = media
            Log.i(TAG, "playing the adhan for " + prayer + " without the notification permission: " + uri)
        } catch (failure: Exception) {
            Log.w(TAG, "could not play the adhan for " + prayer + ": " + failure.message)
            stopEverything()
        }
    }

    /** The chosen voice when there is one, the bundled recording otherwise. */
    private fun quiet(prayer: String): Notification {
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, Channels.ADHAN)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        return builder
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("حان وقت " + prayer)
            .setContentText("الأذان شغال — الإشعارات مقفولة، فالصوت بيطلع من التطبيق")
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .build()
    }

    private fun holdAwake() {
        try {
            val power = getSystemService(Context.POWER_SERVICE) as PowerManager
            wake = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ramadanplus:adhan").apply {
                setReferenceCounted(false)
                acquire(10 * 60 * 1000L)
            }
        } catch (failure: Exception) {
            Log.w(TAG, "no wake lock for the adhan: " + failure.message)
        }
    }

    private fun stopEverything() {
        runCatching { player?.stop() }
        runCatching { player?.release() }
        player = null
        runCatching { wake?.takeIf { it.isHeld }?.release() }
        wake = null
        runCatching { stopForeground(true) }
        stopSelf()
    }

    override fun onDestroy() {
        runCatching { player?.release() }
        player = null
        runCatching { wake?.takeIf { it.isHeld }?.release() }
        wake = null
        super.onDestroy()
    }
}
