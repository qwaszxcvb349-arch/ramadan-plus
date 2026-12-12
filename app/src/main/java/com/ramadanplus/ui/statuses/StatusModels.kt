package com.ramadanplus.ui.statuses

import org.json.JSONArray
import org.json.JSONObject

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

    fun encode(posts: List<StatusPost>): String {
        val array = JSONArray()
        posts.forEach { post ->
            array.put(
                JSONObject().apply {
                    put("id", post.id)
                    put("authorId", post.authorId)
                    put("authorName", post.authorName)
                    put("text", post.text)
                    put("imageUri", post.imageUri ?: JSONObject.NULL)
                    put("createdAtMs", post.createdAtMs)
                    put("seenAtMs", post.seenAtMs ?: JSONObject.NULL)
                    put("mine", post.mine)
                    put("uploaded", post.uploaded)
                },
            )
        }
        return array.toString()
    }

    fun decode(raw: String?): List<StatusPost> {
        if (raw.isNullOrBlank()) return emptyList()
        val array = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        return (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            val id = item.optString("id").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val authorId = item.optString("authorId").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val createdAt = item.optLong("createdAtMs", 0L).takeIf { it > 0L } ?: return@mapNotNull null
            StatusPost(
                id = id,
                authorId = authorId,
                authorName = item.optString("authorName"),
                text = item.optString("text"),
                imageUri = item.optString("imageUri").takeIf { it.isNotBlank() && it != "null" },
                createdAtMs = createdAt,
                seenAtMs = item.optLong("seenAtMs", 0L).takeIf { it > 0L },
                mine = item.optBoolean("mine", false),
                uploaded = item.optBoolean("uploaded", false),
            )
        }
    }
}
