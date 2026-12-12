package com.ramadanplus.playback

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import android.view.KeyEvent
import androidx.core.content.IntentCompat

/**
 * Headset, Bluetooth and car buttons, delivered to the recitation.
 *
 * The media session already carries the state the system needs, but a button press on a headset is a
 * broadcast to the app, and with no receiver declared for it the press reached nothing at all. Each
 * key becomes a direction rather than a toggle: a person who pressed play gets play, whatever the
 * state happens to be, and only the single-button keys toggle, because that is what they mean.
 */
class MediaButtonReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MEDIA_BUTTON) return
        val key = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_KEY_EVENT, KeyEvent::class.java)
            ?: return
        if (key.action != KeyEvent.ACTION_DOWN) return

        val playing = QuranPlaybackHolder.playback.state.value.isPlaying
        val action = when (key.keyCode) {
            KeyEvent.KEYCODE_MEDIA_PLAY -> QuranPlaybackService.ACTION_PLAY
            KeyEvent.KEYCODE_MEDIA_PAUSE -> QuranPlaybackService.ACTION_PAUSE
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_HEADSETHOOK ->
                if (playing) QuranPlaybackService.ACTION_PAUSE else QuranPlaybackService.ACTION_PLAY
            KeyEvent.KEYCODE_MEDIA_NEXT -> QuranPlaybackService.ACTION_NEXT
            KeyEvent.KEYCODE_MEDIA_PREVIOUS -> QuranPlaybackService.ACTION_PREVIOUS
            KeyEvent.KEYCODE_MEDIA_STOP -> QuranPlaybackService.ACTION_STOP
            else -> return
        }
        Log.i(TAG, "media button ${key.keyCode} -> $action")
        try {
            context.startService(Intent(context, QuranPlaybackService::class.java).setAction(action))
        } catch (refused: IllegalStateException) {
            // Android 8+ refuses a service start from the background. The session is still active, so
            // the next tap from the notification works; this one press is lost, not fatal.
            Log.w(TAG, "media button start refused: ${refused.message}")
        }
    }

    private companion object {
        const val TAG = "RamadanPlayback"
    }
}
