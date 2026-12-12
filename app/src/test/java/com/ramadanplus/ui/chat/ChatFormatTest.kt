package com.ramadanplus.ui.chat

import com.ramadanplus.data.DataError
import com.ramadanplus.data.model.Conversation
import com.ramadanplus.data.model.Message
import com.ramadanplus.data.model.PublicUser
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What the chat screens say, checked as text.
 *
 * Every one of these is a claim a person reads: that a message was deleted, that a conversation is
 * empty, that a number is unread, that a failure was the network's. They are strings, so they are
 * testable without a device, and they are tested here rather than trusted.
 */
class ChatFormatTest {

    private val cairo = TimeZone.getTimeZone("Africa/Cairo")

    private fun conversation(
        id: String = "cnv_1",
        type: String = "direct",
        groupName: String? = null,
        peerName: String? = "سارة",
        peerAvatar: String? = null,
        unread: Int = 0,
        last: Message? = null,
    ) = Conversation(
        id = id,
        type = type,
        groupId = null,
        groupName = groupName,
        peer = peerName?.let {
            PublicUser(
                id = "usr_2",
                displayName = it,
                username = null,
                avatarUrl = peerAvatar,
                bio = null,
                level = 1,
                badgesCount = 0,
                isFriend = true,
                friendRequestState = null,
            )
        },
        unreadCount = unread,
        myLastReadSeq = 0,
        lastMessage = last,
        createdAt = null,
    )

    private fun message(
        id: String = "msg_1",
        seq: Long = 1,
        body: String? = "السلام عليكم",
        type: String = "text",
        deletedAt: String? = null,
        createdAt: String = "2026-12-11T07:41:00Z",
    ) = Message(
        id = id,
        conversationId = "cnv_1",
        seq = seq,
        senderId = "usr_2",
        senderName = "سارة",
        type = type,
        body = body,
        replyToMessageId = null,
        state = "sent",
        createdAt = createdAt,
        deletedAt = deletedAt,
    )

    @Test
    fun `the unread badge is Arabic-Indic, nine plus above nine, and absent at zero`() {
        assertNull(ChatFormat.unreadLabel(0))
        assertNull(ChatFormat.unreadLabel(-1))
        assertEquals("٣", ChatFormat.unreadLabel(3))
        assertEquals("٩", ChatFormat.unreadLabel(9))
        assertEquals("٩+", ChatFormat.unreadLabel(10))
        assertEquals("٩+", ChatFormat.unreadLabel(120))
    }

    @Test
    fun `a time is read in the phone's zone, in Arabic-Indic digits`() {
        // 07:41 UTC is 09:41 in Cairo in December.
        assertEquals("٠٩:٤١ ص", ChatFormat.timeLabel("2026-12-11T07:41:00Z", cairo))
        // 15:05 UTC is 17:05 in Cairo: the afternoon suffix, and a minute under ten keeps its zero.
        assertEquals("٠٥:٠٥ م", ChatFormat.timeLabel("2026-12-11T15:05:00Z", cairo))
        // Midnight is twelve, not zero.
        assertEquals("١٢:٣٠ ص", ChatFormat.timeLabel("2026-12-11T22:30:00Z", cairo))
    }

    @Test
    fun `an unreadable timestamp prints nothing rather than a wrong hour`() {
        assertEquals("", ChatFormat.timeLabel(null, cairo))
        assertEquals("", ChatFormat.timeLabel("", cairo))
        assertEquals("", ChatFormat.timeLabel("not a time", cairo))
    }

    @Test
    fun `a deleted message is never drawn from a body the server no longer has`() {
        val deleted = message(body = null, deletedAt = "2026-12-11T08:00:00Z")
        assertEquals(ChatFormat.DELETED_MESSAGE, ChatFormat.preview(deleted))
        assertTrue(ChatFormat.row(conversation(last = deleted)).lastMessageDeleted)
    }

    @Test
    fun `a gift is named a gift and a bodyless message is not left blank`() {
        assertEquals(ChatFormat.GIFT_MESSAGE, ChatFormat.preview(message(type = "gift", body = null)))
        assertEquals(ChatFormat.NO_MESSAGES_YET, ChatFormat.preview(message(body = "   ")))
        assertEquals(ChatFormat.NO_MESSAGES_YET, ChatFormat.preview(null))
    }

