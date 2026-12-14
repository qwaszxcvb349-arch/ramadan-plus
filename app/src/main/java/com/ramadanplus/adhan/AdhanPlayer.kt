package com.ramadanplus.adhan

import android.content.Context
import android.media.MediaPlayer
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import java.io.File
import java.io.IOException

/**
 * Which raw resource a bundled key means. One place, so a key that has no file is a compile-time
 * look-up rather than a string that fails at Fajr.
 */
fun bundledAdhanResId(key: String): Int? = when (key) {
    "makkah_maghrib" -> com.ramadanplus.R.raw.adhan_makkah_maghrib
    "cc0_beautiful" -> com.ramadanplus.R.raw.adhan_cc0_beautiful
    "makkah_2013" -> com.ramadanplus.R.raw.adhan_makkah_2013
    else -> null
}

/** The Arabic name of a bundled recording, as the picker and the settings row show it. */
fun bundledAdhanNameAr(key: String): String = when (key) {
    "makkah_maghrib" -> "أذان المغرب من الحرم المكي (٢٠١٢)"
    "cc0_beautiful" -> "أذان جميل"
    "makkah_2013" -> "أذان من الحرم المكي (٢٠١٣)"
    else -> "أذان مكة"
}

/**
 * Where a person's own adhan file lives: the app's private storage, never anywhere shared.
 *
 * The copy is deliberate rather than keeping the picked URI: a document URI can stop resolving when
 * the provider goes away, and a prayer app that goes silent because a file moved is the worst bug it
 * can have. Copied here, the file is ours until the app is uninstalled or the person changes it.
 */
object AdhanSoundFiles {

    const val DIR = "adhan"

    fun dir(context: Context): File = File(context.filesDir, DIR).apply { mkdirs() }

    /**
     * Copies the picked document in, or returns null and says why in Arabic.
     *
     * The size check happens before the copy, so a 200 MB video cannot fill the phone while we find
     * out it is too large.
     */
    fun copyIn(context: Context, uri: Uri): Result<String> {
        val name = uri.lastPathSegment?.substringAfterLast('/').orEmpty()
        val extension = name.substringAfterLast('.', "").lowercase().ifEmpty { "audio" }
        val target = File(dir(context), "own_${System.currentTimeMillis()}.$extension")

        val resolver = context.contentResolver
        val declared = runCatching {
            resolver.openAssetFileDescriptor(uri, "r")?.use { it.length }
        }.getOrNull()
        if (declared != null && declared > MAX_OWN_ADHAN_BYTES) {
            return Result.failure(AdhanFileError.TooLarge)
        }

        return try {
            val input = resolver.openInputStream(uri) ?: return Result.failure(AdhanFileError.Unreadable)
            input.use { source ->
                target.outputStream().use { sink ->
                    val buffer = ByteArray(64 * 1024)
                    var total = 0L
                    while (true) {
                        val read = source.read(buffer)
                        if (read <= 0) break
                        total += read
                        if (total > MAX_OWN_ADHAN_BYTES) {
                            target.delete()
                            return Result.failure(AdhanFileError.TooLarge)
                        }
                        sink.write(buffer, 0, read)
                    }
                }
            }
            Result.success(target.absolutePath)
        } catch (error: IOException) {
            target.delete()
            Result.failure(AdhanFileError.Unreadable)
        } catch (error: SecurityException) {
            target.delete()
            Result.failure(AdhanFileError.Unreadable)
        }
    }

    fun exists(path: String): Boolean = File(path).let { it.isFile && it.canRead() }

    fun sizeOf(path: String): Long = File(path).length()
}

/**
 * Why a file could not be taken, in the words the screen shows.
 *
 * An exception so it can travel as the failure of a [Result], which is how the copy and the player
 * report a problem without throwing it at a screen.
 */
sealed class AdhanFileError(messageAr: String) : Exception(messageAr) {
    val messageAr: String = messageAr

