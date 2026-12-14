package com.ramadanplus.data.http

import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.ChatApi
import com.ramadanplus.data.api.LookupPerson
import com.ramadanplus.data.json.JsonValue
import com.ramadanplus.data.json.array
import com.ramadanplus.data.json.boolean
import com.ramadanplus.data.json.jsonArray
import com.ramadanplus.data.json.jsonLong
import com.ramadanplus.data.json.jsonNumber
import com.ramadanplus.data.json.jsonObject
import com.ramadanplus.data.json.jsonString
import com.ramadanplus.data.json.requiredString
import com.ramadanplus.data.json.string
import com.ramadanplus.data.model.Conversation
import com.ramadanplus.data.model.Message
import com.ramadanplus.data.model.SearchHitMessage
import com.ramadanplus.data.model.MessageMention
import com.ramadanplus.data.model.MessageReaction
import com.ramadanplus.data.model.Page
import com.ramadanplus.data.model.PinnedMessage
import com.ramadanplus.data.net.ApiClient

/**
 * The contract's chat endpoints (section 6).
 *
 * The page the server returns is passed through in the server's order, which is by `seq`. This
 * class never sorts messages and never fills in a `seq`: ordering is the server's job, and a
 * client that re-sorted by `created_at` would reorder a conversation whenever a phone clock drifted.
 */
/** The server takes at most fifty hits per page on the cross-conversation search. */
private const val MAX_EVERYWHERE_LIMIT = 50

class HttpChatApi(private val client: ApiClient) : ChatApi {

    override suspend fun directConversation(userId: String): DataResult<Conversation> {
        badPathId(userId, "user id")?.let { return DataResult.Failure(it) }
        return client.post("/conversations/direct", jsonObject("user_id" to jsonString(userId))) { json ->
            Conversation.read(json)
        }
    }

    /**
     * `POST /users/lookup` with the number as the body. Nothing is inferred from the response: an
     * absent user id is a failure, not an empty person.
     */
    override suspend fun lookupByPhone(e164: String): DataResult<LookupPerson> {
        if (e164.length < 8 || !e164.startsWith("+") || e164.drop(1).any { !it.isDigit() }) {
            return DataResult.Failure(DataError.Validation("a phone number must be in E.164 form"))
        }
        return client.post("/users/lookup", jsonObject("phone" to jsonString(e164))) { json ->
            LookupPerson(
                // Required, so a response without one is malformed rather than an empty person.
                userId = json.requiredString("user_id"),
                displayName = json.string("display_name"),
                isSelf = json.boolean("is_self"),
                isFriend = json.boolean("is_friend"),
            )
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
                "mentions" to mentionsField(mentions),
            ),
        ) { json -> Message.read(json) }
    }

    /**
     * The mentions a message carries: member ids, and nothing else.
     *
     * The service takes ids, drops any that is not a member of the conversation, keeps the first
     * twenty and answers with the ones it kept - so the response, not this request, is what the
     * thread draws. The name is not sent: the server already knows it, and a name sent from here
     * would be a copy that goes stale the moment that member renames themselves.
     */
    private fun mentionsField(mentions: List<MessageMention>): JsonValue? {
        if (mentions.isEmpty()) return null
        return jsonArray(mentions.map { mention -> jsonString(mention.userId) })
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

    override suspend fun searchEverywhere(
        query: String,
        limit: Int,
        cursor: String?,
    ): DataResult<Page<SearchHitMessage>> {
        val q = query.trim()
        // The server answers an empty page below two characters; asking would cost a round trip to
        // be told what is already known.
        if (q.length < 2) return DataResult.Success(Page(emptyList(), nextCursor = null))
        val size = limit.coerceIn(1, MAX_EVERYWHERE_LIMIT)
        return client.get(
            "/search/messages",
            mapOf("q" to q, "limit" to size.toString(), "cursor" to cursor),
        ) { json ->
            val page = Page.read(json) { SearchHitMessage.read(it) }
            Page(page.items.filterNotNull(), page.nextCursor)
        }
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

    override suspend fun pins(conversationId: String): DataResult<List<PinnedMessage>> {
        badPathId(conversationId, "conversation id")?.let { return DataResult.Failure(it) }
        return client.get("/conversations/$conversationId/pins") { json ->
            json.array("items").mapNotNull { PinnedMessage.read(it) }
        }
    }

    override suspend fun pin(
        conversationId: String,
        messageId: String,
        durationSeconds: Int?,
    ): DataResult<PinnedMessage> {
        badPathId(conversationId, "conversation id")?.let { return DataResult.Failure(it) }
        badPathId(messageId, "message id")?.let { return DataResult.Failure(it) }
        val body = buildMap<String, JsonValue> {
            put("message_id", jsonString(messageId))
            // Omitted means the server's own default of seven days; sending a number we invented
            // would silently choose a different lifetime.
            durationSeconds?.let { put("duration_seconds", jsonNumber(it)) }
        }
        return client.post("/conversations/$conversationId/pins", JsonValue.Obj(body)) { json ->
            PinnedMessage.read(json) ?: PinnedMessage(
                message = Message(
                    id = messageId,
                    conversationId = conversationId,
                    seq = 0,
                    senderId = "",
                    senderName = "",
                    type = "text",
                    body = null,
                    replyToMessageId = null,
                    state = "sent",
                    createdAt = "",
                    deletedAt = null,
                ),
                pinnedAt = json.string("pinned_at"),
                expiresAt = json.string("expires_at"),
                pinnedBy = null,
            )
        }
    }

    override suspend fun unpin(conversationId: String, messageId: String): DataResult<Unit> {
        badPathId(conversationId, "conversation id")?.let { return DataResult.Failure(it) }
        badPathId(messageId, "message id")?.let { return DataResult.Failure(it) }
        return client.delete("/conversations/$conversationId/pins/$messageId")
    }

    override suspend fun setReaction(messageId: String, emoji: String): DataResult<List<MessageReaction>> {
        badPathId(messageId, "message id")?.let { return DataResult.Failure(it) }
        return client.put("/messages/$messageId/reactions", jsonObject("emoji" to jsonString(emoji))) { json ->
            json.array("reactions").map { MessageReaction.read(it) }
        }
    }

    override suspend fun setStar(messageId: String, starred: Boolean): DataResult<Unit> {
        badPathId(messageId, "message id")?.let { return DataResult.Failure(it) }
        return if (starred) {
            client.put("/messages/$messageId/star", jsonObject()) { Unit }
        } else {
            // A 404 here is "it was not starred", which is the state the caller asked for.
            when (val result = client.delete("/messages/$messageId/star")) {
                is DataResult.Success -> result
                is DataResult.Failure -> {
                    // 404 arrives either as NotFound or as Server(404); both mean "not starred".
                    val error = result.error
                    val notFound = error is DataError.NotFound ||
                        (error is DataError.Server && error.statusCode == 404)
                    if (notFound) DataResult.Success(Unit) else result
                }
            }
        }
    }

    override suspend fun report(
        targetUserId: String,
        targetType: String,
        targetId: String,
        reason: String,
        note: String?,
    ): DataResult<Boolean> {
        val fields = mutableListOf<Pair<String, JsonValue?>>(
            "target_user_id" to jsonString(targetUserId),
            "target_type" to jsonString(targetType),
            "target_id" to jsonString(targetId),
            "reason" to jsonString(reason),
        )
        if (!note.isNullOrBlank()) fields.add("note" to jsonString(note))
        return client.post("/reports", jsonObject(*fields.toTypedArray())) { json ->
            json.boolean("duplicate")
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
