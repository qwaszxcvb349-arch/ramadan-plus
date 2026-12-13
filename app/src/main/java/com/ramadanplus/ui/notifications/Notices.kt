package com.ramadanplus.ui.notifications

import com.ramadanplus.data.DataError
import com.ramadanplus.data.model.Conversation
import com.ramadanplus.data.model.Message
import com.ramadanplus.ui.chat.ChatFormat
import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * One card on the in-app notification screen (skin reference §19 N2-N4).
 *
 * [createdAtMillis] is kept as a number rather than as a printed time because the card prints a
 * *relative* time (§19 N3) and that changes while the screen is open. A printed string would go
 * stale on screen; a number is re-read every minute.
 *
 * [unreadCount] is carried but not drawn on the card: the doc draws no unread mark on a card
 * (§19 N4: nothing on the card but the three lines), so it is used only for the header's count.
 */
data class NoticeCard(
    val conversationId: String,
    val title: String,
    val body: String,
    val createdAtMillis: Long,
    val unreadCount: Int,
)

/**
 * What the notification screen is showing, as a value.
 *
 * One sealed state, like the conversation list's: a screen that keeps its own booleans can draw an
 * empty-state line under an error, and the person reading it cannot tell which one is true.
 */
sealed interface NoticesUiState {

    data object Loading : NoticesUiState

    /** The server answered, and the answer was: nothing has arrived in any conversation. */
    data object Empty : NoticesUiState

    /**
     * The cards to draw, newest first.
     *
     * [hasOlder] is true when the server holds another page of conversations. The screen says so in
     * one quiet line instead of drawing a "load more" control the doc does not have (§19 N4: the
     * card has no buttons, and the screen has none but the two in its header).
     */
    data class Ready(val cards: List<NoticeCard>, val hasOlder: Boolean = false) : NoticesUiState

    data class Failed(val error: DataError) : NoticesUiState
}

/**
 * The conversations, turned into the cards §19 draws.
 *
 * §19 N5: the screen gathers every conversation in one list, which is what the owner's own
 * screenshot did - so a card is built for each conversation the server returned, not only for the
 * unread ones. A conversation with no message in it gets no card: a notification is a message that
 * arrived, and a card whose text is «لا رسائل بعد» would be the screen inventing one.
 */
object Notices {

    fun cards(conversations: List<Conversation>): List<NoticeCard> =
        conversations.mapNotNull { conversation -> card(conversation) }
            // Newest first, and a conversation whose time could not be read sinks rather than
            // floating to the top on a zero.
            .sortedByDescending { it.createdAtMillis }

    fun card(conversation: Conversation): NoticeCard? {
        val message = conversation.lastMessage ?: return null
        val title = ChatFormat.title(conversation)
        val preview = ChatFormat.preview(message)
        return NoticeCard(
            conversationId = conversation.id,
            title = title,
            body = if (conversation.isGroup) senderPrefix(message) + preview else preview,
            createdAtMillis = millisOf(message.createdAt) ?: 0L,
            unreadCount = conversation.unreadCount,
        )
    }

    /**
     * "أحمد: " in front of a group's text.
     *
     * A group's card is titled with the group, so without the sender's name the card says who the
     * conversation is with but not who spoke - which is the one thing a group notification is for.
     * A direct chat needs no prefix: its title already is the sender.
     */
    private fun senderPrefix(message: Message): String {
        val name = when {
            message.senderDeleted -> ChatFormat.DELETED_ACCOUNT
            message.senderName.isNotBlank() -> message.senderName.trim()
            else -> return ""
        }
        // §34: a name can be Latin inside an Arabic sentence, so it is isolated or the sentence
        // flips around it.
        return "\u2066" + name + "\u2069" + ": "
    }

    private val ISO_PATTERNS = listOf(
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
        "yyyy-MM-dd'T'HH:mm:ssXXX",
        "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
    )

    /**
     * The instant a server timestamp names, or null when it cannot be read.
     *
     * The same four shapes the chat already accepts, because the stored value may predate the
     * server's current format. Null rather than a plausible number: the card would otherwise print
     * a time that nobody wrote.
     */
    fun millisOf(iso: String?, zone: TimeZone = TimeZone.getTimeZone("UTC")): Long? {
        if (iso.isNullOrBlank()) return null
        for (pattern in ISO_PATTERNS) {
            val format = SimpleDateFormat(pattern, Locale.US).apply {
                isLenient = false
                if (!pattern.contains("XXX")) timeZone = zone
            }
            try {
                format.parse(iso)?.let { return it.time }
            } catch (_: ParseException) {
                // Try the next shape.
            }
        }
        return null
    }
}