    data object TooLarge : AdhanFileError("الملف أكبر من المسموح. اختار ملف أذان أقصر.")
    data object Unreadable : AdhanFileError("مش قادرين نقرا الملف ده. جرّب ملف تاني.")
    data object Unplayable : AdhanFileError("الملف ده مش صيغة صوت التطبيق يقدر يشغّلها. جرّب mp3 أو m4a.")
}

/**
 * Plays the adhan, once, for the audition in the picker and for the prayer notification.
 *
 * One class for both on purpose: if the picker can play a file and the notification cannot, the
 * person finds out at Fajr. [play] returns the failure rather than throwing, and every failure has an
 * Arabic sentence, because a silent adhan is the bug this whole feature must not have.
 */
class AdhanPlayer(private val context: Context) {

    private var player: MediaPlayer? = null
    private var ringtone: Ringtone? = null

    /** Called when the adhan finishes on its own, so a service playing it can stop itself. */
    var onFinished: (() -> Unit)? = null

    val isPlaying: Boolean get() = player?.isPlaying == true || ringtone?.isPlaying == true

    /** True between [pause] and [resume]: the recording is loaded, at a position, and silent. */
    var isPaused: Boolean = false
        private set

    /**
     * Holds the adhan where it is without losing it.
     *
     * The person asked to be able to leave it playing or stop it from the notification. Pausing is
     * the "leave it for a moment" answer: the position stays, so resuming continues the same
     * recording instead of starting the call again from the beginning.
     */
    fun pause(): Boolean {
        val current = player ?: return false
        return try {
            if (current.isPlaying) {
                current.pause()
                isPaused = true
            }
            true
        } catch (refused: IllegalStateException) {
            false
        }
    }

    fun resume(): Boolean {
        val current = player ?: return false
        return try {
            current.start()
            isPaused = false
            true
        } catch (refused: IllegalStateException) {
            false
        }
    }

    /**
     * How far into the recording the player is, in milliseconds, or -1 when nothing is loaded.
     *
     * A position that moves is the only proof of playback that does not depend on the device having
     * a speaker: an emulator with no audio output still advances the position while it plays.
     */
    // Guarded, because a MediaPlayer that has just been released or is still preparing throws
    // IllegalStateException from currentPosition, and a reader asking "how far in are we" must not
    // take the caller down with it. -1 is already the answer for "nothing is loaded", and it is the
    // honest answer for "the player is in a state where it cannot say".
    val positionMillis: Int
        get() = try {
            player?.currentPosition ?: -1
        } catch (refused: IllegalStateException) {
            -1
        }

    fun play(sound: AdhanSound): Result<Unit> {
        stop()
        return when (sound) {
            is AdhanSound.SystemAlarm -> playSystemAlarm()
            is AdhanSound.Bundled -> {
                val resId = bundledAdhanResId(sound.key)
                if (resId == null) {
                    // A build without the file must still make a sound.
                    playSystemAlarm()
                } else {
                    runCatching {
                        val created = MediaPlayer.create(context, resId)
                            ?: return Result.failure(AdhanFileError.Unplayable)
                        created.setOnCompletionListener {
                            stop()
                            onFinished?.invoke()
                        }
                        created.start()
                        player = created
                    }.recoverCatching { playSystemAlarm().getOrThrow() }
                }
            }
            is AdhanSound.Own -> runCatching {
                val file = File(sound.path)
                if (!file.isFile || !file.canRead()) return Result.failure(AdhanFileError.Unreadable)
                val created = MediaPlayer()
                created.setDataSource(file.absolutePath)
                created.prepare()
                created.setOnCompletionListener {
                    stop()
                    onFinished?.invoke()
                }
                created.start()
                player = created
            }.recoverCatching { playSystemAlarm().getOrThrow() }
        }
    }

    private fun playSystemAlarm(): Result<Unit> = runCatching {
        val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val tone = RingtoneManager.getRingtone(context, uri)
            ?: return Result.failure(AdhanFileError.Unplayable)
        tone.play()
        ringtone = tone
    }

    fun stop() {
        isPaused = false
        player?.runCatching {
            if (isPlaying) stop()
            release()
        }
        player = null
        ringtone?.runCatching { if (isPlaying) stop() }
        ringtone = null
    }
}
