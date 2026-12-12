package com.ramadanplus.playback

import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.PowerManager
import android.util.Log
import com.ramadanplus.core.quran.Ayah
import com.ramadanplus.core.recitation.NetworkRecitationSource
import com.ramadanplus.core.recitation.RecitationSource
import com.ramadanplus.core.recitation.Reciter
import com.ramadanplus.core.recitation.WordTiming
import com.ramadanplus.core.recitation.globalAyahNumber
import com.ramadanplus.monitoring.ErrorLog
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
    private var repeatsLeft: Int = 0
    /** Set once from the app; without a context there is no audio focus to negotiate. */
    private var focus: AudioFocusController? = null
    /** The application context, for the wake lock a streaming player needs with the screen off. */
    private var appContext: android.content.Context? = null
    /** The next ayah's file, fetched while this one plays. Null until [attach] hands over a context. */
    private var cache: AyahAudioCache? = null
    /** True when a pause was asked for while an ayah was still being prepared. */
    private var pausedDuringLoad = false
    /** When the current ayah entered Loading, so a stuck load can be retried by tapping again. */
    private var loadStartedAt: Long = 0
    /** The URL the current ayah is being fetched from, so a failure can try the other source. */
    private var lastUrl: String = ""
    private var triedFallback = false
    /** Bumped on every new request, so a slow load cannot start playing after a newer request. */
    private var generation: Int = 0

    var repeatCount: Int = 1

    /**
     * Hands the player a context once, at app start, so it can ask the system for audio focus.
     *
     * Kept as an explicit call rather than a constructor argument because the player is created once
     * for the whole app and outlives every screen; the first screen that needs it is also the first
     * place a context exists.
     */
    fun attach(context: android.content.Context) {
        appContext = context.applicationContext
        cache = AyahAudioCache(context.applicationContext)
        if (focus != null) return
        focus = AudioFocusController(
            context = context,
            onLost = {
                // Something else needs the sound: a call, a voice note, another player. Pause and
                // remember why, so the gain can resume rather than guessing. Only a pause this
                // controller caused is remembered: a person who paused by hand must not find the
                // recitation playing again after somebody else's voice note ends.
                if (_state.value.isPlaying) {
                    pausedByFocusLoss = true
                    pause()
                }
            },
            onGained = {
                if (pausedByFocusLoss) {
                    pausedByFocusLoss = false
                    resume()
                }
            },
        )
    }

    /** True when the sound was taken away and this player paused itself for it. */
    private var pausedByFocusLoss = false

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
        private set

    /**
     * What a skip from the notification or a headset button should do. The screen that owns the
     * selection sets these; with nothing set, a skip does nothing rather than guessing.
     */
    var onSkipNext: (() -> Unit)? = null
        private set
    var onSkipPrevious: (() -> Unit)? = null
        private set

    /**
     * What comes after the ayah being played, so the next file can be fetched while this one plays.
     *
     * The screen owns the order (a page, a surah, shuffle), so the player asks rather than guessing.
     * With nothing set the player simply streams the next ayah when it gets there.
     */
    var nextAyah: ((Ayah) -> Ayah?)? = null
        private set

    /**
     * Something else is about to play, so whatever was playing through this app should give up first.
     * The radio sets this; it is how the Quran stops the radio instead of playing over it.
     */
    var onPlaybackStarting: (() -> Unit)? = null

    /** Which screen last installed the callbacks above. Only that screen can take them away. */
    private var handlersOwner: Any? = null

    /**
     * Installs what the notification, a headset button and the end of an ayah should do.
     *
     * Kept as one call with an owner because these live on an app-wide singleton: a screen that is
     * gone must not leave its closure behind, and it must not clear a newer screen's either.
     */
    fun setHandlers(
        owner: Any,
        next: (() -> Unit)? = null,
        previous: (() -> Unit)? = null,
        finished: (() -> Unit)? = null,
        nextAyah: ((Ayah) -> Ayah?)? = null,
    ) {
        handlersOwner = owner
        onSkipNext = next
        onSkipPrevious = previous
        onAyahFinished = finished
        this.nextAyah = nextAyah
    }

    /** Takes the callbacks away, but only if [owner] is still the screen that set them. */
    fun clearHandlers(owner: Any) {
        if (handlersOwner !== owner) return
        handlersOwner = null
        onSkipNext = null
        onSkipPrevious = null
        onAyahFinished = null
        nextAyah = null
        Log.i(TAG, "playback handlers cleared by the screen that set them")
    }

    fun play(reciter: Reciter, surahNumber: Int, ayah: Ayah) {
        val current = _state.value
        // The same ayah asked for twice in a row is a duplicate tap, unless the first request has
        // been sitting in Loading long enough to be stuck: then a second tap is the person trying
        // again, and it has to do something.
        val stuckLoading = current.status == PlaybackState.Status.Loading &&
            System.currentTimeMillis() - loadStartedAt > LOAD_RETRY_MS
        if (current.ayah?.number == ayah.number &&
            current.surahNumber == surahNumber &&
            current.status in setOf(PlaybackState.Status.Loading, PlaybackState.Status.Playing, PlaybackState.Status.Paused) &&
            !stuckLoading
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
        triedFallback = false
        pausedDuringLoad = false
        // Whatever else was playing through this app gives the sound up first: the radio and the
        // recitation used to play over each other.
        onPlaybackStarting?.invoke()
        timings = emptyList()
        stopPlayer()
        _state.value = PlaybackState(
            surahNumber = surahNumber,
            ayah = ayah,
            status = PlaybackState.Status.Loading,
        )
        loadStartedAt = System.currentTimeMillis()
        // The audio location is worked out on the device, so the sound starts now. The word timings
        // are a separate lookup, and waiting for them before the player existed was a silence of up
        // to ten seconds at every ayah boundary on a slow connection: the recitation stopping and
        // starting again between verses is what "it keeps cutting" sounds like from a phone.
        val url = source.audioUrl(reciter, surahNumber, ayah.number)
        Log.i(TAG, "start requested ${surahNumber}:${ayah.number} reciter=${reciter.id} gen=$thisGeneration url=$url")
        startPlayer(url, thisGeneration)
        prefetchNext(reciter, ayah, thisGeneration)
        if (!reciter.hasWordTimings) return
        scope.launch {
            val words = try {
                withContext(Dispatchers.IO) { source.wordTimings(reciter, surahNumber, ayah.number) }
            } catch (failure: Exception) {
                Log.w(TAG, "timings failed for ${surahNumber}:${ayah.number}: ${failure.message}")
                emptyList()
            }
            if (thisGeneration != generation) {
                Log.i(TAG, "dropped stale timings for ${surahNumber}:${ayah.number}")
                return@launch
            }
            timings = words
            if (words.isEmpty()) {
                Log.i(TAG, "no word timings for ${surahNumber}:${ayah.number}; ayah-level highlight")
                _state.value = _state.value.copy(notice = "تعذر جلب توقيت الكلمات، التظليل الآن على مستوى الآية.")
            }
        }
    }

    private fun startPlayer(url: String, thisGeneration: Int) {
        stopPlayer()
        val media = MediaPlayer()
        player = media
        // A file the previous ayah's prefetch already fetched starts with no network round trip at
        // all; anything else streams the URL exactly as before.
        val local = cache?.cached(url)?.absolutePath
        val source = local ?: url
        if (local != null) Log.i(TAG, "playing from the prefetched file for $url")
        media.setAudioAttributes(
            AudioAttributes.Builder()
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .build(),
        )
        // With the screen off the CPU sleeps, a streamed file stops arriving and the player gives up
        // mid-ayah. The wake lock is held by the player itself while it is playing and released when
        // it pauses or is released, which is exactly the window the audio needs.
        appContext?.let { context ->
            try {
                media.setWakeMode(context, PowerManager.PARTIAL_WAKE_LOCK)
            } catch (refused: Exception) {
                Log.w(TAG, "wake mode refused: ${refused.message}")
            }
        }
        media.setOnPreparedListener { prepared ->
            if (thisGeneration != generation) return@setOnPreparedListener
            val duration = prepared.duration
            Log.i(TAG, "prepared url=$url duration=$duration")
            _state.value = _state.value.copy(durationMs = duration.coerceAtLeast(0))
            beginWithFocus(prepared, thisGeneration)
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
                    // A screen that has left the composition leaves its callback behind. If nothing
                    // took over, the run is over: a finished player behind a bar that still says
                    // "playing" is the state that looks like playback stopped by itself.
                    if (_state.value.status == PlaybackState.Status.Playing && player === media) {
                        Log.i(TAG, "nobody advanced the run; going idle")
                        finish()
                    }
                } else {
                    finish()
                }
            }
        }
        media.setOnErrorListener { _, what, extra ->
            Log.w(TAG, "MediaPlayer error what=$what extra=$extra url=$url")
            if (thisGeneration == generation) {
                // A cached file the player cannot read is worse than no cache: drop it so the retry
                // streams the same ayah instead.
                if (local != null) cache?.discard(url)
                retryOrFail(thisGeneration, "تعذر تشغيل التلاوة. تحقق من الاتصال بالإنترنت ثم أعد المحاولة.")
            }
            true
        }
        try {
            media.setDataSource(source)
            lastUrl = url
            media.prepareAsync()
        } catch (failure: Exception) {
            Log.w(TAG, "setDataSource failed: ${failure.message}")
            retryOrFail(thisGeneration, "تعذر تشغيل التلاوة. تحقق من الاتصال بالإنترنت ثم أعد المحاولة.")
        }
    }

    /**
     * Starts the prepared player, asking the system for the sound first.
     *
     * A refusal is not the same as a failure: on a real phone the usual reason is a notification
     * tone or a voice note that lets go within a second. So it is asked once more after a short wait
     * rather than turning the rest of the surah into an error message.
     */
    private fun beginWithFocus(media: MediaPlayer, thisGeneration: Int) {
        if (focus == null || focus?.request() == true) {
            startNow(media, thisGeneration)
            return
        }
        Log.i(TAG, "audio focus refused; asking once more in ${FOCUS_RETRY_MS}ms")
        scope.launch {
            delay(FOCUS_RETRY_MS)
            if (thisGeneration != generation || player !== media) return@launch
            if (focus?.request() == true) {
                startNow(media, thisGeneration)
            } else {
                Log.w(TAG, "audio focus refused twice; stopping this ayah")
                fail(FOCUS_REFUSED)
            }
        }
    }

    /** Plays a prepared player, with the state written only from what the player accepted. */
    private fun startNow(media: MediaPlayer, thisGeneration: Int) {
        if (thisGeneration != generation || player !== media) return
        if (pausedDuringLoad) {
            // Somebody asked for quiet while this ayah was being prepared. Stay quiet.
            pausedDuringLoad = false
            Log.i(TAG, "prepared while paused; staying paused")
            return
        }
        try {
            media.start()
        } catch (refused: IllegalStateException) {
            Log.w(TAG, "start refused: ${refused.message}")
            fail("تعذر تشغيل التلاوة. تحقق من الاتصال بالإنترنت ثم أعد المحاولة.")
            return
        }
        applySpeed(media)
        _state.value = _state.value.copy(status = PlaybackState.Status.Playing)
        startTicker()
    }

    /**
     * Fetches the ayah that comes next while this one is playing.
     *
     * Best effort in every direction: no cache, no screen telling us what follows, a slow network or
     * a refused download all end in the same place, which is the player streaming the next ayah when
     * it gets there, exactly as it did before.
     */
    private fun prefetchNext(reciter: Reciter, ayah: Ayah, thisGeneration: Int) {
        val audioCache = cache ?: return
        val next = nextAyah?.invoke(ayah) ?: return
        val url = source.audioUrl(reciter, next.surah, next.number)
        scope.launch {
            withContext(Dispatchers.IO) { audioCache.fetch(url) }
            if (thisGeneration != generation) {
                Log.i(TAG, "prefetch of ${next.surah}:${next.number} finished for a run that moved on")
            }
        }
    }

    /**
     * One second chance before giving up on an ayah.
     *
     * A reciter with word timings is fetched from the timings CDN; the same reciter's own per-ayah
     * source is a different host with the same recording. When one of the two refuses - a blocked
     * host, a 404 for one file, a network that answers the API but not the media host - trying the
     * other is the difference between "the audio does not work" and one ayah that starts a moment
     * later. Tried once per ayah, so a phone with no connection does not spin.
     */
    private fun retryOrFail(thisGeneration: Int, message: String) {
        val reciterNow = reciter
        val ayahNow = _state.value.ayah
        if (!triedFallback && reciterNow != null && ayahNow != null) {
            val alternative = reciterNow.audioUrl(globalAyahNumber(ayahNow.surah, ayahNow.number))
            if (alternative != lastUrl) {
                triedFallback = true
                Log.i(TAG, "retrying ${ayahNow.surah}:${ayahNow.number} from the other source: $alternative")
                startPlayer(alternative, thisGeneration)
                return
            }
        }
        fail(message)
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
                // Four times a second, not ten: the bar's position and the word highlight do not
                // need more, and every write recomposes the reader and the bar.
                delay(250)
            }
        }
    }

    fun pause() {
        // A pause asked for while the ayah is still being prepared has to be remembered: the
        // prepared player would otherwise start a moment later anyway, which is what "the pause
        // button in the notification does nothing" looks like.
        if (_state.value.status == PlaybackState.Status.Loading) {
            pausedDuringLoad = true
            _state.value = _state.value.copy(status = PlaybackState.Status.Paused)
            Log.i(TAG, "pause during load")
            return
        }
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
        // Resuming without the focus is the "the bar moves and nothing comes out" failure: ask for
        // it again, and say so rather than pretending to play.
        if (focus != null && focus?.request() == false) {
            Log.w(TAG, "resume refused: no audio focus")
            _state.value = _state.value.copy(notice = FOCUS_REFUSED)
            return
        }
        try {
            media.start()
        } catch (refused: IllegalStateException) {
            Log.w(TAG, "resume refused by the player: ${refused.message}")
            return
        }
        val notice = _state.value.notice
        _state.value = _state.value.copy(
            status = PlaybackState.Status.Playing,
            notice = if (notice == FOCUS_REFUSED) null else notice,
        )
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
        pausedByFocusLoss = false
        sleepJob?.cancel()
        sleepJob = null
        _sleepRemainingMs.value = null
        stopPlayer(abandonFocus = true)
        timings = emptyList()
        _state.value = PlaybackState()
        Log.i(TAG, "stopped")
    }

    private fun finish() {
        stopPlayer(abandonFocus = true)
        timings = emptyList()
        _state.value = PlaybackState(surahNumber = surahNumber)
    }

    private fun fail(message: String) {
        ErrorLog.playback(
            message,
            "surah=$surahNumber ayah=${_state.value.ayah?.number} reciter=${reciter?.id} " +
                "status=${_state.value.status} url=$lastUrl",
        )
        stopPlayer(abandonFocus = true)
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

    /**
     * Releases the player. The focus is kept unless the run is really over: giving it back at every
     * ayah boundary let another app take the sound mid-surah, and the request that came after it
     * could be refused, which ended the surah on an error message.
     */
    private fun stopPlayer(abandonFocus: Boolean = false) {
        if (abandonFocus) focus?.abandon()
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
        /** How long the system gets to hand the sound back before an ayah is called failed. */
        const val FOCUS_RETRY_MS = 700L
        /** How long an ayah may sit in Loading before a second tap is treated as a retry. */
        const val LOAD_RETRY_MS = 4_000L
        /** The one sentence a phone gets when another app is holding the sound. */
        const val FOCUS_REFUSED =
            "التطبيق مش قادر يشغّل الصوت دلوقتي لأن تطبيق تاني بيستخدمه. اقفل الصوت هناك وجرّب تاني."
    }
}

/** The app's single playback owner. */
object QuranPlaybackHolder {
    val playback: QuranPlayback by lazy { QuranPlayback() }
}
