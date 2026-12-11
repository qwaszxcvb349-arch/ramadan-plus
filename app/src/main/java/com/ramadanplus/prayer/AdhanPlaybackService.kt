package com.ramadanplus.prayer

import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import android.util.Log
import androidx.core.content.ContextCompat
import com.ramadanplus.adhan.AdhanPlayer
import com.ramadanplus.notifications.NotificationSettingsStore
import com.ramadanplus.notifications.NotificationKind
import com.ramadanplus.notifications.AndroidNotificationPrefs
import com.ramadanplus.adhan.AdhanSettingsStore
import com.ramadanplus.adhan.AdhanSound
import com.ramadanplus.adhan.AdhanSoundFiles
import com.ramadanplus.adhan.resolveAdhanSound
import com.ramadanplus.core.prayer.PrayerName

/**
 * Plays the adhan when a prayer time arrives, using the sound chosen in the settings.
 *
 * A notification channel's sound has to be a URI the system can open, which rules out a file in the
 * app's private storage, and a channel's sound cannot be changed once the channel exists on an
 * installed app. So the sound is played here, by the app, and the notification that goes with it is
 * silent: that way the recording the person chose is the recording that rings, whether it shipped in
 * the APK or came from their own phone.
 *
 * The notification itself is posted by this service as its foreground notification, so a prayer at
 * Fajr cannot be a sound with nothing on screen and no way to stop it.
 */
class AdhanPlaybackService : Service() {

    private var player: AdhanPlayer? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            Log.i(TAG, "the person stopped the adhan from its notification")
            stopPlaying()
            return START_NOT_STICKY
        }
        val name = PrayerNames.fromKey(intent?.getStringExtra(EXTRA_NAME))
        if (name == null) {
            Log.w(TAG, "service started with no prayer name; nothing to play")
            stopSelf()
            return START_NOT_STICKY
        }

        // The notification engine's first real gate: if the person turned prayer notifications off,
        // the adhan does not ring, and the alarm that woke this service is simply not honoured.
        val notifications = NotificationSettingsStore(AndroidNotificationPrefs(this))
        if (!notifications.isOn(NotificationKind.Prayer)) {
            Log.i(TAG, "prayer notifications are off; not playing the adhan")
            stopSelf()
            return START_NOT_STICKY
        }

        val store = AdhanSettingsStore(this)
        val resolved = resolveAdhanSound(
            stored = store.loadSound(),
            exists = AdhanSoundFiles::exists,
            sizeOf = AdhanSoundFiles::sizeOf,
        )
        resolved.fellBackAr?.let { Log.i(TAG, "adhan sound fell back for ${name.name}: $it") }

        // Foreground first: a service that plays for minutes has to be one, and the notification is
        // the person's way to stop it.
        startForeground(
            AdhanNotifier.SERVICE_NOTIFICATION_ID,
            AdhanNotifier.build(this, name, silent = true, withStop = true),
        )

        val sound = resolved.sound
        if (sound is AdhanSound.SystemAlarm) {
            // The phone's own alarm is a notification sound; there is nothing for this service to do.
            AdhanNotifier.show(this, name, silent = false)
            stopSelf()
            return START_NOT_STICKY
        }

        val adhanPlayer = AdhanPlayer(this)
        player = adhanPlayer
        runningPlayer = adhanPlayer
        adhanPlayer.onFinished = { stopPlaying() }
        val played = adhanPlayer.play(sound)
        if (played.isFailure) {
            // Never silence at Fajr: if the chosen sound cannot play, the phone's alarm rings instead
            // and the log says which sound failed.
            Log.w(TAG, "adhan sound failed for ${name.name}: ${played.exceptionOrNull()?.message}")
            AdhanNotifier.show(this, name, silent = false)
            stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        stopPlaying()
        super.onDestroy()
    }

    private fun stopPlaying() {
        player?.stop()
        player = null
        runningPlayer = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    companion object {
        private const val TAG = "RamadanAdhan"
        const val EXTRA_NAME = "prayer_name"

        /** The action the notification's stop button sends, so the sound and its notification leave together. */
        const val ACTION_STOP = "com.ramadanplus.action.STOP_ADHAN"

        /**
         * The player of the running service, or null when nothing is playing.
         *
         * It exists so a device test can prove the chosen recording actually started and advanced,
         * rather than inferring it from a notification. Nothing in the app reads it.
         */
        @Volatile
        internal var runningPlayer: AdhanPlayer? = null
            private set

        /**
         * Starts the playback for [name]. Called by the alarm receiver.
         *
         * Android 12 and up refuse a foreground service started from the background unless the
         * reason for starting it is one of the exemptions, and an alarm-clock alarm is exempt while
         * an inexact alarm is not. So when the phone has not granted the exact-alarm permission the
         * service can be refused outright, which would mean the adhan does not ring at all. A ring
         * that admits it may be late is better than silence, so the refusal falls back to the
         * notification with the phone's own sound.
         */
        fun start(context: Context, name: PrayerName) {
            val intent = Intent(context, AdhanPlaybackService::class.java)
                .putExtra(EXTRA_NAME, name.name)
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (refused: IllegalStateException) {
                // ForegroundServiceStartNotAllowedException is an IllegalStateException; catching the
                // supertype keeps this working on versions that do not have the subclass at all.
                Log.w(TAG, "the system refused the adhan service: ${refused.message}")
                AdhanNotifier.show(context, name, silent = false)
            }
        }
    }
}
