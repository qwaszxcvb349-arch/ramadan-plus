package com.ramadanplus.ui.chat

import com.ramadanplus.data.DataError
import com.ramadanplus.data.model.ChatMember
import com.ramadanplus.data.model.MessageMention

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

    /**
     * The list the server answered with, plus the last thing the person did that it refused.
     *
     * [notice] is null when nothing has failed. It exists because a row action that the server
     * rejects is not a failed *load*: replacing the list with a full-screen error would throw away
     * the rows the person is looking at, and reloading over the failure would say nothing at all.
     */
    data class Ready(val rows: List<ChatRow>, val notice: String? = null) : ChatListUiState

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
    /**
     * The peer's @name, when the server sent one, and never for a group.
     *
     * The prompt asks the list row for the name and the username. The server carries it on the
     * peer, and the row had no field to put it in, so it drew the name alone.
     */
    val username: String? = null,
    /** Read from the server's row, never remembered here: mute, archive and pin are account state. */
    val muted: Boolean = false,
    val archived: Boolean = false,
    val pinned: Boolean = false,
)

/**
 * One mention as a bubble marks it.
 *
 * The id has already done its work by the time a bubble exists: it decided whether the mention is
 * the reader's own. What is left is the name that was written, and whether it says "you".
 */
data class BubbleMention(val name: String, val isMe: Boolean)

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
    /**
     * When this message was sent, in epoch milliseconds, or 0 when the stamp could not be read.
     *
     * [timeLabel] is what the bubble prints; this is what the cluster rule compares, because the
     * label is a rounded minute and two messages inside one minute would look simultaneous.
     */
    val sentAtMillis: Long = 0L,
    val state: ChatBubbleState,
    val kind: String = "text",
    val mediaUrl: String? = null,
    val localBytes: ByteArray? = null,
    val durationMs: Long? = null,
    val receipt: BubbleReceipt = BubbleReceipt.Sent,
    /**
     * What the server says about this message's view-once state, or null when it carries none.
     *
     * Without it the sender's row can never read "اتفتحت": the receipt lives here, and the socket
     * event only says which message to re-read.
     */
    val viewOnce: com.ramadanplus.ui.chat.media.ViewOnceServerState? = null,
    /** Starred by this account. Private to the caller: never drawn for the other side. */
    val starred: Boolean = false,
    /** Who wrote it, for a report. Empty on a pending message, which is my own and never reported. */
    val senderId: String = "",
    /** The id of the message this one answers, as the server returned it. */
    val replyToMessageId: String? = null,
    /** The quoted message, resolved from the thread the phone already holds. */
    val quotedSender: String? = null,
    val quotedText: String? = null,
    /** The reactions the server counts on this message. */
    val reactions: List<com.ramadanplus.data.model.MessageReaction> = emptyList(),
    /** The members this message mentions, ready to be marked inside the bubble. */
    val mentions: List<BubbleMention> = emptyList(),
    /**
     * The line a `system` message draws, already written out.
     *
     * Null on every ordinary message. A system message whose kind this build does not know keeps
     * null too, and the thread draws nothing for it rather than a line nobody wrote.
     */
    val systemLine: String? = null,
    /** How long this message has left before it disappears, already written out, or null. */
    val expiryLabel: String? = null,
) {

    /** True when this is a system line: no sender, no bubble, nothing to reply to or delete. */
    val isSystem: Boolean get() = kind == "system"

    /** True when one of those mentions is the reader: the marking says "this one is for you". */
    val mentionsMe: Boolean get() = mentions.any { it.isMe }

    /** True when anyone has reacted, so the row under the bubble has something to draw. */
    val hasReactions: Boolean get() = reactions.isNotEmpty()

    /** True when this bubble can draw the quoted line a reply carries. */
    val hasQuote: Boolean get() = quotedText != null

    /** A sticker is drawn on its own, without the bubble a message sits in. */
    val isSticker: Boolean get() = kind == "sticker"

    /**
     * A greeting card: the message the extras half sends with `type = card`.
     *
     * The thread used to draw one as a line of text with «بطاقة تهنئة:» in front of it, which is a
     * message about a card rather than the card. [cardTitle] is the design's own title from the
     * message's metadata, and [body] is the line the sender wrote under it.
     */
    val isCard: Boolean get() = kind == "card"

    /** The design's title on a card message, or null when the message did not carry one. */
    val cardTitle: String? = null,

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
    /** True for a group conversation, which is the only place a mention can be made. */
    val isGroup: Boolean = false,
    /** The group's members, read from the server when this conversation is a group. */
    val members: List<ChatMember> = emptyList(),
    /** What is being typed after an @, or null when no mention is open. */
    val mentionQuery: String? = null,
    /** The members picked for the message being written, still named in the draft. */
    val pendingMentions: List<MessageMention> = emptyList(),
    /**
     * False when the server says this person may not post in this group right now.
     *
     * It comes from the conversation's own `group_permissions.can_send_messages`, never from the
     * member's role: the server resolves the owner, the admin's rights and the group switch, and a
     * second copy of that rule here is a copy that can disagree.
     */
    val canPost: Boolean = true,
    /**
     * The live pins on this conversation, newest first, as the conversation body carried them.
     *
     * A pin whose message disappeared or was deleted is not here: the banner draws a message, and a
     * pin with no message is not something to draw.
     */
    val pins: List<com.ramadanplus.data.model.PinnedMessage> = emptyList(),
    /** Whether this person may pin here: anyone in a direct chat, an owner or admin in a group. */
    val canPin: Boolean = false,
    /** A pin or unpin is in flight, so the controls wait rather than fire twice. */
    val pinBusy: Boolean = false,
) {

    /**
     * The @ list is open only in a group, only while an @ token is being typed, and only when
     * there is somebody to show: an empty box over the composer would be a control that does nothing.
     */
    val mentionPickerOpen: Boolean get() = isGroup && mentionQuery != null && members.isNotEmpty()

    /** The members the @ list draws, already narrowed by what was typed. */
    val mentionChoices: List<ChatMember>
        get() = ChatMentions.filter(members, mentionQuery.orEmpty())

    /** The group has members, the list is open, and none of them matches what was typed. */
    val mentionChoicesEmpty: Boolean get() = mentionPickerOpen && mentionChoices.isEmpty()


    /** An empty field is not a message, so the button stays off rather than sending nothing. */
    val canSend: Boolean get() = draft.isNotEmpty() && !sending && canPost

    /** The pin the banner shows: the newest live one, or null when nothing is pinned. */
    val topPin: com.ramadanplus.data.model.PinnedMessage? get() = pins.firstOrNull()

    /** The line under a locked composer, or null when this person may post. */
    val composerLockLine: String? get() = if (canPost) null else ChatFormat.COMPOSER_LOCKED

    /** True only once the server has answered and the answer was an empty conversation. */
    val isEmpty: Boolean get() = !loading && error == null && bubbles.isEmpty()

    /** The newest message's id, which is where the thread scrolls when a search result is picked. */
    fun indexOf(messageId: String): Int = bubbles.indexOfFirst { it.key == messageId }
}
