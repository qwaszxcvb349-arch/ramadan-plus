package com.ramadanplus.data.fake

import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.ChatApi
import com.ramadanplus.data.api.GiftsApi
import com.ramadanplus.data.model.Conversation
import com.ramadanplus.data.model.GiftOffer
import com.ramadanplus.data.model.Message
import com.ramadanplus.data.model.AdminRights
import com.ramadanplus.data.model.PinnedMessage
import com.ramadanplus.data.model.SearchHitMessage
import com.ramadanplus.data.model.MessageMention
import com.ramadanplus.data.model.MessageReaction
import com.ramadanplus.data.model.MessageMedia
import com.ramadanplus.data.model.Page
import com.ramadanplus.data.model.UserGift

/**
 * The contract's chat behaviour, in memory.
 *
 * It keeps the two properties the app must never fake for itself: `seq` is assigned here, per
 * conversation and gap free, and the same `clientId` twice returns the first message instead of
 * creating a second one. A direct conversation is friends-only, and a non-member gets
 * `not_found` rather than a refusal that would confirm the conversation exists.
 */
internal class InMemoryChatApi(private val backend: InMemoryBackend) : ChatApi {

    override suspend fun directConversation(userId: String): DataResult<Conversation> =
        synchronized(backend.lock) {
            val me = backend.meOrNull() ?: return@synchronized unauthorized()
            if (userId == me) return@synchronized validation("a direct conversation needs another person")
            if (!backend.users.containsKey(userId)) return@synchronized notFound("user")
            if (!backend.areFriends(me, userId)) {
                return@synchronized forbidden("you can only message accepted friends")
            }
            val stored = backend.directConversationId(me, userId)?.let { backend.conversations.getValue(it) }
                ?: backend.createDirectConversation(me, userId)
            DataResult.Success(backend.conversationView(stored, me))
        }

    override suspend fun groupConversation(groupId: String): DataResult<Conversation> =
        synchronized(backend.lock) {
            val me = backend.meOrNull() ?: return@synchronized unauthorized()
            val group = backend.groupsById[groupId] ?: return@synchronized notFound("group")
            if (group.members.none { it.userId == me }) return@synchronized notFound("group")
            val stored = backend.conversations.values.firstOrNull { it.type == "group" && it.groupId == groupId }
                ?: return@synchronized notFound("conversation")
            DataResult.Success(backend.conversationView(stored, me))
        }

    override suspend fun conversations(cursor: String?): DataResult<Page<Conversation>> =
        synchronized(backend.lock) {
            val me = backend.meOrNull() ?: return@synchronized unauthorized()
            val mine = backend.conversations.values
                .filter { me in it.memberIds }
                .sortedByDescending { it.messages.lastOrNull()?.seq ?: 0L }
                .map { backend.conversationView(it, me) }
            DataResult.Success(Page(mine, nextCursor = null))
        }

    override suspend fun conversation(conversationId: String): DataResult<Conversation> =
        synchronized(backend.lock) {
            val me = backend.meOrNull() ?: return@synchronized unauthorized()
            val stored = backend.conversations[conversationId] ?: return@synchronized notFound("conversation")
            if (me !in stored.memberIds) return@synchronized notFound("conversation")
            DataResult.Success(backend.conversationView(stored, me))
        }

