package com.ramadanplus.ui.extras.radio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The one radio player for the whole app.
 *
 * A process-level object rather than a player inside the composable, for the reason the recitation
 * player is one (`docs/STATUS.md`, 2026-12-10): a player built in composition is rebuilt on a
 * recomposition, and two players on one stream is a stream that stutters and a screen that lies
 * about what is playing. Nothing here invents state - every field is written by a MediaPlayer
 * callback - so the screen can only draw what the player is actually doing.
 */
object RadioPlayback {

    /** What the player is doing, as the screen reports it. */
    enum class Status { Idle, Connecting, Playing, Failed }

    data class RadioState(
        val stationId: String? = null,
        val status: Status = Status.Idle,
        /** Why it is not playing, in Arabic, when [status] is [Status.Failed]. */
        val noticeAr: String? = null,
    )

    private const val TAG = "RamadanRadio"

    private val _state = MutableStateFlow(RadioState())
    val state: StateFlow<RadioState> = _state.asStateFlow()

    private var player: MediaPlayer? = null

    /** Plays [station], replacing whatever was playing. */
    fun play(context: Context, station: RadioStation) {
        if (!QuranRadioStations.isStreamUrl(station.url)) {
            // The catalogue is checked by a test, so this is a bug rather than a person's mistake;
            // it is still reported instead of handing a bad address to the player.
            Log.w(TAG, "refused a station that is not an https stream: " + station.id)
            release()
            _state.value = RadioState(station.id, Status.Failed, "عنوان الإذاعة غير صالح.")
            return
        }

        val app = context.applicationContext
        release()
        _state.value = RadioState(station.id, Status.Connecting, null)
        RadioPlaybackService.start(app)

        val created = MediaPlayer()
        player = created
        try {
            created.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
            )
            created.setDataSource(station.url)
            created.setOnPreparedListener { prepared ->
                // A late callback from a player that has already been replaced must not start
                // playing over the station the person actually chose.
                if (player !== prepared) return@setOnPreparedListener
                prepared.start()
                Log.i(TAG, "playing " + station.id)
                _state.value = RadioState(station.id, Status.Playing, null)
            }
            created.setOnErrorListener { failed, what, extra ->
                Log.w(TAG, "player error on " + station.id + ": " + what + "/" + extra)
                if (player === failed) {
                    release()
                    _state.value = RadioState(
                        station.id,
                        Status.Failed,
                        "تعذّر الاتصال بالإذاعة. تحقّق من الاتصال بالإنترنت ثم أعد المحاولة.",
                    )
                }
                true
            }
            created.prepareAsync()
        } catch (error: Exception) {
            Log.w(TAG, "could not open " + station.id, error)
            release()
            _state.value = RadioState(station.id, Status.Failed, "تعذّر تشغيل الإذاعة على هذا الجهاز.")
        }
    }

    /** Stops and forgets the player. Safe to call when nothing is playing. */
    fun stop() {
        release()
        _state.value = RadioState()
        Log.i(TAG, "stopped")
    }

    /** The play/pause button: the same station stops and starts, a different one replaces it. */
    fun toggle(context: Context, station: RadioStation) {
        val current = _state.value
        val playingThis = current.stationId == station.id &&
            (current.status == Status.Playing || current.status == Status.Connecting)
        if (playingThis) stop() else play(context, station)
    }

    private fun release() {
        val existing = player ?: return
        player = null
        runCatching { existing.reset() }
        runCatching { existing.release() }
    }
}

/**
 * Where the last station is kept, so opening the screen again continues with what the person chose.
 *
 * On the device only: a radio station is not an account setting and nothing here is uploaded.
 */
class RadioStationStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("radio", Context.MODE_PRIVATE)

    fun lastStationId(): String? = prefs.getString(KEY_STATION, null)

    fun save(station: RadioStation) {
        prefs.edit().putString(KEY_STATION, station.id).apply()
    }

    private companion object {
        const val KEY_STATION = "last_station"
    }
}
