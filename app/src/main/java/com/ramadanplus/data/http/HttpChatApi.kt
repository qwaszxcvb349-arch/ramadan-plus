package com.ramadanplus.data.http

import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.ChatApi
import com.ramadanplus.data.json.jsonArray
import com.ramadanplus.data.json.jsonLong
import com.ramadanplus.data.json.JsonValue
import com.ramadanplus.data.json.array
import com.ramadanplus.data.json.jsonObject
import com.ramadanplus.data.json.jsonString
import com.ramadanplus.data.model.Conversation
import com.ramadanplus.data.model.Message
import com.ramadanplus.data.model.MessageMention
import com.ramadanplus.data.model.MessageReaction
import com.ramadanplus.data.model.Page
import com.ramadanplus.data.net.ApiClient

/**
 * The contract's chat endpoints (section 6).
 *
 * The page the server returns is passed through in the server's order, which is by `seq`. This
 * class never sorts messages and never fills in a `seq`: ordering is the server's job, and a
 * client that re-sorted by `created_at` would reorder a conversation whenever a phone clock drifted.
 */
class HttpChatApi(private val client: ApiClient) : ChatApi {

    override suspend fun directConversation(userId: String): DataResult<Conversation> {
        badPathId(userId, "user id")?.let { return DataResult.Failure(it) }
        return client.post("/conversations/direct", jsonObject("user_id" to jsonString(userId))) { json ->
            Conversation.read(json)
        }
    }

    override suspend fun groupConversation(groupId: String): DataResult<Conversation> {
        badPathId(groupId, "group id")?.let { return DataResult.Failure(it) }
        return client.post("/conversations/group", jsonObject("group_id" to jsonString(groupId))) { json ->
            Conversation.read(json)
        }
    }

    override suspend fun conversations(cursor: String?): DataResult<Page<Conversation>> =
        client.get("/conversations", mapOf("cursor" to cursor)) { json ->
            Page.read(json) { Conversation.read(it) }
        }

    override suspend fun conversation(conversationId: String): DataResult<Conversation> {
        badPathId(conversationId, "conversation id")?.let { return DataResult.Failure(it) }
        return client.get("/conversations/$conversationId") { json -> Conversation.read(json) }
    }

    override suspend fun messages(
        conversationId: String,
        cursor: String?,
        limit: Int,
    ): DataResult<Page<Message>> {
        badPathId(conversationId, "conversation id")?.let { return DataResult.Failure(it) }
        val size = limit.coerceIn(1, ChatApi.MAX_PAGE_SIZE)
        return client.get(
            "/conversations/$conversationId/messages",
            mapOf("cursor" to cursor, "limit" to size.toString()),
        ) { json -> Page.read(json) { Message.read(it) } }
    }

    override suspend fun send(
        conversationId: String,
        clientId: String,
        body: String,
        replyToMessageId: String?,
        mentions: List<MessageMention>,
    ): DataResult<Message> {
        badPathId(conversationId, "conversation id")?.let { return DataResult.Failure(it) }
        if (clientId.isBlank()) {
            // Without a stable client id a retry after a timeout would send the message twice.
            return DataResult.Failure(DataError.Validation("a client message id is required"))
        }
        if (body.isBlank()) return DataResult.Failure(DataError.Validation("a message cannot be empty"))
        return client.post(
            "/conversations/$conversationId/messages",
            jsonObject(
                "client_id" to jsonString(clientId),
                "type" to jsonString("text"),
                "body" to jsonString(body),
                "reply_to_message_id" to jsonString(replyToMessageId),
                "metadata" to mentionsMetadata(mentions),
            ),
        ) { json -> Message.read(json) }
    }

    /**
     * The mentions a message carries, in the one place the deployed service keeps them.
     *
     * The service stores a message's `metadata` map and returns it verbatim; it has no first-class
     * `mentions` field (checked against the live endpoint: a top-level `mentions` array is dropped
     * silently). Each entry carries the member's id, which is the reference that survives a rename,
     * and the name that was written into the body, which is what the bubble marks. Null when there
     * is nothing to mention, so an ordinary message still carries no metadata at all.
     */
    private fun mentionsMetadata(mentions: List<MessageMention>): JsonValue? {
        if (mentions.isEmpty()) return null
        return jsonObject(
            "mentions" to jsonArray(
                mentions.map { mention ->
                    jsonObject(
                        "id" to jsonString(mention.userId),
                        "name" to jsonString(mention.name),
                    )
                },
            ),
        )
    }

