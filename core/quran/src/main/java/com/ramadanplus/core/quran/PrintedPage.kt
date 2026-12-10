package com.ramadanplus.core.quran

import org.json.JSONObject

/** One word of a printed line. [isAyahEnd] marks the number that closes an ayah. */
data class PrintedWord(
    val text: String,
    val surah: Int,
    val ayah: Int,
    val position: Int,
    val isAyahEnd: Boolean,
)

/** A printed mushaf page: the lines exactly as the Madani mushaf breaks them, keyed by line number. */
data class PrintedPage(val page: Int, val lines: Map<Int, List<PrintedWord>>) {
    /** Printed pages are 15 lines; a line with no words is a surah header or basmala slot. */
    companion object {
        const val LINES = 15
    }
}

/**
 * Reads the page JSON of /verses/by_page (mushaf=5, words=true, word_fields=text_qpc_hafs,line_number).
 * Returns null when the body does not have the shape, so a bad response falls back to the Tanzil
 * view instead of drawing a broken page.
 */
object PrintedPageParser {
    fun parse(page: Int, body: String): PrintedPage? {
        val verses = try {
            JSONObject(body).optJSONArray("verses")
        } catch (failure: Exception) {
            null
        } ?: return null
        val lines = sortedMapOf<Int, MutableList<PrintedWord>>()
        for (v in 0 until verses.length()) {
            val verse = verses.getJSONObject(v)
            val key = verse.optString("verse_key")
            val parts = key.split(":")
            val surah = parts.getOrNull(0)?.toIntOrNull() ?: return null
            val ayah = parts.getOrNull(1)?.toIntOrNull() ?: return null
            val words = verse.optJSONArray("words") ?: return null
            for (w in 0 until words.length()) {
                val word = words.getJSONObject(w)
                val line = word.optInt("line_number", -1)
                val text = word.optString("text_qpc_hafs", "")
                if (line !in 1..PrintedPage.LINES || text.isEmpty()) return null
                lines.getOrPut(line) { mutableListOf() } += PrintedWord(
                    text = text,
                    surah = surah,
                    ayah = ayah,
                    position = word.optInt("position", w + 1),
                    isAyahEnd = word.optString("char_type_name") == "end",
                )
            }
        }
        if (lines.isEmpty()) return null
        return PrintedPage(page, lines)
    }
}
