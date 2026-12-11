package com.ramadanplus.data.model

import com.ramadanplus.data.json.JsonValue
import com.ramadanplus.data.json.array
import com.ramadanplus.data.json.boolean
import com.ramadanplus.data.json.int
import com.ramadanplus.data.json.intOrNull
import com.ramadanplus.data.json.string

/**
 * `GET /quran/progress` and the answer to `PUT /quran/progress`.
 *
 * The server keeps one row per account and refuses to overwrite a newer one: when the stored
 * `client_updated_at` is later than the one being sent it answers the stored row with
 * `stale: true`. That is the whole conflict rule, and it is the client's job to honour it rather
 * than to overwrite the other phone's place.
 */
data class QuranProgress(
    val surah: Int?,
    val ayah: Int?,
    val page: Int?,
    val juz: Int?,
    val clientUpdatedAt: String?,
    val stale: Boolean = false,
) {
    val hasPosition: Boolean get() = surah != null && ayah != null

    companion object {
        fun read(json: JsonValue): QuranProgress = QuranProgress(
            surah = json.intOrNull("surah"),
            ayah = json.intOrNull("ayah"),
            page = json.intOrNull("page"),
            juz = json.intOrNull("juz"),
            clientUpdatedAt = json.string("client_updated_at"),
            stale = json.boolean("stale"),
        )
    }
}

/** One row of `GET /quran/bookmarks`. [id] is the server's, and is null until a row is stored. */
data class QuranBookmark(
    val id: String?,
    val surah: Int,
    val ayah: Int,
    val page: Int,
    val label: String?,
    val createdAt: String?,
) {
    companion object {
        fun read(json: JsonValue): QuranBookmark = QuranBookmark(
            id = json.string("id"),
            surah = json.int("surah"),
            ayah = json.int("ayah"),
            page = json.int("page"),
            label = json.string("label"),
            createdAt = json.string("created_at"),
        )
    }
}

/** `POST /quran/share`: the message the server wrote into the conversation. */
data class QuranShareReceipt(val messageId: String, val conversationId: String) {
    companion object {
        fun read(json: JsonValue): QuranShareReceipt = QuranShareReceipt(
            messageId = json.string("message_id").orEmpty(),
            conversationId = json.string("conversation_id").orEmpty(),
        )
    }
}

/**
 * One member's share of a group khatma: a page range, and how many of those pages they have read.
 *
 * The server hands out whole ranges over the 604 pages and caps a reported count at the range, so
 * the app must never promise more than the range holds.
 */
data class GroupKhatmaAssignment(
    val userId: String,
    val displayName: String,
    val fromPage: Int,
    val toPage: Int,
    val pagesRead: Int,
) {
    val pageCount: Int get() = (toPage - fromPage + 1).coerceAtLeast(0)
    val done: Boolean get() = pageCount > 0 && pagesRead >= pageCount
    val remaining: Int get() = (pageCount - pagesRead).coerceAtLeast(0)

    /** The page this member reads next, or the last page of the range when the range is done. */
    val nextPage: Int get() = (fromPage + pagesRead).coerceIn(fromPage, toPage)

    companion object {
        fun read(json: JsonValue): GroupKhatmaAssignment = GroupKhatmaAssignment(
            userId = json.string("user_id").orEmpty(),
            displayName = json.string("display_name").orEmpty(),
            fromPage = json.int("from_page"),
            toPage = json.int("to_page"),
            pagesRead = json.int("pages_read"),
        )
    }
}

/** `GET /groups/{id}/khatma`: the group's plan, its members' ranges and the pages read so far. */
data class GroupKhatma(
    val id: String,
    val groupId: String,
    val totalPages: Int,
    val pagesRead: Int,
    val assignments: List<GroupKhatmaAssignment>,
    val createdAt: String?,
) {
    fun mine(userId: String): GroupKhatmaAssignment? = assignments.firstOrNull { it.userId == userId }

    /** Whole percent of the plan read, so a progress bar and its label agree. */
    val percent: Int get() = if (totalPages <= 0) 0 else ((pagesRead * 100) / totalPages).coerceIn(0, 100)

    companion object {
        fun read(json: JsonValue): GroupKhatma = GroupKhatma(
            id = json.string("id").orEmpty(),
            groupId = json.string("group_id").orEmpty(),
            totalPages = json.int("total_pages", 604),
            pagesRead = json.int("pages_read"),
            assignments = json.array("assignments").map { GroupKhatmaAssignment.read(it) },
            createdAt = json.string("created_at"),
        )
    }
}
