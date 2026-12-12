package com.ramadanplus.data.api

import com.ramadanplus.data.DataResult

/**
 * A status as the server keeps it: text or a picture, alive for a day, seen or not.
 *
 * [expiresAt] is the server's own answer. The phone keeps it and shows it, but it does not compute
 * it: a phone whose clock is wrong would otherwise hide a live status or show a dead one.
 */
data class ServerStatus(
    val id: String,
    val userId: String,
    val kind: String,
    val body: String?,
    val mediaId: String?,
    val mediaUrl: String?,
    val createdAt: String?,
    val expiresAt: String?,
    val seen: Boolean,
    val seenCount: Int,
) {
    val isText: Boolean get() = kind == "text"
}

/** One author's statuses, as the tray draws them: a ring, a count, and the newest moment. */
data class StatusAuthor(
    val user: com.ramadanplus.data.model.PublicUser,
    val statuses: List<ServerStatus>,
    val unseenCount: Int,
    val latestAt: String?,
) {
    val hasUnseen: Boolean get() = unseenCount > 0
}

/**
 * The statuses endpoints, in the shapes the backend published on 2026-12-12.
 *
 * Every call here is the server's: expiry, the 24-hour window, the 30-posts-an-hour limit and who may
 * see a status are all decided there. The phone keeps a copy so the screen opens with something on
 * it, and marks what it has not managed to send yet.
 */
interface StatusApi {

    /** `POST /statuses` with `{"kind":"text","body":...}` or `{"kind":"image","media_id":...}`. */
    suspend fun postText(body: String): DataResult<ServerStatus>

    suspend fun postImage(mediaId: String): DataResult<ServerStatus>

    /** `GET /statuses`: every author at once, mine first, then the most recent. */
    suspend fun feed(): DataResult<List<StatusAuthor>>

    /** `GET /statuses/{userId}`: one author, oldest first. 404 for a stranger or a blocked pair. */
    suspend fun author(userId: String): DataResult<List<ServerStatus>>

    /** `POST /statuses/{statusId}/seen`: idempotent, safe on every open. */
    suspend fun markSeen(statusId: String): DataResult<Unit>

    /** `DELETE /statuses/{statusId}`: the picture goes with it, so the quota comes back. */
    suspend fun delete(statusId: String): DataResult<Unit>
}