    override suspend fun messages(
        conversationId: String,
        cursor: String?,
        limit: Int,
    ): DataResult<Page<Message>> = synchronized(backend.lock) {
        val me = backend.meOrNull() ?: return@synchronized unauthorized()
        val stored = backend.conversations[conversationId] ?: return@synchronized notFound("conversation")
        if (me !in stored.memberIds) return@synchronized notFound("conversation")

        val before = cursor?.removePrefix(CURSOR_PREFIX)?.toLongOrNull()
        if (cursor != null && before == null) return@synchronized validation("that cursor is not valid")
        // A sender whose account is gone leaves a tombstone: the row keeps its seq and its place,
        // the body is null and there is no name. The real service does this with a left join, so the
        // fake does it here too - a message that vanished would make the thread lie about itself.
        // A message past its own `expires_at` is not returned at all: no tombstone, no text.
        val newestFirst = stored.messages
            .filterNot { backend.isExpired(it) }
            .sortedByDescending { it.seq }
            .map { it.tombstoned(backend.users) }
        val page = newestFirst.filter { before == null || it.seq < before }.take(limit.coerceIn(1, ChatApi.MAX_PAGE_SIZE))
        val oldestOnPage = page.lastOrNull()?.seq
        val hasMore = oldestOnPage != null && newestFirst.any { it.seq < oldestOnPage }
        DataResult.Success(
            Page(page, nextCursor = if (hasMore) CURSOR_PREFIX + oldestOnPage else null),
        )
    }

    override suspend fun send(
        conversationId: String,
        clientId: String,
        body: String,
        replyToMessageId: String?,
        mentions: List<MessageMention>,
    ): DataResult<Message> = synchronized(backend.lock) {
        val me = backend.meOrNull() ?: return@synchronized unauthorized()
        if (clientId.isBlank()) return@synchronized validation("a client message id is required")
        if (body.isBlank()) return@synchronized validation("a message cannot be empty")
        val stored = backend.conversations[conversationId] ?: return@synchronized notFound("conversation")
        if (me !in stored.memberIds) return@synchronized notFound("conversation")

        val key = "$conversationId|$clientId"
        backend.messageByClientId[key]?.let { existing ->
            // The same client id is the same message: a retry after a timeout must not duplicate it.
            return@synchronized DataResult.Success(existing)
        }
        if (stored.type == "direct") {
            val peer = stored.memberIds.firstOrNull { it != me }
            if (peer == null || !backend.areFriends(me, peer)) {
                return@synchronized forbidden("you can only message accepted friends")
            }
        }

        val message = Message(
            id = backend.nextId("msg"),
            conversationId = conversationId,
            seq = stored.nextSeq++,
            senderId = me,
            senderName = backend.users.getValue(me).displayName,
            type = "text",
            body = body,
            replyToMessageId = replyToMessageId,
            // The service drops a mention of somebody who is not in the conversation, and answers
            // with the name it holds rather than the one the sender typed.
            mentions = mentions
                .map { it.userId }
                .filter { it in stored.memberIds && backend.users.containsKey(it) }
                .distinct()
                .take(20)
                .map { MessageMention(it, backend.users.getValue(it).displayName) },
            state = "sent",
            createdAt = backend.now(),
            deletedAt = null,
            // The timer in force now, frozen onto this message. A group with no timer stamps null.
            expiresAt = stored.groupId
                ?.let { backend.groupsById[it]?.group?.disappearingSeconds }
                ?.takeIf { it > 0 }
                ?.let { backend.isoTimePlus(it) },
        )
        stored.messages += message
        backend.messageByClientId[key] = message
        DataResult.Success(message)
    }

