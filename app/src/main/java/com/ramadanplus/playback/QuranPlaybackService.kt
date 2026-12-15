package com.ramadanplus.playback

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.drawable.Icon
import android.media.AudioManager
import android.media.session.MediaSession
import android.media.session.PlaybackState as PlatformPlaybackState
import android.os.IBinder
import android.util.Log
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
 * Keeps the recitation alive when the app is not on screen.
 *
 * The player itself is the app-wide [QuranPlayback]; this service exists for two reasons only: a
 * foreground service keeps the process and the audio alive with the screen off, and a media session
 * makes the recitation controllable from the notification and the lock screen. The sleep timer
 * counts inside the player, so it also survives the screen going off.
 *
 * Nothing here invents playback state: the notification is redrawn from [QuranPlayback.state].
 */
class QuranPlaybackService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var watcher: Job? = null
    private lateinit var session: MediaSession
    private val playback: QuranPlayback get() = QuranPlaybackHolder.playback

    override fun onCreate() {
        super.onCreate()
        running = true
        ensureChannel(this)
        // The notification first, before the media session is built. Android gives a service started
        // with startForegroundService five seconds to post one, and two other services in this app
        // lost that race on a loaded emulator on 15 December. The session is a few objects, but the
        // rule is the same everywhere: nothing that can take time goes before the notification.
        startForeground(NOTIFICATION_ID, buildNotification(playback.state.value))
        session = MediaSession(this, "RamadanPlus").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() {
                    Log.i(TAG, "session onPlay")
                    playback.resume()
                }

                override fun onPause() {
                    Log.i(TAG, "session onPause")
                    playback.pause()
                }

                override fun onStop() {
                    Log.i(TAG, "session onStop")
                    playback.stop()
                }

                override fun onSkipToNext() {
                    Log.i(TAG, "session onSkipToNext")
                    playback.onSkipNext?.invoke()
                }

                override fun onSkipToPrevious() {
                    Log.i(TAG, "session onSkipToPrevious")
                    playback.onSkipPrevious?.invoke()
                }
            })
            // Tapping the lock-screen or car item has to open the app. Without this the session has
            // no activity to launch and the tap goes nowhere.
            setSessionActivity(
                PendingIntent.getActivity(
                    this@QuranPlaybackService,
                    0,
                    Intent(this@QuranPlaybackService, MainActivity::class.java),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                ),
            )
            isActive = true
        }
        // The session exists now, so the notification gets its token and its scrubber.
        startForeground(NOTIFICATION_ID, buildNotification(playback.state.value))
        // Headphones pulled out (or a Bluetooth headset that walks away) means the recitation would
        // otherwise carry on out of the phone's own speaker, in a room the person did not choose.
        ContextCompat.registerReceiver(
            this,
            becomingNoisy,
            IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        // The notification follows the player. One collector, cancelled with the service.
        watcher = scope.launch {
            var lastSignature = ""
            playback.state.collectLatest { state ->
                if (state.status == PlaybackState.Status.Idle) {
                    stopSelf()
                    return@collectLatest
                }
                // The session follows the position for the lock screen, but the notification is only
                // rebuilt when its text actually changes: redrawing it on every 100 ms tick made the
                // system shed the updates as spam ("Package enqueue rate is 5.8" in the device log).
                updateSession(state)
                val signature = titleOf(state) + "|" + state.status
                if (signature != lastSignature) {
                    lastSignature = signature
                    getSystemService(NotificationManager::class.java)
                        ?.notify(NOTIFICATION_ID, buildNotification(state))
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_TOGGLE -> {
                val state = playback.state.value
                when {
                    // Loading counts as playing from the person's side: they pressed play and the
                    // button now says pause. Without this branch the pause did nothing at all, and
                    // the ayah started a moment later anyway.
                    state.isPlaying || state.status == PlaybackState.Status.Loading -> playback.pause()
                    state.isPaused -> playback.resume()
                }
            }

            // A headset or car button is a request with a direction, so it is not a toggle: play
            // resumes, pause pauses, whatever the state happens to be.
            ACTION_PLAY -> playback.resume()
            ACTION_PAUSE -> playback.pause()

            ACTION_STOP -> playback.stop()
            ACTION_NEXT -> playback.onSkipNext?.invoke()
            ACTION_PREVIOUS -> playback.onSkipPrevious?.invoke()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        running = false
        runCatching { unregisterReceiver(becomingNoisy) }
        watcher?.cancel()
        session.isActive = false
        session.release()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    /** Pauses the recitation when the sound is about to leave through the phone's speaker. */
    private val becomingNoisy = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                Log.i(TAG, "audio became noisy; pausing")
                playback.pause()
            }
        }
    }

    private fun updateSession(state: PlaybackState) {
        val platform = when (state.status) {
            PlaybackState.Status.Playing -> PlatformPlaybackState.STATE_PLAYING
            PlaybackState.Status.Paused -> PlatformPlaybackState.STATE_PAUSED
            PlaybackState.Status.Loading -> PlatformPlaybackState.STATE_BUFFERING
            PlaybackState.Status.Failed -> PlatformPlaybackState.STATE_ERROR
            PlaybackState.Status.Idle -> PlatformPlaybackState.STATE_STOPPED
        }
        session.setPlaybackState(
            PlatformPlaybackState.Builder()
                .setActions(
                    PlatformPlaybackState.ACTION_PLAY or
                        PlatformPlaybackState.ACTION_PAUSE or
                        PlatformPlaybackState.ACTION_STOP or
                        PlatformPlaybackState.ACTION_PLAY_PAUSE or
                        PlatformPlaybackState.ACTION_SKIP_TO_NEXT or
                        PlatformPlaybackState.ACTION_SKIP_TO_PREVIOUS,
                )
                .setState(platform, state.positionMs.toLong(), 1f)
                .build(),
        )
        session.setMetadata(
            android.media.MediaMetadata.Builder()
                .putString(android.media.MediaMetadata.METADATA_KEY_TITLE, titleOf(state))
                .putString(android.media.MediaMetadata.METADATA_KEY_ARTIST, "رمضان بلس")
                .build(),
        )
    }

    private fun titleOf(state: PlaybackState): String {
        val ayah = state.ayah?.number
        return if (ayah != null) "سورة ${state.surahNumber} · آية $ayah" else "التلاوة"
    }

    private fun buildNotification(state: PlaybackState): Notification {
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val toggle = PendingIntent.getService(
            this,
            1,
            Intent(this, QuranPlaybackService::class.java).setAction(ACTION_TOGGLE),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val stop = PendingIntent.getService(
            this,
            2,
            Intent(this, QuranPlaybackService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val next = PendingIntent.getService(
            this,
            3,
            Intent(this, QuranPlaybackService::class.java).setAction(ACTION_NEXT),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val previous = PendingIntent.getService(
            this,
            4,
            Intent(this, QuranPlaybackService::class.java).setAction(ACTION_PREVIOUS),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val toggleLabel = if (state.isPlaying) "إيقاف مؤقت" else "تشغيل"
        val icon = Icon.createWithResource(this, R.mipmap.ic_launcher_foreground)
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher_foreground)
            .setContentTitle(titleOf(state))
            .setContentText(if (state.isPlaying) "تُتلى الآن" else "متوقفة")
            .setContentIntent(open)
            .setOngoing(state.isPlaying)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .addAction(Notification.Action.Builder(icon, "السابقة", previous).build())
            .addAction(Notification.Action.Builder(icon, toggleLabel, toggle).build())
            .addAction(Notification.Action.Builder(icon, "التالية", next).build())
            .addAction(Notification.Action.Builder(icon, "إنهاء", stop).build())
            .setStyle(
                Notification.MediaStyle()
                    // The first notification is posted before the session exists, because the
                    // five-second window is the thing that must not be lost: a media style without a
                    // token is a notification with no scrubber, and the redraw below gives it one as
                    // soon as the session is built. Reading the lateinit blindly here crashed the app
                    // at launch in the run of 15 December.
                    .apply { if (::session.isInitialized) setMediaSession(session.sessionToken) }
                    .setShowActionsInCompactView(1, 2),
            )
            .build()
    }

    companion object {
        private const val TAG = "RamadanPlayback"
        /** The channel this service posts on. Named here so a test can check it exists. */
        internal const val CHANNEL_ID = "quran_playback"

        /**
         * Creates the recitation channel, if it is not there yet.
         *
         * Takes its context as an argument so a test can call it without constructing a Service,
         * which has no base context to ask for a system service. [onCreate] calls this before it
         * ever posts, which is the order that matters.
         */
        internal fun ensureChannel(context: Context) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) != null) return
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "التلاوة", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "تشغيل التلاوة خارج التطبيق"
                    setShowBadge(false)
                },
            )
        }
        private const val NOTIFICATION_ID = 101
        /** True between [onCreate] and [onDestroy], so [start] does not queue a second start. */
        @Volatile
        private var running = false
        const val ACTION_TOGGLE = "com.ramadanplus.playback.TOGGLE"
        const val ACTION_PLAY = "com.ramadanplus.playback.PLAY"
        const val ACTION_PAUSE = "com.ramadanplus.playback.PAUSE"
        const val ACTION_STOP = "com.ramadanplus.playback.STOP"
        const val ACTION_NEXT = "com.ramadanplus.playback.NEXT"
        const val ACTION_PREVIOUS = "com.ramadanplus.playback.PREVIOUS"

        /** Brings the service up while something is playing, so the audio outlives the screen. */
        fun start(context: Context) {
            // Every screen calls this on every status change, and the player passes through Loading
            // at each ayah, so it is called many times for one run. Starting an already running
            // foreground service is pointless, and on Android 12+ a start from the background is
            // refused outright - which used to be an uncaught crash rather than a lost notification.
            if (running) return
            try {
                ContextCompat.startForegroundService(
                    context,
                    Intent(context, QuranPlaybackService::class.java),
                )
            } catch (refused: IllegalStateException) {
                Log.w(TAG, "foreground start refused: ${refused.message}")
            }
        }

        /** Takes it down when playback is over. Harmless when it is not running. */
        fun stop(context: Context) {
            context.stopService(Intent(context, QuranPlaybackService::class.java))
        }
    }
}