    override suspend fun sendMedia(
        conversationId: String,
        clientId: String,
        type: String,
        mediaId: String,
        body: String?,
        replyToMessageId: String?,
        durationMs: Long?,
    ): DataResult<Message> {
        badPathId(conversationId, "conversation id")?.let { return DataResult.Failure(it) }
        if (clientId.isBlank()) {
            // Without a stable client id a retry after a timeout would upload and send twice.
            return DataResult.Failure(DataError.Validation("a client message id is required"))
        }
        if (type !in ChatApi.MEDIA_TYPES) {
            return DataResult.Failure(DataError.Validation("$type is not a media message type"))
        }
        badPathId(mediaId, "media id")?.let { return DataResult.Failure(it) }
        val text = body?.trim()?.takeIf { it.isNotEmpty() }
        return client.post(
            "/conversations/$conversationId/messages",
            jsonObject(
                "client_id" to jsonString(clientId),
                "type" to jsonString(type),
                "media_id" to jsonString(mediaId),
                "body" to jsonString(text),
                "reply_to_message_id" to jsonString(replyToMessageId),
                // A voice note's length is the one thing the other side needs before the bytes
                // arrive, so it travels with the message rather than after a download.
                "metadata" to jsonObject("duration_ms" to durationMs?.let { jsonLong(it) }),
            ),
        ) { json -> Message.read(json) }
    }

    override suspend fun search(
        conversationId: String,
        query: String,
        limit: Int,
    ): DataResult<Page<Message>> {
        badPathId(conversationId, "conversation id")?.let { return DataResult.Failure(it) }
        val q = query.trim()
        // The server searches from two characters up and answers an empty page below that, so a
        // one-letter query is answered here instead of costing a round trip.
        if (q.length < 2) return DataResult.Success(Page(emptyList(), nextCursor = null))
        val size = limit.coerceIn(1, ChatApi.MAX_PAGE_SIZE)
        return client.get(
            "/conversations/$conversationId/search",
            mapOf("q" to q, "limit" to size.toString()),
        ) { json -> Page.read(json) { Message.read(it) } }
    }

    override suspend fun markDelivered(
        conversationId: String,
        messageIds: List<String>,
    ): DataResult<Unit> {
        badPathId(conversationId, "conversation id")?.let { return DataResult.Failure(it) }
        val ids = messageIds.filter { it.isNotBlank() }.distinct().take(ChatApi.MAX_DELIVERED_IDS)
        // Nothing to report is not a failure, and it is not a request either.
        if (ids.isEmpty()) return DataResult.Success(Unit)
        return client.post(
            "/conversations/$conversationId/delivered",
            jsonObject("message_ids" to jsonArray(ids.map { jsonString(it) })),
        ) { Unit }
    }

    override suspend fun markRead(conversationId: String, upToSeq: Long): DataResult<Unit> {
        badPathId(conversationId, "conversation id")?.let { return DataResult.Failure(it) }
        if (upToSeq < 0) return DataResult.Failure(DataError.Validation("a read position cannot be negative"))
        return client.post(
            "/conversations/$conversationId/read",
            jsonObject("up_to_seq" to jsonLong(upToSeq)),
        ) { Unit }
    }

    override suspend fun deleteMessage(messageId: String): DataResult<Unit> {
        badPathId(messageId, "message id")?.let { return DataResult.Failure(it) }
        return client.delete("/messages/$messageId")
    }

    override suspend fun setReaction(messageId: String, emoji: String): DataResult<List<MessageReaction>> {
        badPathId(messageId, "message id")?.let { return DataResult.Failure(it) }
        return client.put("/messages/$messageId/reactions", jsonObject("emoji" to jsonString(emoji))) { json ->
            json.array("reactions").map { MessageReaction.read(it) }
        }
    }

    override suspend fun clearReaction(messageId: String): DataResult<Unit> {
        badPathId(messageId, "message id")?.let { return DataResult.Failure(it) }
        return client.delete("/messages/$messageId/reactions")
    }

    override suspend fun markUnread(conversationId: String): DataResult<Unit> {
        badPathId(conversationId, "conversation id")?.let { return DataResult.Failure(it) }
        return client.post("/conversations/$conversationId/unread", jsonObject()) { Unit }
    }

    override suspend fun deleteConversation(conversationId: String): DataResult<Unit> {
        badPathId(conversationId, "conversation id")?.let { return DataResult.Failure(it) }
        return client.delete("/conversations/$conversationId")
    }

    override suspend fun setSettings(
        conversationId: String,
        muted: Boolean?,
        archived: Boolean?,
        pinned: Boolean?,
    ): DataResult<Conversation> {
        badPathId(conversationId, "conversation id")?.let { return DataResult.Failure(it) }
        val body = jsonObject(
            "muted" to muted?.let { JsonValue.Bool(it) },
            "archived" to archived?.let { JsonValue.Bool(it) },
            "pinned" to pinned?.let { JsonValue.Bool(it) },
        )
        return client.patch("/conversations/$conversationId/settings", body) { json ->
            Conversation.read(json)
        }
    }

    override suspend fun archivedConversations(cursor: String?): DataResult<Page<Conversation>> =
        client.get("/conversations", mapOf("archived" to "1", "cursor" to cursor)) { json ->
            Page.read(json) { Conversation.read(it) }
        }
}