    override suspend fun sendMedia(
        conversationId: String,
        clientId: String,
        type: String,
        mediaId: String,
        body: String?,
        replyToMessageId: String?,
        durationMs: Long?,
    ): DataResult<Message> = synchronized(backend.lock) {
        val me = backend.meOrNull() ?: return@synchronized unauthorized()
        if (clientId.isBlank()) return@synchronized validation("a client message id is required")
        if (type !in ChatApi.MEDIA_TYPES) return@synchronized validation("$type is not a media message type")
        if (mediaId.isBlank()) return@synchronized validation("this message type needs media_id")
        val stored = backend.conversations[conversationId] ?: return@synchronized notFound("conversation")
        if (me !in stored.memberIds) return@synchronized notFound("conversation")

        val key = "$conversationId|$clientId"
        backend.messageByClientId[key]?.let { existing -> return@synchronized DataResult.Success(existing) }
        if (stored.type == "direct") {
            val peer = stored.memberIds.firstOrNull { it != me }
            if (peer == null || !backend.areFriends(me, peer)) {
                return@synchronized forbidden("you can only message accepted friends")
            }
        }

        val message = Message(
            id = backend.nextId("msg"),
            conversationId = conversationId,
            seq = stored.nextSeq++,
            senderId = me,
            senderName = backend.users.getValue(me).displayName,
            type = type,
            body = body?.trim()?.takeIf { it.isNotEmpty() },
            media = MessageMedia(mediaId, "memory://media/$mediaId", type, null),
            durationMs = durationMs,
            replyToMessageId = replyToMessageId,
            state = "sent",
            createdAt = backend.now(),
            deletedAt = null,
        )
        stored.messages += message
        backend.messageByClientId[key] = message
        DataResult.Success(message)
    }

    override suspend fun search(
        conversationId: String,
        query: String,
        limit: Int,
    ): DataResult<Page<Message>> = synchronized(backend.lock) {
        val me = backend.meOrNull() ?: return@synchronized unauthorized()
        val stored = backend.conversations[conversationId] ?: return@synchronized notFound("conversation")
        if (me !in stored.memberIds) return@synchronized notFound("conversation")
        val q = query.trim()
        if (q.length < 2) return@synchronized DataResult.Success(Page(emptyList(), nextCursor = null))
        val hits = stored.messages
            .filter { !backend.isExpired(it) }
            .filter { it.deletedAt == null && it.body?.contains(q, ignoreCase = true) == true }
            .sortedByDescending { it.seq }
            .take(limit.coerceIn(1, ChatApi.MAX_PAGE_SIZE))
        DataResult.Success(Page(hits, nextCursor = null))
    }

    /**
     * `GET /search/messages` in the fake: every conversation this person is in, newest hit first.
     *
     * Membership is the filter here too - a conversation they left or were removed from is not in
     * their `conversations` map, so it cannot be searched - and an expired or deleted message is
     * skipped, because the real query skips it.
     */
    override suspend fun searchEverywhere(
        query: String,
        limit: Int,
        cursor: String?,
    ): DataResult<Page<SearchHitMessage>> = synchronized(backend.lock) {
        val me = backend.meOrNull() ?: return@synchronized unauthorized()
        val q = query.trim()
        if (q.length < 2) return@synchronized DataResult.Success(Page(emptyList(), nextCursor = null))
        val before = cursor?.removePrefix(CURSOR_PREFIX)?.toLongOrNull()
        if (cursor != null && before == null) return@synchronized validation("that cursor is not valid")

        val hits = backend.conversations.values
            .filter { me in it.memberIds }
            .flatMap { stored ->
                stored.messages
                    .filter { !backend.isExpired(it) }
                    .filter { it.deletedAt == null && it.body?.contains(q, ignoreCase = true) == true }
                    .map { message -> stored to message }
            }
            .sortedByDescending { (_, message) -> message.seq }
            .filter { (_, message) -> before == null || message.seq < before }

        val page = hits.take(limit.coerceIn(1, 50))
        val items = page.map { (stored, message) ->
            val body = message.body.orEmpty()
            val at = body.indexOf(q, ignoreCase = true)
            // The server brackets the match in its snippet; the fake does the same so the row that
            // draws it is exercised against the shape it will really get.
            val snippet = if (at < 0) body else {
                body.substring(0, at) + "[" + body.substring(at, at + q.length) + "]" +
                    body.substring(at + q.length)
            }
            SearchHitMessage(
                message = message,
                conversationId = stored.id,
                conversationType = stored.type,
                conversationName = if (stored.type == "group") {
                    stored.groupId?.let { backend.groupsById[it]?.group?.name }.orEmpty()
                } else {
                    stored.memberIds.firstOrNull { it != me }
                        ?.let { backend.users[it]?.displayName }.orEmpty()
                },
                conversationAvatarUrl = null,
                snippet = snippet,
            )
        }
        DataResult.Success(
            Page(items, nextCursor = if (hits.size > page.size) CURSOR_PREFIX + page.last().second.seq else null),
        )
    }

