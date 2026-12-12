package com.ramadanplus.core.recitation

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** One word's slice of an ayah recording. [wordIndex] is 0-based inside the ayah. */
data class WordTiming(val wordIndex: Int, val startMs: Int, val endMs: Int)

/**
 * What one ayah needs in order to play: the audio and, when a source publishes them, the
 * word timings that let the screen follow the recitation word by word.
 *
 * [wordTimings] being empty is normal, not a failure: the screen then highlights the whole ayah.
 */
data class AyahAudio(
    val url: String,
    val wordTimings: List<WordTiming> = emptyList(),
)

/**
 * The single seam between the screen and the recitation sources.
 *
 * Everything word-level sits behind this interface on purpose: if Quran.com's timings disappear,
 * or the product becomes commercial and their non-commercial terms no longer fit, only this
 * implementation changes and the screen falls back to ayah-level highlighting.
 */
interface RecitationSource {
    /**
     * Where the ayah's audio is. Resolved on the device, so it never waits on the network.
     *
     * This is separate from [wordTimings] on purpose: the sound must be able to start while a
     * timing lookup is still in flight, and it must never depend on one finishing.
     */
    fun audioUrl(reciter: Reciter, surah: Int, ayah: Int): String

    /** Word timings for the ayah, or empty when the reciter has none or the lookup failed. */
    suspend fun wordTimings(reciter: Reciter, surah: Int, ayah: Int): List<WordTiming>

    /** Both, for a caller that wants them together. */
    suspend fun load(reciter: Reciter, surah: Int, ayah: Int): AyahAudio =
        AyahAudio(audioUrl(reciter, surah, ayah), wordTimings(reciter, surah, ayah))
}

/**
 * Loads per-ayah audio, and word timings where they exist.
 *
 * The audio location is resolved locally ([timingAudioUrl]), so playback never waits on a network
 * call to find the file. Quran.com is asked only for the segments, which are per-ayah data that
 * cannot be bundled; if that call fails the same recording still plays with no word timings, and
 * the screen falls back to highlighting the whole ayah.
 */
class NetworkRecitationSource(
    private val httpGet: (String) -> String = ::httpGetDefault,
) : RecitationSource {

    /**
     * Timings already fetched, most recently used last.
     *
     * A run through a surah asks for one ayah after another, and every repeat, every re-listen and
     * every skip back asks again for a verse whose segments cannot have changed. Without this the
     * app called quran.com once per ayah, forever, for data that is fixed.
     */
    private val timingCache = object : LinkedHashMap<String, List<WordTiming>>(64, 0.75f, true) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<String, List<WordTiming>>?,
        ): Boolean = size > MAX_CACHED_AYAHS
    }

    override fun audioUrl(reciter: Reciter, surah: Int, ayah: Int): String =
        reciter.ayahAudioUrl(surah, ayah)

    override suspend fun wordTimings(reciter: Reciter, surah: Int, ayah: Int): List<WordTiming> {
        val recitationId = reciter.quranComRecitationId ?: return emptyList()
        val key = "$recitationId:$surah:$ayah"
        synchronized(timingCache) { timingCache[key] }?.let { return it }
        val timings = try {
            parseTimings(httpGet("https://api.quran.com/api/v4/verses/by_key/$surah:$ayah?audio=$recitationId"))
        } catch (error: Exception) {
            // Not cached: a failure is a moment in time, and the next request may well work.
            return emptyList()
        }
        synchronized(timingCache) { timingCache[key] = timings }
        return timings
    }

    private fun parseTimings(body: String): List<WordTiming> {
        val audio = JSONObject(body).optJSONObject("verse")?.optJSONObject("audio") ?: return emptyList()
        val segments = audio.optJSONArray("segments") ?: JSONArray()
        return buildList {
            for (i in 0 until segments.length()) {
                val segment = segments.optJSONArray(i) ?: continue
                if (segment.length() < 4) continue
                val from = segment.optInt(0, -1)
                val to = segment.optInt(1, -1)
                val start = segment.optInt(2, -1)
                val end = segment.optInt(3, -1)
                if (from < 0 || to <= from || start < 0 || end <= start) continue
                for (word in from until to) add(WordTiming(word, start, end))
            }
        }
    }
}

private fun httpGetDefault(url: String): String {
    val connection = URL(url).openConnection() as HttpURLConnection
    return try {
        connection.connectTimeout = 4_000
        connection.readTimeout = 4_000
        connection.setRequestProperty("Accept", "application/json")
        connection.inputStream.bufferedReader().use { it.readText() }
    } finally {
        connection.disconnect()
    }
}

/** Enough ayahs of timings for a long surah plus its repeats, without growing without end. */
private const val MAX_CACHED_AYAHS = 300
