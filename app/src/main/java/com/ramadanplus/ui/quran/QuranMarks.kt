package com.ramadanplus.ui.quran

import android.content.Context
import com.ramadanplus.data.json.Json
import com.ramadanplus.data.json.JsonValue
import com.ramadanplus.data.json.array
import com.ramadanplus.data.json.int
import com.ramadanplus.data.json.jsonArray
import com.ramadanplus.data.json.jsonLong
import com.ramadanplus.data.json.jsonNumber
import com.ramadanplus.data.json.jsonObject
import com.ramadanplus.data.json.jsonString
import com.ramadanplus.data.json.long
import com.ramadanplus.data.json.string
import com.ramadanplus.data.json.toJsonString

/**
 * A bookmark on a verse, which is what a mushaf bookmark means when it is not just a page number.
 *
 * It carries the page as well, because that is how the reader opens it, and a label because the
 * owner asked for bookmarks and not for a list of numbers. [serverId] is set once the row exists on
 * the server: a mark with no id has not been uploaded yet and is retried, never dropped.
 */
data class VerseMark(
    val surah: Int,
    val ayah: Int,
    val page: Int,
    val label: String,
    val createdAt: Long,
    val serverId: String? = null,
)

/**
 * Reading and writing the marks as one JSON document, and the list rules that go with it.
 *
 * The rules live here, outside the store and outside the screen, because they are the part that
 * can be wrong in a way nobody sees: a bookmark added twice, a removed one coming back, a note
 * edit that keeps the old text. [QuranMarksCodec] is pure, so a plain JVM test can hold it to them.
 */
object QuranMarksCodec {

    const val MAX_LABEL_LENGTH = 100

    fun encodeMarks(marks: List<VerseMark>): String = jsonObject(
        "items" to jsonArray(
            marks.map { mark ->
                jsonObject(
                    "surah" to jsonNumber(mark.surah),
                    "ayah" to jsonNumber(mark.ayah),
                    "page" to jsonNumber(mark.page),
                    "label" to jsonString(mark.label),
                    "created_at" to jsonLong(mark.createdAt),
                    "server_id" to mark.serverId?.let { jsonString(it) },
                )
            },
        ),
    ).toJsonString()

    /**
     * Marks read back, skipping any row that is not a whole position.
     *
     * A stored document that cannot be parsed is an empty list rather than an exception: losing a
     * bookmark is bad, but a reader that will not open is worse. The caller keeps what it can.
     */
    fun decodeMarks(text: String?): List<VerseMark> {
        if (text.isNullOrBlank()) return emptyList()
        val parsed = try {
            Json.parse(text)
        } catch (_: Exception) {
            return emptyList()
        }
        return parsed.array("items").mapNotNull { row ->
            val surah = row.int("surah")
            val ayah = row.int("ayah")
            if (surah !in 1..114 || ayah < 1) return@mapNotNull null
            VerseMark(
                surah = surah,
                ayah = ayah,
                page = row.int("page"),
                label = row.string("label").orEmpty(),
                createdAt = row.long("created_at"),
                serverId = row.string("server_id"),
            )
        }
    }

    /**
     * Adds a mark, newest first, and never twice: the same verse marked again replaces the old row
     * and keeps its server id, so the screen cannot show one verse as two bookmarks.
     */
    fun addMark(existing: List<VerseMark>, mark: VerseMark): List<VerseMark> {
        val kept = existing.filterNot { it.surah == mark.surah && it.ayah == mark.ayah }
        val previousId = existing.firstOrNull { it.surah == mark.surah && it.ayah == mark.ayah }?.serverId
        val stored = mark.copy(serverId = mark.serverId ?: previousId)
        return (listOf(stored) + kept).sortedByDescending { it.createdAt }
    }

    fun removeMark(existing: List<VerseMark>, surah: Int, ayah: Int): List<VerseMark> =
        existing.filterNot { it.surah == surah && it.ayah == ayah }

    /** Remembers the server's id for a mark that was uploaded, so it is not uploaded twice. */
    fun attachServerId(
        existing: List<VerseMark>,
        surah: Int,
        ayah: Int,
        serverId: String,
    ): List<VerseMark> = existing.map { mark ->
        if (mark.surah == surah && mark.ayah == ayah && mark.serverId == null) {
            mark.copy(serverId = serverId)
        } else {
            mark
        }
    }

    /** Marks that exist only on this phone, oldest first, so they upload in the order they were made. */
    fun pending(existing: List<VerseMark>): List<VerseMark> =
        existing.filter { it.serverId == null }.sortedBy { it.createdAt }

}

/**
 * Where the marks live on this phone.
 *
 * The store is deliberately thin: every rule above is in [QuranMarksCodec], so the part that can
 * be tested without Android is the part that decides what a list looks like. What is left here is
 * one `SharedPreferences` file and the translation to and from it.
 *
 * Notes are not here: personal Quran notes are another developer's area, and two stores for one
 * feature would be two answers to the same question.
 */
class QuranMarksStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("quran_marks", Context.MODE_PRIVATE)

    fun marks(): List<VerseMark> = QuranMarksCodec.decodeMarks(prefs.getString(KEY_MARKS, null))

    /** Adds a mark for a verse and answers the list as it is now. */
    fun addMark(surah: Int, ayah: Int, page: Int, label: String, at: Long = System.currentTimeMillis()): List<VerseMark> {
        val clean = label.trim().take(QuranMarksCodec.MAX_LABEL_LENGTH)
        val next = QuranMarksCodec.addMark(
            marks(),
            VerseMark(surah = surah, ayah = ayah, page = page, label = clean, createdAt = at),
        )
        writeMarks(next)
        return next
    }

    fun removeMark(surah: Int, ayah: Int): List<VerseMark> {
        val next = QuranMarksCodec.removeMark(marks(), surah, ayah)
        writeMarks(next)
        return next
    }

    /** Keeps a mark the server already had, without uploading it again. */
    fun adoptServerMark(mark: VerseMark): List<VerseMark> {
        val next = QuranMarksCodec.addMark(marks(), mark)
        writeMarks(next)
        return next
    }

    fun attachServerId(surah: Int, ayah: Int, serverId: String): List<VerseMark> {
        val next = QuranMarksCodec.attachServerId(marks(), surah, ayah, serverId)
        writeMarks(next)
        return next
    }

    private fun writeMarks(marks: List<VerseMark>) {
        prefs.edit().putString(KEY_MARKS, QuranMarksCodec.encodeMarks(marks)).apply()
    }

    private companion object {
        const val KEY_MARKS = "marks"
    }
}