    override suspend fun markDelivered(
        conversationId: String,
        messageIds: List<String>,
    ): DataResult<Unit> = synchronized(backend.lock) {
        val me = backend.meOrNull() ?: return@synchronized unauthorized()
        val stored = backend.conversations[conversationId] ?: return@synchronized notFound("conversation")
        if (me !in stored.memberIds) return@synchronized notFound("conversation")
        DataResult.Success(Unit)
    }

    override suspend fun markRead(conversationId: String, upToSeq: Long): DataResult<Unit> =
        synchronized(backend.lock) {
            val me = backend.meOrNull() ?: return@synchronized unauthorized()
            val stored = backend.conversations[conversationId] ?: return@synchronized notFound("conversation")
            if (me !in stored.memberIds) return@synchronized notFound("conversation")
            val current = stored.lastRead[me] ?: 0L
            stored.lastRead[me] = maxOf(current, upToSeq)
            DataResult.Success(Unit)
        }

    override suspend fun setReaction(messageId: String, emoji: String): DataResult<List<MessageReaction>> =
        synchronized(backend.lock) {
            val me = backend.meOrNull() ?: return@synchronized unauthorized()
            val stored = backend.conversations.values.firstOrNull { it.messages.any { m -> m.id == messageId } }
                ?: return@synchronized notFound("message")
            val index = stored.messages.indexOfFirst { it.id == messageId }
            val message = stored.messages[index]
            val others = message.reactions.filter { it.emoji != emoji }
            val same = message.reactions.firstOrNull { it.emoji == emoji }
            val count = (same?.count ?: 0) + if (same?.mine == true) 0 else 1
            val updated = (others + MessageReaction(emoji, count, mine = true)).sortedBy { it.emoji }
            stored.messages[index] = message.copy(reactions = updated)
            DataResult.Success(updated)
        }

    override suspend fun clearReaction(messageId: String): DataResult<Unit> = synchronized(backend.lock) {
        val me = backend.meOrNull() ?: return@synchronized unauthorized()
        val stored = backend.conversations.values.firstOrNull { it.messages.any { m -> m.id == messageId } }
            ?: return@synchronized notFound("message")
        val index = stored.messages.indexOfFirst { it.id == messageId }
        val message = stored.messages[index]
        val updated = message.reactions.mapNotNull { reaction ->
            when {
                !reaction.mine -> reaction
                reaction.count <= 1 -> null
                else -> reaction.copy(count = reaction.count - 1, mine = false)
            }
        }
        stored.messages[index] = message.copy(reactions = updated)
        DataResult.Success(Unit)
    }

    override suspend fun pins(conversationId: String): DataResult<List<PinnedMessage>> =
        synchronized(backend.lock) {
            val me = backend.meOrNull() ?: return@synchronized unauthorized()
            val stored = backend.conversations[conversationId]
                ?: return@synchronized notFound("conversation")
            if (me !in stored.memberIds) return@synchronized notFound("conversation")
            DataResult.Success(backend.livePins(conversationId))
        }

    /** Who may pin here: any member of a direct chat, and in a group only the owner or an admin. */
    private fun mayPin(stored: InMemoryBackend.StoredConversation, userId: String): Boolean {
        val groupId = stored.groupId ?: return true
        val group = backend.groupsById[groupId] ?: return false
        val member = group.members.firstOrNull { it.userId == userId } ?: return false
        return when (member.role) {
            "owner" -> true
            "admin" -> (member.permissions ?: AdminRights.ALL).canEditInfo
            else -> false
        }
    }

