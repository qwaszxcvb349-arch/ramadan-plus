package com.ramadanplus.ui.chat

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import java.io.File

/** A recording that has been stopped: its bytes, and how long it ran. */
data class RecordedVoice(val bytes: ByteArray, val durationMs: Long)

/**
 * Records one voice note at a time into the app's cache, and hands back its bytes.
 *
 * The file is deleted as soon as its bytes are read, so a recording that was never sent leaves
 * nothing behind. The format is MPEG-4 AAC in an .m4a container, which is what the service accepts
 * and what every Android phone since API 24 can record.
 */
class VoiceNoteRecorder(private val context: Context) {

    private var recorder: MediaRecorder? = null
    private var file: File? = null
    private var startedAt: Long = 0L

    val isRecording: Boolean get() = recorder != null

    fun start(): Boolean {
        if (recorder != null) return false
        val target = File.createTempFile("voice-", ".m4a", context.cacheDir)
        val created = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        return try {
            created.setAudioSource(MediaRecorder.AudioSource.MIC)
            created.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            created.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            created.setAudioEncodingBitRate(64_000)
            created.setAudioSamplingRate(44_100)
            created.setOutputFile(target.absolutePath)
            created.prepare()
            created.start()
            recorder = created
            file = target
            startedAt = System.currentTimeMillis()
            true
        } catch (failure: Exception) {
            // No microphone, or the recorder is busy: the caller says so and nothing is sent.
            runCatching { created.release() }
            target.delete()
            recorder = null
            file = null
            false
        }
    }

    /** Stops and returns the recording, or null when nothing was captured. */
    fun stop(): RecordedVoice? {
        val active = recorder ?: return null
        val target = file
        recorder = null
        file = null
        val duration = System.currentTimeMillis() - startedAt
        return try {
            active.stop()
            active.release()
            val bytes = target?.takeIf { it.exists() }?.readBytes()
            target?.delete()
            if (bytes == null || bytes.isEmpty()) null else RecordedVoice(bytes, duration)
        } catch (failure: Exception) {
            // stop() throws when the recording was too short to contain anything.
            runCatching { active.release() }
            target?.delete()
            null
        }
    }

    fun cancel() {
        val active = recorder
        recorder = null
        val target = file
        file = null
        runCatching { active?.stop() }
        runCatching { active?.release() }
        target?.delete()
    }
}

/**
 * Plays one voice note at a time.
 *
 * The bytes come from the media endpoint, written to a cache file because MediaPlayer reads a
 * file or a URL and the URL needs the session's header. The file is deleted when playback ends.
 */
class VoiceNotePlayer(private val context: Context) {

    private var player: MediaPlayer? = null
    private var file: File? = null

    @Volatile
    var playingKey: String? = null
        private set

    fun play(key: String, bytes: ByteArray, onFinished: () -> Unit): Boolean {
        stop()
        val target = File.createTempFile("voice-play-", ".m4a", context.cacheDir)
        return try {
            target.writeBytes(bytes)
            val created = MediaPlayer()
            created.setDataSource(target.absolutePath)
            created.setOnCompletionListener {
                stop()
                onFinished()
            }
            created.prepare()
            created.start()
            player = created
            file = target
            playingKey = key
            true
        } catch (failure: Exception) {
            runCatching { player?.release() }
            player = null
            target.delete()
            playingKey = null
            false
        }
    }

    /**
     * How far through the note playback is, from 0 to 1, or 0 when nothing is playing.
     *
     * The row draws its played bars from this. A player that has not prepared yet answers 0 rather
     * than guessing, so the wave does not jump to the middle and back on the first frame.
     */
    fun progress(): Float {
        val active = player ?: return 0f
        return try {
            val total = active.duration
            if (total <= 0) 0f else (active.currentPosition.toFloat() / total).coerceIn(0f, 1f)
        } catch (_: IllegalStateException) {
            0f
        }
    }

    /** §1.4's speed pill. Takes effect on the note being heard, which is the one being looked at. */
    fun setSpeed(speed: Float) {
        val active = player ?: return
        runCatching {
            active.playbackParams = active.playbackParams.setSpeed(speed)
        }
    }

    fun stop() {
        val active = player
        player = null
        playingKey = null
        runCatching { active?.stop() }
        runCatching { active?.release() }
        file?.delete()
        file = null
    }
}
