package com.ramadanplus.prayer

import android.app.Service
import android.media.session.MediaSession
import android.media.session.PlaybackState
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

    /** The session the notification's controls talk through, and the system reads as playback. */
    private var session: MediaSession? = null

    /** Which prayer this run is for, so a pause/resume can rebuild the same notification. */
    private var prayer: PrayerName? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            Log.i(TAG, "the person stopped the adhan from its notification")
            stopPlaying()
            return START_NOT_STICKY
        }
        if (intent?.action == ACTION_PAUSE) {
            val held = player?.pause() == true
            Log.i(TAG, "the person held the adhan from its notification: $held")
            if (held) publishPlaying(paused = true)
            return START_NOT_STICKY
        }
        if (intent?.action == ACTION_RESUME) {
            val resumed = player?.resume() == true
            Log.i(TAG, "the person resumed the adhan from its notification: $resumed")
            if (resumed) publishPlaying(paused = false)
            return START_NOT_STICKY
        }
        val name = PrayerNames.fromKey(intent?.getStringExtra(EXTRA_NAME))
        if (name == null) {
            Log.w(TAG, "service started with no prayer name; nothing to play")
            stopSelf()
            return START_NOT_STICKY
        }

        // Foreground before anything else that can take time. Android gives a service started with
        // startForegroundService five seconds to post its notification or it kills the process, and
        // the device run of 15 December died exactly that way while this service was still reading
        // settings and resolving the sound file on a loaded emulator. The name is read first because
        // it is one string, and the notification says which prayer is ringing.
        val posted = runCatching {
            startForeground(
                AdhanNotifier.SERVICE_NOTIFICATION_ID,
                AdhanNotifier.build(this, name, silent = true, withStop = true),
            )
        }.isSuccess
        if (!posted) {
            Log.w(TAG, "the system refused the adhan's foreground start; stopping")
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

        val sound = resolved.sound
        if (sound is AdhanSound.SystemAlarm) {
            // The phone's own alarm is a notification sound; there is nothing for this service to do.
            AdhanNotifier.show(this, name, silent = false)
            stopSelf()
            return START_NOT_STICKY
        }

        // One adhan at a time. The service can be started again while it is still playing - the
        // 08:44 device run did exactly that, when one prayer's recording was still going as the
        // next start arrived - and the old player used to be dropped on the floor: it kept ringing
        // over the new one, and when it ended its own completion callback stopped the new one too,
        // which is what failed AdhanPlaybackServiceTest with a position that went to -1 after two
        // samples. So the previous player is stopped here, and the completion below only stops the
        // service when it belongs to the player that is still the current one.
        player?.stop()
        val adhanPlayer = AdhanPlayer(this)
        player = adhanPlayer
        prayer = name
        runningPlayer = adhanPlayer
        adhanPlayer.onFinished = { if (player === adhanPlayer) stopPlaying() }
        val played = adhanPlayer.play(sound)
        if (played.isSuccess) {
            startSession()
            publishPlaying(paused = false)
        }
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
        prayer = null
        session?.isActive = false
        session?.release()
        session = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    /**
     * The media session behind the notification.
     *
     * Without one, a MediaStyle notification has nothing to attach its controls to and the system
     * draws it as a plain card - which is what "a silent notification" looked like to him. The
     * callback routes the system's own pause and play to the same two actions the buttons send.
     */
    private fun startSession() {
        if (session != null) return
        val created = MediaSession(this, "RamadanPlusAdhan").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() {
                    if (player?.resume() == true) publishPlaying(paused = false)
                }

                override fun onPause() {
                    if (player?.pause() == true) publishPlaying(paused = true)
                }

                override fun onStop() {
                    stopPlaying()
                }
            })
            isActive = true
        }
        session = created
    }

    /** Re-posts the foreground notification with the control that matches the player's state. */
    private fun publishPlaying(paused: Boolean) {
        val name = prayer ?: return
        session?.setPlaybackState(
            PlaybackState.Builder()
                .setActions(PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_STOP)
                .setState(
                    if (paused) PlaybackState.STATE_PAUSED else PlaybackState.STATE_PLAYING,
                    (player?.positionMillis ?: 0).toLong(),
                    1f,
                )
                .build(),
        )
        val manager = androidx.core.app.NotificationManagerCompat.from(this)
        if (!manager.areNotificationsEnabled()) {
            Log.w(TAG, "notification not updated: notifications are disabled for this app")
            return
        }
        // Through startForeground, not notify: the service is in the foreground while the adhan
        // plays, and re-posting with the same id is the documented way to update the notification
        // that keeps it there. A plain notify() can leave the service without its foreground card.
        startForeground(
            AdhanNotifier.SERVICE_NOTIFICATION_ID,
            AdhanNotifier.buildPlaying(this, name, paused = paused, sessionToken = session?.sessionToken),
        )
    }

    companion object {
        private const val TAG = "RamadanAdhan"
        const val EXTRA_NAME = "prayer_name"

        /** The action the notification's stop button sends, so the sound and its notification leave together. */
        const val ACTION_STOP = "com.ramadanplus.action.STOP_ADHAN"

        /** Holds the adhan where it is, so it can be picked up again from the notification. */
        const val ACTION_PAUSE = "com.ramadanplus.action.PAUSE_ADHAN"

        /** Carries on from where it was held. */
        const val ACTION_RESUME = "com.ramadanplus.action.RESUME_ADHAN"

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
