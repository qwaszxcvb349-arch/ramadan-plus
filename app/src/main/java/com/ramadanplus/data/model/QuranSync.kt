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