    override suspend fun pin(
        conversationId: String,
        messageId: String,
        durationSeconds: Int?,
    ): DataResult<PinnedMessage> = synchronized(backend.lock) {
        val me = backend.meOrNull() ?: return@synchronized unauthorized()
        val stored = backend.conversations[conversationId] ?: return@synchronized notFound("conversation")
        if (me !in stored.memberIds) return@synchronized notFound("conversation")
        if (!mayPin(stored, me)) {
            return@synchronized forbidden("Only the owner or an admin can pin a message in this group.")
        }
        val message = stored.messages.firstOrNull { it.id == messageId }
            ?: return@synchronized notFound("message")
        if (message.deletedAt != null || backend.isExpired(message)) {
            return@synchronized notFound("message")
        }
        // Only the four lifetimes the server takes, and the server's own default when none is sent.
        val seconds = durationSeconds ?: 604_800
        if (seconds !in setOf(0, 86_400, 604_800, 2_592_000)) {
            return@synchronized validation("that is not one of the four pin lifetimes")
        }
        val key = "$conversationId|$messageId"
        val existing = backend.pins[key]
        if (existing == null && backend.livePins(conversationId).size >= 4) {
            // The oldest is never pushed out silently: the screen has to offer an unpin.
            return@synchronized conflict("A chat can hold 4 pinned messages. Unpin one first.")
        }
        val pin = existing ?: InMemoryBackend.StoredPin(
            conversationId = conversationId,
            messageId = messageId,
            pinnedBy = me,
            pinnedAt = backend.now(),
            expiresAt = null,
        )
        pin.pinnedAt = backend.now()
        pin.expiresAt = if (seconds == 0) null else backend.isoTimePlus(seconds)
        backend.pins[key] = pin
        DataResult.Success(
            PinnedMessage(
                message = message,
                pinnedAt = pin.pinnedAt,
                expiresAt = pin.expiresAt,
                pinnedBy = backend.users[me]?.displayName,
            ),
        )
    }

    override suspend fun unpin(conversationId: String, messageId: String): DataResult<Unit> =
        synchronized(backend.lock) {
            val me = backend.meOrNull() ?: return@synchronized unauthorized()
            val stored = backend.conversations[conversationId]
                ?: return@synchronized notFound("conversation")
            if (me !in stored.memberIds) return@synchronized notFound("conversation")
            if (!mayPin(stored, me)) {
                return@synchronized forbidden("Only the owner or an admin can pin a message in this group.")
            }
            backend.pins.remove("$conversationId|$messageId")
            DataResult.Success(Unit)
        }

    override suspend fun deleteMessage(messageId: String): DataResult<Unit> = synchronized(backend.lock) {
        val me = backend.meOrNull() ?: return@synchronized unauthorized()
        for (stored in backend.conversations.values) {
            val index = stored.messages.indexOfFirst { it.id == messageId }
            if (index < 0) continue
            val message = stored.messages[index]
            if (message.senderId != me) return@synchronized forbidden("only the sender can delete a message")
            stored.messages[index] = message.copy(body = null, deletedAt = backend.now())
            return@synchronized DataResult.Success(Unit)
        }
        notFound("message")
    }

    private companion object {
        const val CURSOR_PREFIX = "seq:"
    }
}

/**
 * The contract's gift behaviour, in memory.
 *
 * The catalogue is a fixed list on purpose: in production the list belongs to the server, and
 * this fake must not be mistaken for it. Gifts cost nothing; the contract says they are symbolic.
 */
internal class InMemoryGiftsApi(private val backend: InMemoryBackend) : GiftsApi {

    override suspend fun catalogue(): DataResult<List<GiftOffer>> = DataResult.Success(CATALOGUE)