    @Test
    fun `a row takes the group name for a group and the other person for a direct chat`() {
        assertEquals("سارة", ChatFormat.title(conversation()))
        assertEquals("أسرة أحمد", ChatFormat.title(conversation(type = "group", groupName = "أسرة أحمد")))
        // A group whose name never arrived must not be titled with a person's name.
        assertEquals(ChatFormat.UNKNOWN_TITLE, ChatFormat.title(conversation(type = "group", groupName = null)))
    }

    @Test
    fun `a row carries the peer's picture when there is one, and nothing when there is not`() {
        val withPicture = ChatFormat.row(
            conversation(peerAvatar = "https://cdn.example/a/42.jpg"),
            cairo,
        )
        assertEquals("https://cdn.example/a/42.jpg", withPicture.avatarUrl)

        // A group has no single person to draw, so a group row never claims a peer picture.
        val group = ChatFormat.row(conversation(type = "group", groupName = "أسرة أحمد"), cairo)
        assertEquals(null, group.avatarUrl)

        // No picture is null, not an empty string: the row draws its initials instead of asking
        // the image loader to fetch nothing.
        assertEquals(null, ChatFormat.row(conversation(), cairo).avatarUrl)
    }

    @Test
    fun `a row carries the server's unread count, not one the app worked out`() {
        val row = ChatFormat.row(conversation(unread = 12, last = message()), cairo)
        assertEquals(12, row.unreadCount)
        assertEquals("٩+", row.unreadLabel)
        assertEquals("٠٩:٤١ ص", row.timeLabel)
        assertEquals("السلام عليكم", row.preview)
        assertFalse(row.isGroup)
    }

    @Test
    fun `a failure is named in Arabic and never as the server's English`() {
        val offline = ChatFormat.loadErrorLabel(DataError.Transport("socket closed"))
        assertTrue(offline.contains("اتصال"))
        assertFalse(offline.contains("socket"))

        assertEquals(ChatFormat.EMPTY_BODY_REJECTED, ChatFormat.sendErrorLabel(DataError.Validation("empty")))
        // A body the server refused says nothing about the network, because nothing left the app.
        assertFalse(ChatFormat.sendErrorLabel(DataError.Validation("empty")).contains("اتصال"))

        assertTrue(ChatFormat.loadErrorLabel(DataError.NotConfigured("me")).contains("الخادم"))
        assertTrue(ChatFormat.loadErrorLabel(DataError.Unauthorized("no session")).contains("الجلسة"))
        assertTrue(ChatFormat.sendErrorLabel(DataError.Transport("timeout")).contains("إعادة المحاولة"))
    }

    @Test
    fun `no sentence on these screens claims the conversation is encrypted`() {
        val all = listOf(
            ChatFormat.LIST_TITLE,
            ChatFormat.LIST_SUBTITLE,
            ChatFormat.EMPTY_LIST_TITLE,
            ChatFormat.EMPTY_LIST_BODY,
            ChatFormat.EMPTY_THREAD_TITLE,
            ChatFormat.EMPTY_THREAD_BODY,
            ChatFormat.DRAFT_HINT,
            ChatFormat.SEND,
            ChatFormat.SENDING,
            ChatFormat.NOT_SENT,
            ChatFormat.RETRY,
            ChatFormat.DELETED_MESSAGE,
            ChatFormat.NO_MESSAGES_YET,
            ChatFormat.EMPTY_BODY_REJECTED,
        )
        for (line in all) {
            assertFalse("claims encryption: $line", line.contains("مشفّر") || line.contains("تشفير"))
        }
    }

    @Test
    fun `a card and a shared reading position are named, not drawn as an empty bubble`() {
        assertEquals(
            "a card with no text still says what it is",
            ChatFormat.CARD_MESSAGE,
            ChatFormat.bubbleText("card", null),
        )
        assertEquals(
            "the sender's own words are kept after the label",
            ChatFormat.CARD_MESSAGE + "\n" + "كل سنة وانت طيب",
            ChatFormat.bubbleText("card", "كل سنة وانت طيب"),
        )
        assertEquals(
            ChatFormat.QURAN_POSITION_MESSAGE,
            ChatFormat.bubbleText("quran_position", "  "),
        )
        assertEquals(
            "an ordinary message is untouched",
            "أهلا",
            ChatFormat.bubbleText("text", "أهلا"),
        )
    }

    @Test
    fun `the list preview names the same two types`() {
        assertEquals(
            ChatFormat.CARD_MESSAGE,
            ChatFormat.preview(message(type = "card", body = null)),
        )
        assertEquals(
            ChatFormat.QURAN_POSITION_MESSAGE,
            ChatFormat.preview(message(type = "quran_position", body = null)),
        )
    }
}
