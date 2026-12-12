package com.ramadanplus.playback

import android.media.AudioAttributes
import android.media.MediaPlayer
import android.util.Log
import com.ramadanplus.core.quran.Ayah
import com.ramadanplus.core.recitation.AyahAudio
import com.ramadanplus.core.recitation.NetworkRecitationSource
import com.ramadanplus.core.recitation.RecitationSource
import com.ramadanplus.core.recitation.Reciter
import com.ramadanplus.core.recitation.WordTiming
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What the screen shows about playback. The player's listeners are the only thing that writes it. */
data class PlaybackState(
    val surahNumber: Int = 0,
    val ayah: Ayah? = null,
    val status: Status = Status.Idle,
    val positionMs: Int = 0,
    val durationMs: Int = 0,
    val currentWord: Int? = null,
    val notice: String? = null,
    /** Kids mode is holding quiet so the child can say the ayah back. */
    val listeningForRepeat: Boolean = false,
) {
    enum class Status { Idle, Loading, Playing, Paused, Failed }

    val isPlaying: Boolean get() = status == Status.Playing
    val isPaused: Boolean get() = status == Status.Paused
}

/**
 * One media player for the whole app, created once and owned here rather than by a composable.
 *
 * The first version of the reader created its player inside composition and released it on dispose,
 * so a recomposition could build a second player while the first was still preparing: three players
 * appeared and vanished in seven seconds and the duration was always read from a player that had
 * never finished preparing. This class is the fix, and it is also the shape the audio-only mode
 * needs, because playback has to outlive the screen.
 *
 * The UI only ever reads [state]. Every field in it is written by a player callback or by the
 * position ticker, never by a button handler guessing what the player did.
 */
