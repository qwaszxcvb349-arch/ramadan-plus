package com.ramadanplus.chat

import com.ramadanplus.ui.chat.ChatListFilter
import com.ramadanplus.ui.chat.ChatRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The three chat-list filters, checked on rows rather than on a screen.
 *
 * The filters are the one part of the list that can be wrong without looking wrong: a chip that
 * quietly drops a conversation it should keep is invisible until the person notices the chat is
 * missing. So the predicate is tested directly, including the row that is both a group and unread,
 * which must appear under both.
 */
class ChatListFilterTest {

    private fun row(
        id: String,
        unread: Int = 0,
        group: Boolean = false,
        pinned: Boolean = false,
        muted: Boolean = false,
    ) = ChatRow(
        conversationId = id,
        title = id,
        preview = "…",
        timeLabel = "٤:١٩ م",
        unreadCount = unread,
        unreadLabel = if (unread > 0) "$unread" else null,
        isGroup = group,
        lastMessageDeleted = false,
        pinned = pinned,
        muted = muted,
    )

    private val read = row("read")
    private val unread = row("unread", unread = 3)
    private val group = row("group", group = true)
    private val unreadGroup = row("unreadGroup", unread = 12, group = true)
    private val pinnedMuted = row("pinnedMuted", pinned = true, muted = true)
    private val all = listOf(read, unread, group, unreadGroup, pinnedMuted)

    @Test
    fun allKeepsEveryConversation() {
        assertEquals(all, all.filter { ChatListFilter.All.accepts(it) })
    }

    @Test
    fun unreadKeepsOnlyWhatHasSomethingWaiting() {
        val kept = all.filter { ChatListFilter.Unread.accepts(it) }.map { it.conversationId }
        assertEquals(listOf("unread", "unreadGroup"), kept)
    }

    @Test
    fun groupsKeepsGroupsWhateverTheirUnreadCount() {
        val kept = all.filter { ChatListFilter.Groups.accepts(it) }.map { it.conversationId }
        assertEquals(listOf("group", "unreadGroup"), kept)
    }

    @Test
    fun aPinnedMutedReadConversationIsStillAConversation() {
        // Pin and mute are row state, not a filter: a pinned chat that is read and muted belongs in
        // «الكل» and in neither of the others, and it must not vanish from all three.
        assertTrue(ChatListFilter.All.accepts(pinnedMuted))
        assertFalse(ChatListFilter.Unread.accepts(pinnedMuted))
        assertFalse(ChatListFilter.Groups.accepts(pinnedMuted))
    }

    @Test
    fun theRowThatIsBothIsKeptByBothFilters() {
        assertTrue(ChatListFilter.Unread.accepts(unreadGroup))
        assertTrue(ChatListFilter.Groups.accepts(unreadGroup))
    }

    @Test
    fun everyChipHasItsOwnTag() {
        val tags = ChatListFilter.entries.map { it.tag }
        assertEquals(tags.size, tags.toSet().size)
        assertTrue(tags.all { it.startsWith("chat_filter_") })
    }
}
