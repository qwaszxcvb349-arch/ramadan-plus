package com.ramadanplus.ui.statuses

import com.ramadanplus.data.json.Json
import com.ramadanplus.data.json.JsonValue
import com.ramadanplus.data.json.boolean
import com.ramadanplus.data.json.jsonArray
import com.ramadanplus.data.json.jsonBool
import com.ramadanplus.data.json.jsonLong
import com.ramadanplus.data.json.jsonObject
import com.ramadanplus.data.json.jsonString
import com.ramadanplus.data.json.long
import com.ramadanplus.data.json.string
import com.ramadanplus.data.json.toJsonString

/**
 * One status: a line of text, and later a picture, that friends can see for a day.
 *
 * [mine] is what separates "posted from this phone" from "came from a friend": the first can be
 * written, deleted and seen to fail to upload here; the second can only be read, because the phone
 * never holds anybody else's picture.
 *
 * [uploaded] is not decoration. A status written with no connection is kept and shown to its author,
 * marked as not yet sent, and only becomes a friend's business once the server has it - which is the
 * same rule the rest of the app follows: the phone is usable offline and says what has not reached
 * the server yet.
 */
data class StatusPost(
    val id: String,
    val authorId: String,
    val authorName: String,
    val text: String,
    val imageUri: String? = null,
    val createdAtMs: Long,
    val seenAtMs: Long? = null,
    val mine: Boolean = false,
    val uploaded: Boolean = false,
) {
    val isText: Boolean get() = text.isNotBlank()
    val isPicture: Boolean get() = !imageUri.isNullOrBlank()
}

/** A status lives for a day, counted from the moment it was written. */
object StatusExpiry {
    const val LIFETIME_MS: Long = 24L * 60L * 60L * 1000L

    fun isLive(post: StatusPost, nowMs: Long): Boolean =
        nowMs - post.createdAtMs in 0 until LIFETIME_MS

    fun live(posts: List<StatusPost>, nowMs: Long): List<StatusPost> =
        posts.filter { isLive(it, nowMs) }
}

/**
 * The statuses of one person, newest first, as the viewer steps through them.
 *
 * The viewer walks a person's statuses in order and then moves to the next person, which is the shape
 * everybody already knows; keeping the grouping here rather than in the screen means the order is
 * testable without a device.
 */
data class StatusTray(
    val authorId: String,
    val authorName: String,
    val posts: List<StatusPost>,
) {
    val hasUnseen: Boolean get() = posts.any { it.seenAtMs == null && !it.mine }
    val newestAtMs: Long get() = posts.maxOfOrNull { it.createdAtMs } ?: 0L
}

/** Groups a flat list into one tray per author: mine first, then whoever posted most recently. */
fun statusTrays(posts: List<StatusPost>): List<StatusTray> =
    posts.groupBy { it.authorId }
        .map { (authorId, group) ->
            StatusTray(
                authorId = authorId,
                authorName = group.first().authorName,
                posts = group.sortedBy { it.createdAtMs },
            )
        }
        .sortedWith(
            compareByDescending<StatusTray> { it.posts.any { post -> post.mine } }
                .thenByDescending { it.newestAtMs },
        )

/**
 * The stored form, in one place so a change to the shape is a change to one function.
 *
 * A status that cannot be read back is dropped rather than half-restored: a status with no author or
 * no time is not a status, and inventing one would put a stranger's name on the screen.
 */
object StatusCodec {

    fun encode(posts: List<StatusPost>): String = jsonArray(
        posts.map { post ->
            jsonObject(
                "id" to jsonString(post.id),
                "authorId" to jsonString(post.authorId),
                "authorName" to jsonString(post.authorName),
                "text" to jsonString(post.text),
                "imageUri" to post.imageUri?.let { jsonString(it) },
                "createdAtMs" to jsonLong(post.createdAtMs),
                "seenAtMs" to post.seenAtMs?.let { jsonLong(it) },
                "mine" to jsonBool(post.mine),
                "uploaded" to jsonBool(post.uploaded),
            )
        },
    ).toJsonString()

    fun decode(raw: String?): List<StatusPost> {
        if (raw.isNullOrBlank()) return emptyList()
        val array = Json.parseOrNull(raw) as? JsonValue.Arr ?: return emptyList()
        return array.items.mapNotNull { item ->
            val id = item.string("id")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val authorId = item.string("authorId")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val createdAt = item.long("createdAtMs").takeIf { it > 0L } ?: return@mapNotNull null
            StatusPost(
                id = id,
                authorId = authorId,
                authorName = item.string("authorName") ?: "",
                text = item.string("text") ?: "",
                imageUri = item.string("imageUri")?.takeIf { it.isNotBlank() },
                createdAtMs = createdAt,
                seenAtMs = item.long("seenAtMs").takeIf { it > 0L },
                mine = item.boolean("mine"),
                uploaded = item.boolean("uploaded"),
            )
        }
    }
}