    override suspend fun send(
        toUserId: String,
        giftId: String,
        message: String?,
        conversationId: String?,
    ): DataResult<UserGift> = synchronized(backend.lock) {
        val me = backend.meOrNull() ?: return@synchronized unauthorized()
        if (!backend.users.containsKey(toUserId)) return@synchronized notFound("user")
        if (!backend.areFriends(me, toUserId)) return@synchronized forbidden("gifts are for friends")
        val offer = CATALOGUE.firstOrNull { it.id == giftId } ?: return@synchronized notFound("gift")

        val gift = UserGift(
            id = backend.nextId("gft"),
            giftId = giftId,
            giftNameAr = offer.nameAr,
            giftEmoji = offer.emoji,
            fromUserId = me,
            fromName = backend.users.getValue(me).displayName,
            toUserId = toUserId,
            message = message,
            conversationId = conversationId,
            createdAt = backend.now(),
        )
        backend.sentGifts += gift

        if (conversationId != null) {
            val stored = backend.conversations[conversationId]
            if (stored != null && me in stored.memberIds) {
                stored.messages += Message(
                    id = backend.nextId("msg"),
                    conversationId = conversationId,
                    seq = stored.nextSeq++,
                    senderId = me,
                    senderName = backend.users.getValue(me).displayName,
                    type = "gift",
                    body = message,
                    replyToMessageId = null,
                    state = "sent",
                    createdAt = backend.now(),
                    deletedAt = null,
                )
            }
        }
        DataResult.Success(gift)
    }

    override suspend fun received(cursor: String?): DataResult<Page<UserGift>> = synchronized(backend.lock) {
        val me = backend.meOrNull() ?: return@synchronized unauthorized()
        // A gift whose sender is gone stays with the person who received it, with the sender
        // shown as a deleted account - the same rule the thread follows for a tombstoned message.
        DataResult.Success(
            Page(backend.sentGifts.filter { it.toUserId == me }.map { it.tombstoned(backend.users) }, nextCursor = null),
        )
    }

    override suspend fun sent(cursor: String?): DataResult<Page<UserGift>> = synchronized(backend.lock) {
        val me = backend.meOrNull() ?: return@synchronized unauthorized()
        DataResult.Success(
            Page(backend.sentGifts.filter { it.fromUserId == me }.map { it.tombstoned(backend.users) }, nextCursor = null),
        )
    }

    override suspend fun thank(giftId: String): DataResult<Unit> = synchronized(backend.lock) {
        val me = backend.meOrNull() ?: return@synchronized unauthorized()
        val gift = backend.sentGifts.firstOrNull { it.id == giftId } ?: return@synchronized notFound("gift")
        if (gift.toUserId != me) return@synchronized notFound("gift")
        DataResult.Success(Unit)
    }

    private companion object {
        val CATALOGUE = listOf(
            GiftOffer("gift_rose", "وردة", "🌹", "وردة رمضانية", "flowers"),
            GiftOffer("gift_lantern", "فانوس", "🏮", "فانوس رمضان", "ramadan"),
            GiftOffer("gift_dates", "تمر", "🌴", "طبق تمر للإفطار", "food"),
            GiftOffer("gift_dua", "دعاء", "🤲", "دعاء لك بالخير", "words"),
        )
    }
}

/**
 * What a message looks like once its sender's account is gone: the body is null and there is no
 * name, and the row keeps its seq and its place so the thread keeps its shape.
 */
private fun Message.tombstoned(knownSenders: Map<String, *>): Message =
    if (senderDeleted || knownSenders.containsKey(senderId)) this
    else copy(senderName = "", body = null, senderDeleted = true)

/**
 * What a gift looks like once its sender's account is gone: the name is gone and the flag says so,
 * so the row can say «حساب محذوف» instead of a name the server no longer stands behind.
 */
private fun UserGift.tombstoned(knownSenders: Map<String, *>): UserGift =
    if (senderDeleted || knownSenders.containsKey(fromUserId)) this
    else copy(fromName = null, senderDeleted = true)
