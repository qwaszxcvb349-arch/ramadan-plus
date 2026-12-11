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
)

/** Where a bubble is in its life. Only [Sent] means the server holds it. */
enum class ChatBubbleState { Sent, Sending, Failed }

/**
 * One message as the thread draws it.
 *
 * [key] is what the UI identifies a bubble by: the server's message id once it is [Sent], the
 * client id while it is [Sending] or [Failed]. [clientId] is kept on a failed bubble because the
 * retry has to send the same one; that is what stops a resend from duplicating a message that
 * actually arrived.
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
)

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
) {

    /** An empty field is not a message, so the button stays off rather than sending nothing. */
    val canSend: Boolean get() = draft.isNotEmpty() && !sending

    /** True only once the server has answered and the answer was an empty conversation. */
    val isEmpty: Boolean get() = !loading && error == null && bubbles.isEmpty()
}
