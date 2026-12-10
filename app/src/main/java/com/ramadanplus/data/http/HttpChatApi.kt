package com.ramadanplus.data.http

import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.ChatApi
import com.ramadanplus.data.json.jsonLong
import com.ramadanplus.data.json.jsonObject
import com.ramadanplus.data.json.jsonString
import com.ramadanplus.data.model.Conversation
import com.ramadanplus.data.model.Message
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
            ),
        ) { json -> Message.read(json) }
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
}
