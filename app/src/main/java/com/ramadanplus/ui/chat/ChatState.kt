package com.ramadanplus.ui.chat

import com.ramadanplus.data.DataError

/**
 * What the conversation list is showing, as a value.
 *
 * A screen that keeps its own booleans for "loading", "empty" and "failed" ends up able to draw two
 * of them at once, which is how a list shows an empty-state line under an error. One sealed state
 * makes those combinations impossible to express.
 */
sealed interface ChatListUiState {

    data object Loading : ChatListUiState

    /** The server answered, and the answer was: you have no conversations. */
    data object Empty : ChatListUiState

    data class Ready(val rows: List<ChatRow>) : ChatListUiState

    data class Failed(val error: DataError) : ChatListUiState
}

/** One row of the conversation list, already formatted for the screen. */
data class ChatRow(
    val conversationId: String,
    val title: String,
    val preview: String,
    val timeLabel: String,
    val unreadCount: Int,
    /** The badge text, in Arabic-Indic digits, or null when there is nothing unread. */
    val unreadLabel: String?,
    val isGroup: Boolean,
    val lastMessageDeleted: Boolean,
    /** The peer's picture, when the server sent one. Null for a group, and for a peer with none. */
    val avatarUrl: String? = null,
    /** Read from the server's row, never remembered here: mute, archive and pin are account state. */
    val muted: Boolean = false,
    val archived: Boolean = false,
    val pinned: Boolean = false,
)

/** Where a bubble is in its life. Only [Sent] means the server holds it. */
enum class ChatBubbleState { Sent, Sending, Failed }

/**
 * How far the reader knows a message of their own has got.
 *
 * There are two states and not three on purpose. "Sent" is what the server said when it stored
 * the message. "Read" is only ever drawn from a `message.read` event the other person's phone
 * caused, and that event exists only while they have read receipts switched on - so this app can
 * say "read" when it is true and says nothing at all when it does not know. A tick that guessed
 * "delivered" from a successful upload would be a claim about the other phone that nobody made.
 */
enum class BubbleReceipt { Sent, Read }

/**
 * One message as the thread draws it.
 *
 * [key] is what the UI identifies a bubble by: the server's message id once it is [Sent], the
 * client id while it is [Sending] or [Failed]. [clientId] is kept on a failed bubble because the
 * retry has to send the same one; that is what stops a resend from duplicating a message that
 * actually arrived.
 *
 * [kind] is the message's type (`text`, `image`, `voice`, `sticker`, `gift`), and [mediaUrl] is
 * where the picture or the recording lives once the server holds it. [localBytes] is the same
 * file while it is still being sent, so a person sees their own photo immediately instead of a
 * placeholder that waits for a round trip.
 */
data class ChatBubble(
    val key: String,
    val clientId: String?,
    val body: String,
    val deleted: Boolean,
    val mine: Boolean,
    val senderName: String,
    val senderDeleted: Boolean,
    val timeLabel: String,
    val state: ChatBubbleState,
    val kind: String = "text",
    val mediaUrl: String? = null,
    val localBytes: ByteArray? = null,
    val durationMs: Long? = null,
    val receipt: BubbleReceipt = BubbleReceipt.Sent,
    /** The id of the message this one answers, as the server returned it. */
    val replyToMessageId: String? = null,
    /** The quoted message, resolved from the thread the phone already holds. */
    val quotedSender: String? = null,
    val quotedText: String? = null,
    /** The reactions the server counts on this message. */
    val reactions: List<com.ramadanplus.data.model.MessageReaction> = emptyList(),
) {

    /** True when anyone has reacted, so the row under the bubble has something to draw. */
    val hasReactions: Boolean get() = reactions.isNotEmpty()

    /** True when this bubble can draw the quoted line a reply carries. */
    val hasQuote: Boolean get() = quotedText != null

    /** A sticker is drawn on its own, without the bubble a message sits in. */
    val isSticker: Boolean get() = kind == "sticker"

    /** True when this bubble has a picture to draw: an image, a sticker, or one still uploading. */
    val hasPicture: Boolean get() = kind == "image" || kind == "sticker"

    val isVoice: Boolean get() = kind == "voice"
}

/**
 * One search result inside a conversation.
 *
 * [ranges] are the places the query matched inside [text], as character offsets, so the screen can
 * mark them. They are computed once here rather than per frame in a composable.
 */
data class ChatSearchHit(
    val messageId: String,
    val seq: Long,
    val senderName: String,
    val mine: Boolean,
    val timeLabel: String,
    val text: String,
    val ranges: List<IntRange>,
)

/**
 * The in-conversation search, as a value.
 *
 * [query] is kept exactly as typed; the search itself runs on [query].trim(). A single letter is
 * not sent anywhere: the contract searches from two characters up, and a request per keystroke
 * would be a request per keystroke.
 */
data class ChatSearchUiState(
    val open: Boolean = false,
    val query: String = "",
    val loading: Boolean = false,
    val hits: List<ChatSearchHit> = emptyList(),
    val error: DataError? = null,
) {
    val trimmed: String get() = query.trim()

    /** Nothing will be searched until there are two characters. */
    val needsMoreCharacters: Boolean get() = trimmed.length in 1..1

    /** The server answered, and the answer was: nothing in this conversation matches. */
    val isEmpty: Boolean get() = !loading && error == null && trimmed.length >= 2 && hits.isEmpty()
}

/**
 * The conversation screen, newest message first.
 *
 * Newest first is the order the API returns and the order [androidx.compose.foundation.lazy.LazyColumn]
 * with `reverseLayout` draws from the bottom up, so a new message appears where a person looks for
 * it without the screen having to scroll anything itself.
 */
data class ChatThreadUiState(
    val conversationId: String,
    val title: String = "",
    val loading: Boolean = true,
    val error: DataError? = null,
    val bubbles: List<ChatBubble> = emptyList(),
    val draft: String = "",
    val sending: Boolean = false,
    /** The Arabic sentence shown under the composer after a refusal, or null. */
    val sendError: String? = null,
    val hasOlder: Boolean = false,
    val loadingOlder: Boolean = false,
    /** The highest seq the other side is known to have read, from a `message.read` event. */
    val peerReadSeq: Long = 0L,
    /** True while the other side is typing, for a few seconds after their last `typing` event. */
    val peerTyping: Boolean = false,
    val search: ChatSearchUiState = ChatSearchUiState(),
) {

    /** An empty field is not a message, so the button stays off rather than sending nothing. */
    val canSend: Boolean get() = draft.isNotEmpty() && !sending

    /** True only once the server has answered and the answer was an empty conversation. */
    val isEmpty: Boolean get() = !loading && error == null && bubbles.isEmpty()

    /** The newest message's id, which is where the thread scrolls when a search result is picked. */
    fun indexOf(messageId: String): Int = bubbles.indexOfFirst { it.key == messageId }
}
