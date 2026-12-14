package com.ramadanplus.data.api

import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.model.Conversation
import com.ramadanplus.data.model.Message
import com.ramadanplus.data.model.MessageMention
import com.ramadanplus.data.model.MessageReaction
import com.ramadanplus.data.model.Page
import com.ramadanplus.data.model.PinnedMessage
import com.ramadanplus.data.model.SearchHitMessage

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

    /**
     * `POST /users/lookup`: the person behind one exact E.164 number.
     *
     * The route is mounted on the deployed worker and answers 401 without a session, so it is a
     * session route and not a public directory. A number that is not on the service answers 404,
     * and so does a blocked or suspended account, which is deliberate: the route cannot be walked
     * to learn who exists. That is why the failure to show a person is "no account with this
     * number", never a different sentence for a blocked one.
     */
    suspend fun lookupByPhone(e164: String): DataResult<LookupPerson> =
        DataResult.Failure(DataError.NotConfigured("POST /users/lookup"))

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
     *
     * [mentions] are the members this message names, by id. They travel in the message's own
     * `metadata` map because the service has no first-class mentions field yet; the ids are the
     * reference, so renaming a member does not break the mention.
     */
    suspend fun send(
        conversationId: String,
        clientId: String,
        body: String,
        replyToMessageId: String? = null,
        mentions: List<MessageMention> = emptyList(),
    ): DataResult<Message>

    /** `POST /conversations/{id}/read` with the highest seq the user has seen. */
    suspend fun markRead(conversationId: String, upToSeq: Long): DataResult<Unit>

    /**
     * `POST /conversations/{id}/messages` with `type` set to one of [MEDIA_TYPES] and a
     * `media_id` the same user uploaded. [durationMs] rides along in `metadata` so the other side
     * can draw a voice note's length before it has downloaded anything.
     *
     * The same rules as [send] hold: the [clientId] is stable across retries, and the server
     * refuses a media type without a `media_id` it knows belongs to the sender.
     */
    suspend fun sendMedia(
        conversationId: String,
        clientId: String,
        type: String,
        mediaId: String,
        body: String? = null,
        replyToMessageId: String? = null,
        durationMs: Long? = null,
    ): DataResult<Message>

    /**
     * `GET /conversations/{id}/search?q=`: the conversation's own messages whose text matches.
     * Newest first, by `seq`, exactly like [messages]. The server matches from two characters up
     * and answers an empty page below that rather than searching the whole conversation.
     */
    suspend fun search(
        conversationId: String,
        query: String,
        limit: Int = DEFAULT_PAGE_SIZE,
    ): DataResult<Page<Message>>

    /**
     * `GET /search/messages`: every conversation in one call, newest hit first.
     *
     * Membership is the server's filter rather than a post-check, so a conversation this person
     * left or was removed from cannot appear, and an expired or deleted message is not a hit. A
     * query under two characters answers an empty page rather than an error, so the client checks
     * the length only to avoid a pointless call, not to handle a refusal.
     */
    suspend fun searchEverywhere(
        query: String,
        limit: Int = 20,
        cursor: String? = null,
    ): DataResult<Page<SearchHitMessage>> {
        return DataResult.Failure(DataError.Validation("searching every conversation is not available"))
    }

    /**
     * `POST /conversations/{id}/delivered`: the ids this device now holds. It is the sender's
     * only evidence that a message reached the other phone, and the server stores one receipt
     * per message per person.
     */
    suspend fun markDelivered(conversationId: String, messageIds: List<String>): DataResult<Unit>

    /** `DELETE /messages/{id}`: own message only, within 24 hours. */
    suspend fun deleteMessage(messageId: String): DataResult<Unit>

    /**
     * `GET /conversations/{id}/pins`: the live pins, newest first, at most four.
     *
     * A pin whose message has disappeared or been deleted drops out rather than showing as an empty
     * card.
     */
    suspend fun pins(conversationId: String): DataResult<List<PinnedMessage>> {
        return DataResult.Success(emptyList())
    }

    /**
     * `POST /conversations/{id}/pins`. `durationSeconds` is 0, 86400, 604800 (the server's default)
     * or 2592000; pinning the same message again replaces its pin and its expiry.
     *
     * A fifth live pin answers `409` and the oldest is never pushed out silently, so the screen has
     * to offer an unpin. A message that does not exist, was deleted or has disappeared is `404`.
     */
    suspend fun pin(
        conversationId: String,
        messageId: String,
        durationSeconds: Int? = null,
    ): DataResult<PinnedMessage> {
        return DataResult.Failure(DataError.Validation("pinning is not available"))
    }

    /** `DELETE /conversations/{id}/pins/{message_id}`: `204`, or `403` for a member in a group. */
    suspend fun unpin(conversationId: String, messageId: String): DataResult<Unit> {
        return DataResult.Failure(DataError.Validation("unpinning is not available"))
    }

    /**
     * `PUT /messages/{id}/reactions` with one emoji. One reaction per person per message: a second
     * emoji replaces the first, which is why this returns the message's reactions as the server now
     * counts them rather than nothing.
     */
    suspend fun setReaction(messageId: String, emoji: String): DataResult<List<MessageReaction>> =
        DataResult.Failure(DataError.NotConfigured("PUT /messages/{id}/reactions"))

    /**
     * `PUT /messages/{id}/star`: stars it for this account only. `DELETE` unstars it, and a `404`
     * there means it was not starred, which is the state the caller wanted - not an error.
     */
    suspend fun setStar(messageId: String, starred: Boolean): DataResult<Unit> =
        DataResult.Failure(DataError.NotConfigured("PUT /messages/{id}/star"))

    /**
     * `POST /reports`: files a report about a message or a person. `201` the first time, `200` with
     * `duplicate:true` when the same report already exists, and both are success.
     */
    suspend fun report(
        targetUserId: String,
        targetType: String,
        targetId: String,
        reason: String,
        note: String? = null,
    ): DataResult<Boolean> =
        DataResult.Failure(DataError.NotConfigured("POST /reports"))

    /** `DELETE /messages/{id}/reactions`: takes this account's reaction off. */
    suspend fun clearReaction(messageId: String): DataResult<Unit> =
        DataResult.Failure(DataError.NotConfigured("DELETE /messages/{id}/reactions"))

    /**
     * `POST /conversations/{id}/unread`: moves the read cursor back one message, so the count the
     * list already draws becomes one. There is no separate unread flag to keep in step.
     */
    suspend fun markUnread(conversationId: String): DataResult<Unit> =
        DataResult.Failure(DataError.NotConfigured("POST /conversations/{id}/unread"))

    /**
     * `DELETE /conversations/{id}`: removes the conversation for this account only. The messages are
     * kept, the other person still sees the thread, and the next incoming message brings it back.
     */
    suspend fun deleteConversation(conversationId: String): DataResult<Unit> =
        DataResult.Failure(DataError.NotConfigured("DELETE /conversations/{id}"))

    /**
     * `PATCH /conversations/{id}/settings`: mute, archive and pin in one call. An omitted field keeps
     * its value, so a screen that only flips mute does not silently unarchive the conversation.
     */
    suspend fun setSettings(
        conversationId: String,
        muted: Boolean? = null,
        archived: Boolean? = null,
        pinned: Boolean? = null,
    ): DataResult<Conversation> =
        DataResult.Failure(DataError.NotConfigured("PATCH /conversations/{id}/settings"))

    /** `GET /conversations?archived=1`: the archived section, which the default list leaves out. */
    suspend fun archivedConversations(cursor: String? = null): DataResult<Page<Conversation>> =
        DataResult.Failure(DataError.NotConfigured("GET /conversations?archived=1"))

    companion object {
        const val DEFAULT_PAGE_SIZE = 50
        const val MAX_PAGE_SIZE = 100

        const val TYPE_TEXT = "text"
        const val TYPE_IMAGE = "image"
        const val TYPE_VOICE = "voice"
        const val TYPE_STICKER = "sticker"

        /**
         * The three the server took live on 13 December: a video, and the two sealed kinds.
         *
         * A once-type is sealed at upload and reads back as `image_once`/`video_once`, never as a
         * plain image or video, so the client must send the type it means and not a flag.
         */
        const val TYPE_VIDEO = "video"
        const val TYPE_IMAGE_ONCE = "image_once"
        const val TYPE_VIDEO_ONCE = "video_once"

        /** The message types that carry media, and therefore need a `media_id` to be accepted. */
        val MEDIA_TYPES = setOf(TYPE_IMAGE, TYPE_VOICE, TYPE_STICKER, TYPE_VIDEO, TYPE_IMAGE_ONCE, TYPE_VIDEO_ONCE)

        /** The server stores at most this many delivery receipts in one call. */
        const val MAX_DELIVERED_IDS = 200
    }
}

/**
 * One person, as `POST /users/lookup` names them.
 *
 * [isSelf] is the number that owns the session: messaging it is a real conversation with yourself,
 * which the server supports and which the walk in `scripts/emulator-checks.sh` uses as its first
 * send. [isFriend] says whether the friends list already holds them; it does not gate a direct
 * conversation on the current server.
 */
data class LookupPerson(
    val userId: String,
    val displayName: String?,
    val isSelf: Boolean,
    val isFriend: Boolean,
)
