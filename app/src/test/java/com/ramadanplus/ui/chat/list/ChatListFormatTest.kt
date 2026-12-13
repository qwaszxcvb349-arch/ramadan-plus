package com.ramadanplus.ui.chat.list

import com.ramadanplus.data.model.Conversation
import com.ramadanplus.data.model.Message
import com.ramadanplus.data.model.PublicUser
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The list's text and its filters, pinned without a device.
 *
 * The time formats are checked in Cairo's zone, the way the app runs for this user, and every
 * timestamp is written in UTC so the expected Arabic label cannot drift with the machine's zone.
 */
class ChatListFormatTest {

    private val cairo = TimeZone.getTimeZone("Africa/Cairo")
    private val now = 1_797_163_200_000L // 2026-12-13T12:00:00Z

    @Test
    fun digitsReplaceEveryLatinDigit() {
        assertEquals("١٢:٣٠ م", ChatListFormat.digits("12:30 م"))
        assertEquals("٨.٢ ألف", ChatListFormat.digits("8.2 ألف"))
        assertEquals("مفيش أرقام", ChatListFormat.digits("مفيش أرقام"))
    }

    @Test
    fun aMessageFromTodayPrintsTheClock() {
        assertEquals("١٢:٣٠ م", ChatListFormat.timeLabel("2026-12-13T10:30:00Z", now, cairo))
    }

    @Test
    fun aMessageFromYesterdaySaysYesterday() {
        assertEquals("أمس", ChatListFormat.timeLabel("2026-12-12T10:30:00Z", now, cairo))
    }

    @Test
    fun anOlderMessagePrintsDayAndMonth() {
        assertEquals("٥/١٢", ChatListFormat.timeLabel("2026-12-05T10:30:00Z", now, cairo))
    }

    @Test
    fun anUnreadableTimestampPrintsNothingRatherThanAWrongTime() {
        assertEquals("", ChatListFormat.timeLabel(null, now, cairo))
        assertEquals("", ChatListFormat.timeLabel("not a date", now, cairo))
    }

    @Test
    fun aConversationWithNoMessagesSaysSo() {
        assertEquals("لسه مفيش رسائل", ChatListFormat.preview(null))
    }

    @Test
    fun aDeletedMessageIsNotPrintedAsText() {
        val deleted = message(body = "نص قديم", deletedAt = "2026-12-13T10:00:00Z")
        assertEquals("رسالة اتحذفت", ChatListFormat.preview(deleted))
    }

    @Test
    fun aMediaMessageWithoutTextIsNamedByItsType() {
        assertEquals("صورة", ChatListFormat.preview(message(type = "image", body = null)))
        assertEquals("رسالة صوتية", ChatListFormat.preview(message(type = "audio", body = null)))
    }

    @Test
    fun aLongPreviewIsClipped() {
        val long = "ا".repeat(200)
        val preview = ChatListFormat.preview(message(body = long))
        assertTrue(preview.length <= 80)
        assertTrue(preview.endsWith("…"))
    }

    @Test
    fun aGroupIsNamedAfterTheGroupAndADirectAfterThePeer() {
        assertEquals("فريق رمضان", ChatListFormat.title(conversation(type = "group", groupName = "فريق رمضان")))
        assertEquals("أحمد", ChatListFormat.title(conversation(type = "direct", peerName = "أحمد")))
    }

    @Test
    fun countsAreTakenOnceAndEachFilterReadsItsOwnNumber() {
        val rows = ChatRowMapper.rows(
            listOf(
                conversation(id = "a", unread = 3),
                conversation(id = "b", unread = 0),
                conversation(id = "c", unread = 0, type = "group", groupName = "جروب"),
            ),
            now,
            cairo,
        )
        val counts = ChatListRules.counts(rows)
        assertEquals(3, counts.all)
        assertEquals(1, counts.unread)
        assertEquals(1, counts.groups)
        assertEquals(0, counts.favorites)
        assertEquals(0, counts.archived)
    }

    @Test
    fun theFiltersSplitTheSameRowsWithoutLosingAny() {
        val rows = ChatRowMapper.rows(
            listOf(
                conversation(id = "a", unread = 3),
                conversation(id = "b", unread = 0),
                conversation(id = "c", unread = 0, type = "group", groupName = "جروب"),
            ),
            now,
            cairo,
        )
        assertEquals(3, ChatListRules.filter(rows, ChatFilter.All).size)
        assertEquals(listOf("a"), ChatListRules.filter(rows, ChatFilter.Unread).map { it.id })
        assertEquals(listOf("c"), ChatListRules.filter(rows, ChatFilter.Groups).map { it.id })
        assertTrue(ChatListRules.filter(rows, ChatFilter.Favorites).isEmpty())
    }

    @Test
    fun aFilterWithNoServerSupportExplainsItself() {
        val reason = ChatListRules.emptyReason(ChatFilter.Favorites)
        assertTrue(reason.isNotBlank())
        assertTrue(reason.contains("مفضلة"))
    }

    @Test
    fun anEmptyListSaysHowToStartOne() {
        assertTrue(ChatListRules.emptyReason(ChatFilter.All).contains("محادثة"))
    }

    @Test
    fun onlyTheReadActionHasAnEndpoint() {
        assertTrue(ChatAction.MarkRead.wired)
        assertEquals("POST /conversations/{id}/read", ChatAction.MarkRead.endpoint)
        ChatAction.entries.filter { it != ChatAction.MarkRead }.forEach { action ->
            assertFalse(action.labelAr, action.wired)
            assertTrue(action.labelAr, !action.unavailableReasonAr.isNullOrBlank())
        }
    }

    @Test
    fun everyUnsupportedSheetEntryNamesItsReason() {
        NewChatEntry.entries.filter { !it.supported }.forEach { entry ->
            assertTrue(entry.tag, !entry.reasonAr.isNullOrBlank())
        }
    }

    private fun message(
        body: String? = "سلام",
        type: String = "text",
        deletedAt: String? = null,
    ) = Message(
        id = "m1",
        conversationId = "c1",
        seq = 7,
        senderId = "u1",
        senderName = "أحمد",
        type = type,
        body = body,
        replyToMessageId = null,
        state = "sent",
        createdAt = "2026-12-13T10:30:00Z",
        deletedAt = deletedAt,
    )

    private fun conversation(
        id: String = "c1",
        unread: Int = 0,
        type: String = "direct",
        groupName: String? = null,
        peerName: String = "أحمد",
    ) = Conversation(
        id = id,
        type = type,
        groupId = if (type == "group") "g1" else null,
        groupName = groupName,
        peer = if (type == "group") null else PublicUser(
            id = "u1",
            displayName = peerName,
            username = "ahmed",
            avatarUrl = null,
            bio = null,
            level = 1,
            badgesCount = 0,
            isFriend = true,
            friendRequestState = null,
        ),
        unreadCount = unread,
        myLastReadSeq = 6,
        lastMessage = message(),
        createdAt = "2026-12-01T10:00:00Z",
    )
}
