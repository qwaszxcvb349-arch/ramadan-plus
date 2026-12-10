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
    suspend fun load(reciter: Reciter, surah: Int, ayah: Int): AyahAudio
}

/**
 * Loads per-ayah audio, and word timings where they exist.
 *
 * For a reciter with [Reciter.quranComRecitationId] it asks Quran.com for the verse's audio and
 * segments, so the timings always belong to the recording being played. Any failure falls back to
 * the reciter's own per-ayah file with no timings, which is why the screen never depends on it.
 */
class NetworkRecitationSource(
    private val httpGet: (String) -> String = ::httpGetDefault,
) : RecitationSource {

    override suspend fun load(reciter: Reciter, surah: Int, ayah: Int): AyahAudio {
        val fallback = AyahAudio(reciter.audioUrl(globalAyahNumber(surah, ayah)))
        val recitationId = reciter.quranComRecitationId ?: return fallback
        return try {
            val body = httpGet("https://api.quran.com/api/v4/verses/by_key/$surah:$ayah?audio=$recitationId")
            parse(body) ?: fallback
        } catch (error: Exception) {
            fallback
        }
    }

    private fun parse(body: String): AyahAudio? {
        val audio = JSONObject(body).optJSONObject("verse")?.optJSONObject("audio") ?: return null
        val url = absoluteUrl(audio.optString("url")) ?: return null
        val segments = audio.optJSONArray("segments") ?: JSONArray()
        val timings = buildList {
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
        return AyahAudio(url, timings)
    }

    private fun absoluteUrl(raw: String): String? {
        if (raw.isBlank()) return null
        return when {
            raw.startsWith("https://") -> raw
            raw.startsWith("//") -> "https:$raw"
            else -> "https://audio.qurancdn.com/" + raw.trimStart('/')
        }
    }
}

private fun httpGetDefault(url: String): String {
    val connection = URL(url).openConnection() as HttpURLConnection
    return try {
        connection.connectTimeout = 10_000
        connection.readTimeout = 10_000
        connection.setRequestProperty("Accept", "application/json")
        connection.inputStream.bufferedReader().use { it.readText() }
    } finally {
        connection.disconnect()
    }
}
