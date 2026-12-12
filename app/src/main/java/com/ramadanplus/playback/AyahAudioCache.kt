package com.ramadanplus.playback

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * The next ayah's file, fetched while the current one plays.
 *
 * One `MediaPlayer` per ayah means one TLS connection per verse, and on a phone that is a few
 * hundred milliseconds of silence at every verse boundary - the "it keeps cutting" a listener hears
 * between ayahs. Downloading the next file in the background and playing it from the device takes
 * the network out of that boundary.
 *
 * Everything here is best effort and none of it can stop the recitation: a file that is missing,
 * partial or unreadable is simply not used, and playback streams the same URL instead. Files live in
 * the app's cache directory, which Android is free to clear, so nothing depends on them surviving.
 */
class AyahAudioCache(
    context: Context,
    private val limit: Int = MAX_FILES,
) {

    private val directory = File(context.applicationContext.cacheDir, DIRECTORY)

    /** The file name this URL was fetched into. A digest, so two URLs cannot collide. */
    fun keyFor(url: String): String {
        val digest = MessageDigest.getInstance("SHA-1").digest(url.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { byte -> "%02x".format(byte.toInt() and 0xff) }
    }

    /** The whole file for this URL, or null when it was never fetched or is empty. */
    fun cached(url: String): File? {
        val file = File(directory, keyFor(url) + ".mp3")
        return if (file.isFile && file.length() > 0) file else null
    }

    /** Forgets a file the player could not read, so the retry streams it instead. */
    fun discard(url: String) {
        File(directory, keyFor(url) + ".mp3").delete()
        File(directory, keyFor(url) + ".part").delete()
    }

    /** Downloads [url] unless it is already here. Returns the file, or null on any failure. */
    suspend fun fetch(url: String): File? = withContext(Dispatchers.IO) {
        cached(url)?.let { return@withContext it }
        if (!directory.isDirectory && !directory.mkdirs()) return@withContext null
        val key = keyFor(url)
        val partial = File(directory, "$key.part")
        val file = File(directory, "$key.mp3")
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = true
            }
            if (connection.responseCode !in 200..299) {
                Log.w(TAG, "prefetch refused for ${connection.responseCode}: $url")
                return@withContext null
            }
            connection.inputStream.use { input ->
                partial.outputStream().use { output -> input.copyTo(output) }
            }
            // Renamed only once it is whole, so a half file can never be played as an ayah.
            if (!partial.renameTo(file)) {
                partial.delete()
                return@withContext null
            }
            trim()
            file
        } catch (failure: Exception) {
            Log.w(TAG, "prefetch failed: ${failure.message}")
            partial.delete()
            null
        } finally {
            connection?.disconnect()
        }
    }

    /** Drops the least recently used files so a long listen cannot fill the phone. */
    private fun trim() {
        val files = directory.listFiles()?.filter { it.extension == "mp3" } ?: return
        if (files.size <= limit) return
        files.sortedBy { it.lastModified() }
            .take(files.size - limit)
            .forEach { it.delete() }
    }

    private companion object {
        const val TAG = "RamadanPlayback"
        const val DIRECTORY = "quran-audio"
        const val MAX_FILES = 40
        const val CONNECT_TIMEOUT_MS = 8_000
        const val READ_TIMEOUT_MS = 15_000
    }
}