class QuranPlayback(
    private val source: RecitationSource = NetworkRecitationSource(),
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main),
) {
    private val _state = MutableStateFlow(PlaybackState())
    val state: StateFlow<PlaybackState> = _state.asStateFlow()

    private var player: MediaPlayer? = null
    private var ticker: Job? = null
    private var timings: List<WordTiming> = emptyList()
    private var reciter: Reciter? = null
    private var surahNumber: Int = 0
    private var currentUrl: String = ""
    private var repeatsLeft: Int = 0
    /** Bumped on every new request, so a slow load cannot start playing after a newer request. */
    private var generation: Int = 0

    var repeatCount: Int = 1

    /**
     * The reciter the current ayah was requested with, or null before anything has been played.
     *
     * A screen that wants to continue the run - the listening view's next and previous - needs to
     * ask for the neighbouring ayah with the same voice, and the player is the only thing that knows
     * which one that is.
     */
    val currentReciter: Reciter? get() = reciter

    /**
     * Repeat after me, for the kids mode: when an ayah and its repeats are done, stay quiet for as
     * long as that ayah took and then play the same ayah again, so a child can say it back.
     *
     * The gap is measured from the ayah that just finished rather than being a guessed number of
     * seconds, and it is capped, because a long ayah would otherwise leave a child waiting in
     * silence for half a minute.
     */
    var repeatAfterMe: Boolean = false
        set(value) {
            field = value
            if (!value) {
                gapJob?.cancel()
                gapJob = null
                _state.value = _state.value.copy(listeningForRepeat = false)
            }
            Log.i(TAG, "repeat after me " + (if (value) "on" else "off"))
        }
    private var gapJob: Job? = null

    /**
     * Playback speed, 0.75x to 1.5x. It lives on the player rather than the MediaPlayer, so moving
     * to the next ayah keeps the speed the listener chose.
     */
    var speed: Float = 1f
        set(value) {
            field = value
            player?.let { applySpeed(it) }
        }

    private var sleepJob: Job? = null
    private val _sleepRemainingMs = MutableStateFlow<Long?>(null)

    /** Time left on the sleep timer, or null when none is set. */
    val sleepRemainingMs: StateFlow<Long?> = _sleepRemainingMs.asStateFlow()

    /**
     * Stops playback after [minutes]. The countdown lives on the player rather than on a screen, so
     * it keeps running with the app in the background or the screen off, and the foreground service
     * is what keeps the process alive to finish it.
     */
    fun setSleepTimer(minutes: Int?) {
        sleepJob?.cancel()
        sleepJob = null
        if (minutes == null || minutes <= 0) {
            _sleepRemainingMs.value = null
            Log.i(TAG, "sleep timer cleared")
            return
        }
        val total = minutes * 60_000L
        _sleepRemainingMs.value = total
        Log.i(TAG, "sleep timer set for $minutes min")
        sleepJob = scope.launch {
            var left = total
            while (left > 0) {
                delay(1000)
                left -= 1000
                _sleepRemainingMs.value = left
            }
            Log.i(TAG, "sleep timer elapsed after $minutes min; stopping")
            stop()
        }
    }

    /**
     * Called when an ayah finishes and its repeats are done, instead of going idle.
     *
     * The screen uses it to start the next ayah: a listener who presses play on a surah expects it
     * to keep going, and stopping dead after one ayah is not a finished feature. When this is null
     * the player just goes idle, as it did before.
     */
    var onAyahFinished: (() -> Unit)? = null

    /**
     * What a skip from the notification or a headset button should do. The screen that owns the
     * selection sets these; with nothing set, a skip does nothing rather than guessing.
     */
    var onSkipNext: (() -> Unit)? = null
    var onSkipPrevious: (() -> Unit)? = null

    fun play(reciter: Reciter, surahNumber: Int, ayah: Ayah) {
        val current = _state.value
        if (current.ayah?.number == ayah.number &&
            current.surahNumber == surahNumber &&
            current.status in setOf(PlaybackState.Status.Loading, PlaybackState.Status.Playing, PlaybackState.Status.Paused)
        ) {
            Log.i(TAG, "ignored duplicate start of ${surahNumber}:${ayah.number}")
            return
        }
        generation += 1
        gapJob?.cancel()
        gapJob = null
        val thisGeneration = generation
        this.reciter = reciter
        this.surahNumber = surahNumber
        repeatsLeft = (repeatCount - 1).coerceAtLeast(0)
        timings = emptyList()
        stopPlayer()
        _state.value = PlaybackState(
            surahNumber = surahNumber,
            ayah = ayah,
            status = PlaybackState.Status.Loading,
        )
        Log.i(TAG, "start requested ${surahNumber}:${ayah.number} reciter=${reciter.id} gen=$thisGeneration")
        scope.launch {
            val audio: AyahAudio = try {
                withContext(Dispatchers.IO) { source.load(reciter, surahNumber, ayah.number) }
            } catch (failure: Exception) {
                Log.w(TAG, "load failed for ${surahNumber}:${ayah.number}: ${failure.message}")
                if (thisGeneration == generation) fail("تعذر تشغيل التلاوة. تحقق من الاتصال بالإنترنت ثم أعد المحاولة.")
                return@launch
            }
            if (thisGeneration != generation) {
                Log.i(TAG, "dropped stale load for ${surahNumber}:${ayah.number}")
                return@launch
            }
            timings = audio.wordTimings
            currentUrl = audio.url
            startPlayer(audio.url, thisGeneration)
            if (audio.wordTimings.isEmpty() && reciter.hasWordTimings) {
                _state.value = _state.value.copy(notice = "تعذر جلب توقيت الكلمات، التظليل الآن على مستوى الآية.")
            }
        }
    }

    private fun startPlayer(url: String, thisGeneration: Int) {
        stopPlayer()
        val media = MediaPlayer()
        player = media
        media.setAudioAttributes(
            AudioAttributes.Builder()
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .build(),
        )
        media.setOnPreparedListener { prepared ->
            if (thisGeneration != generation) return@setOnPreparedListener
            val duration = prepared.duration
            Log.i(TAG, "prepared url=$url duration=$duration")
            _state.value = _state.value.copy(durationMs = duration.coerceAtLeast(0))
            prepared.start()
            applySpeed(prepared)
            _state.value = _state.value.copy(status = PlaybackState.Status.Playing)
            startTicker()
        }
        media.setOnCompletionListener {
            if (thisGeneration != generation) return@setOnCompletionListener
            Log.i(TAG, "completed url=$url repeatsLeft=$repeatsLeft")
            if (repeatsLeft > 0) {
                repeatsLeft -= 1
                startPlayer(url, thisGeneration)
            } else if (repeatAfterMe) {
                // Kids mode: hold quiet for the length of the ayah, then say it again.
                val gapMs = _state.value.durationMs.coerceIn(1500, 8000).toLong()
                val ayahNumber = _state.value.ayah?.number
                Log.i(TAG, "repeat after me: gap $gapMs ms then replay $surahNumber:$ayahNumber")
                _state.value = _state.value.copy(
                    status = PlaybackState.Status.Paused,
                    listeningForRepeat = true,
                )
                gapJob?.cancel()
                gapJob = scope.launch {
                    delay(gapMs)
                    if (thisGeneration != generation) return@launch
                    Log.i(TAG, "repeat after me: replaying $surahNumber:$ayahNumber")
                    _state.value = _state.value.copy(listeningForRepeat = false)
                    startPlayer(url, thisGeneration)
                }
            } else {
                val advance = onAyahFinished
                if (advance != null) {
                    Log.i(TAG, "finished the last repeat, asking for the next ayah")
                    advance()
                } else {
                    finish()
                }
            }
        }
        media.setOnErrorListener { _, what, extra ->
            Log.w(TAG, "MediaPlayer error what=$what extra=$extra url=$url")
            if (thisGeneration == generation) fail("تعذر تشغيل التلاوة. تحقق من الاتصال بالإنترنت ثم أعد المحاولة.")
            true
        }
        try {
            media.setDataSource(url)
            media.prepareAsync()
        } catch (failure: Exception) {
            Log.w(TAG, "setDataSource failed: ${failure.message}")
            fail("تعذر تشغيل التلاوة. تحقق من الاتصال بالإنترنت ثم أعد المحاولة.")
        }
    }

    private fun startTicker() {
        ticker?.cancel()
        ticker = scope.launch {
            while (_state.value.status == PlaybackState.Status.Playing) {
                val media = player
                if (media != null) {
                    val position = try {
                        media.currentPosition
                    } catch (failure: IllegalStateException) {
                        0
                    }
                    _state.value = _state.value.copy(
                        positionMs = position,
                        currentWord = timings.firstOrNull { position in it.startMs..it.endMs }?.wordIndex,
                    )
                }
                delay(100)
            }
        }
    }

    fun pause() {
        val media = player ?: return
        if (_state.value.status != PlaybackState.Status.Playing) return
        media.pause()
        ticker?.cancel()
        _state.value = _state.value.copy(status = PlaybackState.Status.Paused)
        // The stack is here on purpose: a run on the emulator showed the player paused four seconds
        // into an ayah that nobody in the test asked to pause. A log line alone could not say who
        // called it, so the caller is in the log next to the position.
        Log.i(TAG, "paused at ${_state.value.positionMs}", Throwable("pause called from here"))
    }

    fun resume() {
        val media = player ?: return
        if (_state.value.status != PlaybackState.Status.Paused) return
        media.start()
        _state.value = _state.value.copy(status = PlaybackState.Status.Playing)
        startTicker()
        Log.i(TAG, "resumed at ${_state.value.positionMs}")
    }

    /** Seeks inside the current file. Returns the position actually asked for, or null if unknown. */
    fun seekTo(positionMs: Int): Int? {
        val media = player ?: return null
        val duration = _state.value.durationMs
        if (duration <= 0) return null
        val target = positionMs.coerceIn(0, duration)
        try {
            media.seekTo(target)
        } catch (failure: IllegalStateException) {
            return null
        }
        _state.value = _state.value.copy(positionMs = target)
        Log.i(TAG, "seek to $target of $duration")
        return target
    }

    fun stop() {
        generation += 1
        gapJob?.cancel()
        gapJob = null
        sleepJob?.cancel()
        sleepJob = null
        _sleepRemainingMs.value = null
        stopPlayer()
        timings = emptyList()
        _state.value = PlaybackState()
        Log.i(TAG, "stopped")
    }

    private fun finish() {
        stopPlayer()
        timings = emptyList()
        _state.value = PlaybackState(surahNumber = surahNumber)
    }

    private fun fail(message: String) {
        stopPlayer()
        timings = emptyList()
        _state.value = _state.value.copy(
            status = PlaybackState.Status.Failed,
            notice = message,
            positionMs = 0,
            durationMs = 0,
        )
    }

    private fun applySpeed(media: MediaPlayer) {
        val target = speed
        if (target == 1f) return
        try {
            media.playbackParams = media.playbackParams.setSpeed(target)
            Log.i(TAG, "speed set to $target")
        } catch (failure: Exception) {
            // Some devices refuse a speed change on a stream; the recitation plays at 1x rather
            // than failing, and the log says so instead of pretending it took.
            Log.w(TAG, "speed $target refused: ${failure.message}")
        }
    }

    private fun stopPlayer() {
        ticker?.cancel()
        ticker = null
        val media = player
        player = null
        if (media != null) {
            Log.i(TAG, "releasing player", Throwable("release requested from here"))
            try {
                media.reset()
                media.release()
            } catch (failure: IllegalStateException) {
                Log.w(TAG, "release failed: ${failure.message}")
            }
        }
    }

    private companion object {
        const val TAG = "RamadanPlayback"
    }
}

/** The app's single playback owner. */
object QuranPlaybackHolder {
    val playback: QuranPlayback by lazy { QuranPlayback() }
}
