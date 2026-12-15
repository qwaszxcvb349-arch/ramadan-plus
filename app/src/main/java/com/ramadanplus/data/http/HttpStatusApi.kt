package com.ramadanplus.data.http

import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.ServerStatus
import com.ramadanplus.data.api.StatusApi
import com.ramadanplus.data.api.StatusAuthor
import com.ramadanplus.data.api.StatusViewer
import com.ramadanplus.data.json.JsonValue
import com.ramadanplus.data.json.array
import com.ramadanplus.data.json.boolean
import com.ramadanplus.data.json.int
import com.ramadanplus.data.json.jsonObject
import com.ramadanplus.data.json.jsonString
import com.ramadanplus.data.json.objectOrNull
import com.ramadanplus.data.json.requiredString
import com.ramadanplus.data.json.string
import com.ramadanplus.data.model.Page
import com.ramadanplus.data.model.PublicUser
import com.ramadanplus.data.net.ApiClient

/**
 * The statuses endpoints the backend published on 2026-12-12.
 *
 * Two shapes are read leniently and said so here rather than guessed silently:
 * - `GET /statuses/{user_id}` is documented as "one author, oldest first" without naming its
 *   envelope, so both a bare array and `{statuses:[...]}` / `{items:[...]}` are accepted. A reader
 *   that insisted on one of them would show an empty screen against a correct server.
 * - the single status returned by a post is read from the object itself or from `{status:{...}}`,
 *   because both are one line apart in a handler and only one of them is right.
 *
 * Everything else is the server's: expiry, the 24-hour window, the 30-posts-an-hour limit, who may
 * see a status, and what happens to a picture when its status is deleted.
 */
class HttpStatusApi(private val client: ApiClient) : StatusApi {

    override suspend fun postText(body: String): DataResult<ServerStatus> {
        val text = body.trim()
        if (text.isEmpty()) return DataResult.Failure(DataError.Validation("a status needs some text"))
        if (text.length > MAX_TEXT) {
            return DataResult.Failure(
                DataError.Validation("a status is at most $MAX_TEXT characters"),
            )
        }
        return client.post(
            "/statuses",
            jsonObject("kind" to jsonString(KIND_TEXT), "body" to jsonString(text)),
        ) { json -> readStatus(json.objectOrNull("status") ?: json) }
    }

    override suspend fun postImage(mediaId: String): DataResult<ServerStatus> {
        val id = mediaId.trim()
        if (id.isEmpty()) return DataResult.Failure(DataError.Validation("a media id is required"))
        return client.post(
            "/statuses",
            jsonObject("kind" to jsonString(KIND_IMAGE), "media_id" to jsonString(id)),
        ) { json -> readStatus(json.objectOrNull("status") ?: json) }
    }

    override suspend fun feed(): DataResult<List<StatusAuthor>> = client.get("/statuses") { json ->
        json.array("items").mapNotNull { item ->
            val user = item.objectOrNull("user")?.let { PublicUser.read(it) } ?: return@mapNotNull null
            StatusAuthor(
                user = user,
                statuses = item.array("statuses").map { readStatus(it) },
                unseenCount = item.int("unseen_count"),
                latestAt = item.string("latest_at"),
            )
        }
    }

    override suspend fun author(userId: String): DataResult<List<ServerStatus>> {
        badPathId(userId, "user id")?.let { return DataResult.Failure(it) }
        return client.get("/statuses/$userId") { json ->
            val list = when (json) {
                is JsonValue.Arr -> json.items
                else -> json.array("statuses").ifEmpty { json.array("items") }
            }
            list.map { readStatus(it) }
        }
    }

    override suspend fun viewers(
        statusId: String,
        cursor: String?,
        limit: Int,
    ): DataResult<Page<StatusViewer>> {
        badPathId(statusId, "status id")?.let { return DataResult.Failure(it) }
        val size = limit.coerceIn(1, MAX_VIEWERS)
        return client.get(
            "/statuses/$statusId/viewers",
            mapOf("limit" to size.toString(), "cursor" to cursor),
        ) { json ->
            val page = Page.read(json) { item ->
                val user = item.objectOrNull("user")?.let { PublicUser.read(it) } ?: return@read null
                StatusViewer(user = user, seenAt = item.string("seen_at"))
            }
            Page(page.items.filterNotNull(), page.nextCursor)
        }
    }

    override suspend fun markSeen(statusId: String): DataResult<Unit> {
        badPathId(statusId, "status id")?.let { return DataResult.Failure(it) }
        return client.post("/statuses/$statusId/seen", jsonObject()) { Unit }
    }

    override suspend fun delete(statusId: String): DataResult<Unit> {
        badPathId(statusId, "status id")?.let { return DataResult.Failure(it) }
        return client.delete("/statuses/$statusId")
    }

    private fun readStatus(json: JsonValue): ServerStatus = ServerStatus(
        id = json.requiredString("id"),
        userId = json.string("user_id") ?: "",
        kind = json.string("kind") ?: KIND_TEXT,
        body = json.string("body"),
        mediaId = json.string("media_id"),
        mediaUrl = json.string("media_url"),
        createdAt = json.string("created_at"),
        expiresAt = json.string("expires_at"),
        seen = json.boolean("seen"),
        seenCount = json.int("seen_count"),
    )

    private companion object {
        const val KIND_TEXT = "text"
        const val KIND_IMAGE = "image"

        /** The server's own cap; repeated here so a too-long status never leaves the phone. */
        const val MAX_TEXT = 700

        /** The viewers route defaults to 50 and refuses more than 200; ask for the default. */
        const val MAX_VIEWERS = 200
    }
}
