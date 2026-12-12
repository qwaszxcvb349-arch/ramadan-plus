package com.ramadanplus.playback

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.util.Log

/**
 * Asks the system for the right to play, and gives it back.
 *
 * Without this the app is one of the failures reported from a real phone: the player starts, the
 * position moves, and nothing comes out, because something else on the phone still holds the audio
 * focus and the system routes or mutes accordingly. An emulator has nothing else running, which is
 * exactly why every emulator run looked fine.
 *
 * The rules are the platform's own: ask for [AudioManager.AUDIOFOCUS_GAIN] before playing, pause when
 * the focus is taken away (a call, a voice message, another player), come back when it is returned,
 * and abandon it when playback stops so the next app is not fighting a request nobody is using.
 */
class AudioFocusController(
    context: Context,
    private val onLost: () -> Unit,
    private val onGained: () -> Unit,
) {

    private val manager = context.applicationContext
        .getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private var request: AudioFocusRequest? = null
    private var hasFocus = false

    /** True when this controller paused the player itself, so a gain may resume it. */
    private var pausedByFocusLoss = false

    private val listener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS -> {
                Log.i(TAG, "audio focus lost")
                pausedByFocusLoss = true
                hasFocus = false
                onLost()
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                Log.i(TAG, "audio focus lost temporarily ($change)")
                pausedByFocusLoss = true
                onLost()
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                Log.i(TAG, "audio focus returned")
                hasFocus = true
                if (pausedByFocusLoss) {
                    pausedByFocusLoss = false
                    onGained()
                }
            }
        }
    }

    /** Asks for the focus. Returns false when the system refused, which is the caller's cue to stop. */
    fun request(): Boolean {
        val audio = manager ?: return true // no audio service: nothing to negotiate with
        if (hasFocus) return true
        val granted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val built = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build(),
                )
                .setOnAudioFocusChangeListener(listener)
                // Ducking is not enough for recitation: it has to be heard or paused, not quietened.
                .setWillPauseWhenDucked(true)
                .build()
            request = built
            audio.requestAudioFocus(built) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        } else {
            @Suppress("DEPRECATION")
            audio.requestAudioFocus(listener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN) ==
                AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
        hasFocus = granted
        Log.i(TAG, "audio focus requested, granted=$granted")
        return granted
    }

    /** Gives the focus back. Called when playback stops, finishes or the person pauses for good. */
    fun abandon() {
        val audio = manager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            request?.let { audio.abandonAudioFocusRequest(it) }
            request = null
        } else {
            @Suppress("DEPRECATION")
            audio.abandonAudioFocus(listener)
        }
        hasFocus = false
        pausedByFocusLoss = false
        Log.i(TAG, "audio focus abandoned")
    }

    private companion object {
        const val TAG = "RamadanPlayback"
    }
}
