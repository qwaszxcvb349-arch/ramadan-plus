package com.ramadanplus.data.chat

import com.ramadanplus.data.json.Json
import com.ramadanplus.data.json.JsonValue
import com.ramadanplus.data.json.array
import com.ramadanplus.data.json.boolean
import com.ramadanplus.data.json.long
import com.ramadanplus.data.json.nested
import com.ramadanplus.data.json.string
import com.ramadanplus.data.model.Message

/**
 * One thing the service pushes down the realtime socket.
 *
 * The socket is a hint, never the record: every event here has a REST call that can rebuild the
 * same fact, which is what a client that was offline for an hour does when it reconnects. That is
 * why nothing in this file decides anything - it only says what arrived.
 */
sealed interface ChatEvent {

    /** `message.new`: a message was stored, and this is the stored row. */
    data class NewMessage(val message: Message) : ChatEvent

    /**
     * `message.read`: someone moved their read position. The service sends this only when that
     * person has read receipts switched on, so its absence is not evidence that nothing was read.
     */
    data class ReadReceipt(val conversationId: String, val userId: String, val upToSeq: Long) : ChatEvent

    /** `message.deleted`: the sender deleted a message inside the 24-hour window. */
    data class MessageDeleted(val conversationId: String, val messageId: String) : ChatEvent

    /** `typing`: the other side started or stopped typing. */
    data class Typing(val conversationId: String, val userId: String, val typing: Boolean) : ChatEvent

    /** The answer to the keepalive this client sends once per connection. */
    /**
     * A pin or an unpin in this conversation.
     *
     * The event carries only which message and whether it was pinned or unpinned: it has no
     * expiry, so a pinned=true cannot fill the banner by itself. The screen reads the pins back
     * from the server; an unpin can be applied here at once.
     */
    data class Pins(val conversationId: String, val messageId: String, val pinned: Boolean) : ChatEvent

    /**
     * A group changed: its info, its roster, a challenge or a khatma.
     *
     * `kind` is the server's own word for what happened, and [userId] is the person a join or a
     * leave was about. The payload carries no rendered text, so a kind this build does not know is
     * dropped rather than drawn: a rename is a reload, not a sentence.
     */
    data class GroupUpdate(
        val groupId: String,
        val kind: String,
        val userId: String? = null,
    ) : ChatEvent

    /**
     * `message.view_once_opened`: the person the sealed message was sent to opened it.
     *
     * This is the only receipt a sender gets for a view-once message, and it is not `message.read`:
     * with read receipts switched off the sender's row stays unopened by design, which is not a bug
     * to be papered over with a second event.
     */
    data class ViewOnceOpened(
        val conversationId: String,
        val messageId: String,
        val openedAt: String? = null,
        val openedBy: List<String> = emptyList(),
    ) : ChatEvent

    data object Pong : ChatEvent

    /** An event this version does not know. Ignored, and named so a test can see it was ignored. */
    data class Unknown(val name: String) : ChatEvent
}

/**
 * Turns one socket frame into a [ChatEvent], or null when the frame is not an event this app can
 * use.
 *
 * Every field is read defensively: a frame that is missing an id, or that is not JSON at all,
 * yields null rather than an exception, because a socket reader that throws takes the connection
 * down over one bad line.
 */
object ChatFrames {

    fun parse(text: String): ChatEvent? {
        val json = Json.parseOrNull(text) ?: return null
        val name = json.string("event") ?: return null
        val data = json.nested("data") ?: JsonValue.Null
        return when (name) {
            "message.new" -> readMessage(data)?.let { message -> ChatEvent.NewMessage(message) }
            "message.read" -> readReceipt(data)
            "message.deleted" -> readDeleted(data)
            "message.view_once_opened" -> readViewOnceOpened(data)
            "typing" -> readTyping(data)
            "conversation.pins" -> readPins(data)
            "group.update" -> readGroupUpdate(data)
            "pong" -> ChatEvent.Pong
            else -> ChatEvent.Unknown(name)
        }
    }

    private fun readMessage(data: JsonValue): Message? {
        // A message with no conversation cannot be routed to a screen, and one with no seq cannot
        // be placed in a thread. Both are required here rather than defaulted, so a malformed
        // frame is dropped instead of drawn as a message at position zero.
        if (data.string("conversation_id").isNullOrBlank()) return null
        return try {
            val message = Message.read(data)
            if (message.seq <= 0L) null else message
        } catch (failure: Exception) {
            null
        }
    }

    private fun readReceipt(data: JsonValue): ChatEvent? {
        val conversationId = data.string("conversation_id") ?: return null
        val userId = data.string("user_id") ?: return null
        return ChatEvent.ReadReceipt(conversationId, userId, data.long("up_to_seq"))
    }

    private fun readViewOnceOpened(data: JsonValue): ChatEvent? {
        val conversationId = data.string("conversation_id") ?: return null
        val messageId = data.string("message_id") ?: return null
        val openedBy = data.array("opened_by").mapNotNull { (it as? JsonValue.Str)?.value }
        return ChatEvent.ViewOnceOpened(conversationId, messageId, data.string("opened_at"), openedBy)
    }

    private fun readDeleted(data: JsonValue): ChatEvent? {
        val conversationId = data.string("conversation_id") ?: return null
        val messageId = data.string("message_id") ?: return null
        return ChatEvent.MessageDeleted(conversationId, messageId)
    }

    private fun readGroupUpdate(data: JsonValue): ChatEvent? {
        val groupId = data.string("group_id") ?: return null
        val kind = data.string("kind") ?: return null
        // `user_id` for a leave, `user.user_id` for a join: both are the person the event is about.
        val userId = data.string("user_id") ?: data.nested("user")?.string("user_id")
        return ChatEvent.GroupUpdate(groupId, kind, userId)
    }

    private fun readPins(data: JsonValue): ChatEvent? {
        val conversationId = data.string("conversation_id") ?: return null
        val messageId = data.string("message_id") ?: return null
        return ChatEvent.Pins(conversationId, messageId, data.boolean("pinned"))
    }

    private fun readTyping(data: JsonValue): ChatEvent? {
        val conversationId = data.string("conversation_id") ?: return null
        val userId = data.string("user_id") ?: return null
        val typing = data.string("state")?.equals("start", ignoreCase = true)
            ?: data.boolean("typing")
        return ChatEvent.Typing(conversationId, userId, typing)
    }
}
