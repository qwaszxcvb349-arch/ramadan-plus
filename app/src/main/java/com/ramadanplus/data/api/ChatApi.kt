package com.ramadanplus.data.api

import com.ramadanplus.data.DataResult
import com.ramadanplus.data.model.Conversation
import com.ramadanplus.data.model.Message
import com.ramadanplus.data.model.Page

/**
 * RAMADAN CHAT: conversations and messages.
 * Contract: section 6 of `API_SPECIFICATION.md`.
 *
 * Three rules the client cannot break without showing the user something false:
 * - order by [Message.seq]. It is per-conversation, gap-free and assigned by the server. The
 *   created_at timestamp comes from a device clock and is never the ordering key.
 * - a retry reuses the same [clientId], so a resend cannot create a duplicate message.
 * - unread counts and read positions come from the server; the app does not count them itself.
 *
 * There is no end-to-end encryption in v1: transport is TLS and bodies are encrypted at rest by
 * the provider. No screen may claim otherwise.
 */
interface ChatApi {

    /** `POST /conversations/direct`: idempotent, and `forbidden` unless the two are friends. */
    suspend fun directConversation(userId: String): DataResult<Conversation>

    /** `POST /conversations/group`: members only. */
    suspend fun groupConversation(groupId: String): DataResult<Conversation>

    /** `GET /conversations`, ordered by the last message time. */
    suspend fun conversations(cursor: String? = null): DataResult<Page<Conversation>>

    /** `GET /conversations/{id}`. */
    suspend fun conversation(conversationId: String): DataResult<Conversation>

    /**
     * `GET /conversations/{id}/messages`: newest first, [cursor] pages backwards in time.
     * The returned page keeps the server's order; it is not re-sorted here.
     */
    suspend fun messages(
        conversationId: String,
        cursor: String? = null,
        limit: Int = DEFAULT_PAGE_SIZE,
    ): DataResult<Page<Message>>

    /**
     * `POST /conversations/{id}/messages`. [clientId] is a UUID the app generates once per
     * message and keeps across retries; sending the same one twice returns the first message
     * with `200` instead of creating a second.
     */
    suspend fun send(
        conversationId: String,
        clientId: String,
        body: String,
        replyToMessageId: String? = null,
    ): DataResult<Message>

    /** `POST /conversations/{id}/read` with the highest seq the user has seen. */
    suspend fun markRead(conversationId: String, upToSeq: Long): DataResult<Unit>

    /** `DELETE /messages/{id}`: own message only, within 24 hours. */
    suspend fun deleteMessage(messageId: String): DataResult<Unit>

    companion object {
        const val DEFAULT_PAGE_SIZE = 50
        const val MAX_PAGE_SIZE = 100
    }
}
