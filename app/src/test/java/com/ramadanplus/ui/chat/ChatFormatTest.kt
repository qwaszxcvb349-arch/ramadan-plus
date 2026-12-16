package com.ramadanplus.ui.chat

import com.ramadanplus.data.DataError
import com.ramadanplus.data.model.Conversation
import com.ramadanplus.data.model.Message
import com.ramadanplus.data.json.Json
import com.ramadanplus.data.json.JsonValue
import com.ramadanplus.data.model.MessageSystem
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

    private fun isoFrom(millis: Long): String {
        val format = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", java.util.Locale.US)
        format.timeZone = java.util.TimeZone.getTimeZone("UTC")
        return format.format(java.util.Date(millis))
    }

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
    fun `the caller's rights are read off the conversation, and a direct chat has none`() {
        val groupJson = Json.parse(
            """
            {"id":"cnv_9","type":"group","group_id":"grp_1","group":{"id":"grp_1","name":"عيلة"},
             "unread_count":0,"my_last_read_seq":0,"created_at":"2026-12-13T09:00:00Z",
             "group_permissions":{"my_role":"member","members_can_send":false,
               "members_can_edit_info":true,"members_can_add_members":true,
               "members_can_invite_by_link":false,
               "can_send_messages":false,"can_edit_info":true,
               "can_add_members":true,"can_invite_by_link":false}}
            """.trimIndent(),
        )
        val group = Conversation.read(groupJson)
        assertEquals("member", group.groupPermissions?.myRole)
        assertFalse("the effective right is what closes the composer", group.canPost)

        val directJson = Json.parse(
            """
            {"id":"cnv_1","type":"direct","group_permissions":null,"unread_count":0,
             "my_last_read_seq":0,"created_at":"2026-12-13T09:00:00Z"}
            """.trimIndent(),
        )
        assertNull("a direct chat has no group to resolve", Conversation.read(directJson).groupPermissions)
        assertTrue("so there is nothing to lock", Conversation.read(directJson).canPost)
    }

    @Test
    fun `a system message draws its own line and a kind this build does not know draws nothing`() {
        val joined = MessageSystem(
            kind = "member_joined",
            userId = "usr_2",
            userName = "سارة",
            approvedByName = "أحمد",
        )
        assertEquals(
            "\u2066سارة\u2069 بقى عضو في المجموعة بموافقة \u2066أحمد\u2069",
            ChatFormat.systemLine(joined),
        )
        // A line with no approver is still a line: the server does not always name one.
        assertEquals(
            "\u2066سارة\u2069 بقى عضو في المجموعة",
            ChatFormat.systemLine(joined.copy(approvedByName = null)),
        )
        // A kind from a newer server is left out rather than drawn as a line nobody wrote.
        assertNull(ChatFormat.systemLine(joined.copy(kind = "member_left")))
        assertNull(ChatFormat.systemLine(null))
        // A name that never arrived cannot be guessed at.
        assertNull(ChatFormat.systemLine(joined.copy(userName = "  ")))
    }

    @Test
    fun `a system message is read from metadata, not from a sender it does not have`() {
        val json = Json.parse(
            """
            {"id":"msg_9","conversation_id":"cnv_1","seq":12,"type":"system","body":null,
             "sender":null,"state":"sent","created_at":"2026-12-13T09:00:00Z","deleted_at":null,
             "metadata":{"kind":"member_joined","via":"join_request",
               "user":{"user_id":"usr_2","display_name":"سارة","avatar_url":null},
               "approved_by":{"user_id":"usr_1","display_name":"أحمد","avatar_url":null}}}
            """.trimIndent(),
        )
        val message = Message.read(json)
        assertEquals("", message.senderId)
        assertNull(message.body)
        assertEquals("member_joined", message.system?.kind)
        assertEquals("سارة", message.system?.userName)
        assertEquals("أحمد", message.system?.approvedByName)
    }

    @Test
    fun `a disappearing message counts down from its own instant, in whole units`() {
        val now = 1_800_000_000_000L
        fun label(seconds: Int): String? =
            ChatFormat.expiryLabel(isoFrom(now + seconds * 1000L), now, cairo)

        assertEquals("بتتمسح بعد ٢ يوم", label(2 * 86_400))
        assertEquals("بتتمسح بعد ٢٣ ساعة", label(23 * 3_600 + 59 * 60))
        assertEquals("بتتمسح بعد ٥ دقيقة", label(5 * 60))
        assertEquals("بتتمسح بعد أقل من دقيقة", label(30))
        // Its instant has passed, or it never had one: nothing to count down.
        assertNull(label(-1))
        assertNull(ChatFormat.expiryLabel(null, now, cairo))
        assertNull(ChatFormat.expiryLabel("not a time", now, cairo))
    }

    @Test
    fun `a hit inside a long message draws a window around the match, not the whole message`() {
        val long = "كلام كتير ".repeat(20) + "الختمة بدأت" + " وكلام بعدها ".repeat(20)
        val (text, ranges) = ChatFormat.cutAround(long, ChatFormat.highlight(long, "ختمة"))

        assertTrue("the window is much shorter than the message", text.length < long.length)
        assertTrue("it says where it cut", text.startsWith("…") && text.endsWith("…"))
        assertEquals("one match survives the cut", 1, ranges.size)
        assertEquals(
            "and the range points at the word inside the window",
            "ختمة",
            text.substring(ranges.single().first, ranges.single().last + 1),
        )
        // A message that already fits is returned untouched: an ellipsis on a short message is noise.
        val short = "الختمة بدأت"
        val (same, sameRanges) = ChatFormat.cutAround(short, ChatFormat.highlight(short, "ختمة"))
        assertEquals(short, same)
        assertEquals(listOf(2..5), sameRanges)
    }

    @Test
    fun `the server's snippet is read rather than searched again`() {
        val (text, ranges) = ChatFormat.fromServerSnippet("نتكلم عن [الصبر] اليوم")
        assertEquals("the brackets are gone", "نتكلم عن الصبر اليوم", text)
        assertEquals(
            "and the match is where the server put it",
            "الصبر",
            text.substring(ranges.single().first, ranges.single().last + 1),
        )
        // A snippet with no brackets is just text, and a message with no match has no range.
        assertEquals("لا شيء", ChatFormat.fromServerSnippet("لا شيء").first)
        assertTrue(ChatFormat.fromServerSnippet("لا شيء").second.isEmpty())
    }

    @Test
    fun `a group whose last message is a system line does not read as an empty row`() {
        val system = message(type = "system", body = null).copy(
            system = MessageSystem("member_joined", "usr_2", "سارة", "أحمد"),
        )
        assertEquals(
            "\u2066سارة\u2069 بقى عضو في المجموعة بموافقة \u2066أحمد\u2069",
            ChatFormat.preview(system),
        )
        // A kind this build does not know has no line to shorten, so the row keeps its old answer
        // rather than inventing one.
        val unknown = system.copy(system = MessageSystem("member_left", "usr_2", "سارة", null))
        assertEquals(ChatFormat.NO_MESSAGES_YET, ChatFormat.preview(unknown))
        // And the shortening is at a word boundary, never mid-word.
        // Five characters of "أ ب ج د" is "أ ب ج"; cutting back to the last space leaves "أ ب".
        assertEquals("أ ب…", ChatFormat.shorten("أ ب ج د", limit = 5))
        assertEquals("قصير", ChatFormat.shorten("قصير"))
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
    fun `a direct row carries the peer's username and a group row never does`() {
        val named = ChatFormat.row(
            conversation().copy(
                peer = conversation().peer?.copy(username = "sara_92"),
            ),
            cairo,
        )
        assertEquals("sara_92", named.username)

        // A group's row has a «مجموعة» pill for its kind and no single person to name, so the
        // username the conversation body might carry must not reach the row.
        val group = ChatFormat.row(
            conversation(type = "group", groupName = "أسرة أحمد").copy(
                peer = conversation().peer?.copy(username = "sara_92"),
            ),
            cairo,
        )
        assertEquals(null, group.username)

        // And a peer with no username is null, not an empty string: the row draws nothing.
        assertEquals(null, ChatFormat.row(conversation(), cairo).username)
    }

    @Test
    fun `a card message names its design, from the message first and the catalogue second`() {
        // What the extras half sends: the design's title in the metadata, so the card reads the same
        // on both phones even after a design is renamed.
        assertEquals(
            "رمضان كريم",
            ChatFormat.cardTitle(mapOf("title_ar" to JsonValue.Str("رمضان كريم"), "design" to JsonValue.Str("ramadan_kareem"))),
        )

        // A message that carries only the id still names its card from the catalogue this phone ships.
        assertEquals(
            "عيد مبارك",
            ChatFormat.cardTitle(mapOf("design" to JsonValue.Str("eid_mubarak"))),
        )

        // Neither: null, and the bubble draws the sender's line alone rather than inventing a title.
        assertEquals(null, ChatFormat.cardTitle(emptyMap()))
        assertEquals(null, ChatFormat.cardTitle(mapOf("design" to JsonValue.Str("not_a_design"))))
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
        // A phone that never signed in has no session to have expired, so the sentence says there
        // is no account yet and never claims one ran out. Main, 14 December: he never signed in.
        val signedOut = ChatFormat.loadErrorLabel(DataError.Unauthorized("no session"))
        assertTrue(signedOut.contains("حساب"))
        assertFalse(signedOut.contains("انتهت"))
        assertFalse(signedOut.contains("الجلسة"))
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
