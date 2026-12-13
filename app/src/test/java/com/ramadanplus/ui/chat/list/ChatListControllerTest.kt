package com.ramadanplus.ui.chat.list

import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.ChatApi
import com.ramadanplus.data.model.Conversation
import com.ramadanplus.data.model.Message
import com.ramadanplus.data.model.MessageMention
import com.ramadanplus.data.model.Page
import com.ramadanplus.data.model.PublicUser
import java.util.TimeZone
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The chat list's states, driven through the real controller against a scripted server.
 *
 * The point of every case here is the same: the list may only show what the server said. A refused
 * read keeps its badge, a swipe with no endpoint changes nothing, and a failed refresh after a good
 * load keeps the rows instead of blanking the screen.
 */
class ChatListControllerTest {

    private val cairo = TimeZone.getTimeZone("Africa/Cairo")
    private val now = 1_797_163_200_000L

    private class StubChat(
        var conversations: DataResult<Page<Conversation>>,
        var markReadResult: DataResult<Unit> = DataResult.Success(Unit),
    ) : ChatApi {

        val readCalls = mutableListOf<Pair<String, Long>>()

        override suspend fun conversations(cursor: String?): DataResult<Page<Conversation>> = conversations

        override suspend fun markRead(conversationId: String, upToSeq: Long): DataResult<Unit> {
            readCalls += conversationId to upToSeq
            return markReadResult
        }

        override suspend fun directConversation(userId: String): DataResult<Conversation> = unsupported()

        override suspend fun groupConversation(groupId: String): DataResult<Conversation> = unsupported()

        override suspend fun conversation(conversationId: String): DataResult<Conversation> = unsupported()

        override suspend fun messages(
            conversationId: String,
            cursor: String?,
            limit: Int,
        ): DataResult<Page<Message>> = unsupported()

        // The real ChatApi.send takes the mentions list too. The stub has to match the interface
        // exactly: an override that is missing a parameter does not override anything, and the
        // compiler says so about the class rather than about the line.
        override suspend fun send(
            conversationId: String,
            clientId: String,
            body: String,
            replyToMessageId: String?,
            mentions: List<MessageMention>,
        ): DataResult<Message> = unsupported()

        // Every abstract member of ChatApi has to be here, not just the ones these cases drive: a
        // stub missing one does not implement the interface, and the compiler reports that against
        // the class, which reads like a problem with the class rather than a missing method.
        override suspend fun sendMedia(
            conversationId: String,
            clientId: String,
            type: String,
            mediaId: String,
            body: String?,
            replyToMessageId: String?,
            durationMs: Long?,
        ): DataResult<Message> = unsupported()

        override suspend fun search(
            conversationId: String,
            query: String,
            limit: Int,
        ): DataResult<Page<Message>> = unsupported()

        override suspend fun markDelivered(
            conversationId: String,
            messageIds: List<String>,
        ): DataResult<Unit> = unsupported()

        override suspend fun deleteMessage(messageId: String): DataResult<Unit> = unsupported()

        private fun <T> unsupported(): DataResult<T> = DataResult.Failure(DataError.NotConfigured("test"))
    }

    private fun controller(
        chat: ChatApi,
        store: ChatFilterStore = InMemoryChatFilterStore(),
    ): ChatListController = ChatListController(
        chat = chat,
        filters = store,
        scope = CoroutineScope(Dispatchers.Unconfined),
        clock = { now },
        zone = cairo,
    )

    @Test
    fun aLoadedListShowsTheRowsAndTheirCounts() {
        val chat = StubChat(DataResult.Success(Page(listOf(conversation("a", unread = 2), conversation("b")), null)))
        val state = controller(chat).also { it.refresh() }.state.value
        val ready = state as ChatListUiState.Ready
        assertEquals(2, ready.rows.size)
        assertEquals(2, ready.counts.all)
        assertEquals(1, ready.counts.unread)
        assertEquals(ChatFilter.All, ready.filter)
    }

    @Test
    fun anEmptyAccountGetsTheEmptyStateWithItsReason() {
        val chat = StubChat(DataResult.Success(Page(emptyList(), null)))
        val state = controller(chat).also { it.refresh() }.state.value
        assertTrue(state is ChatListUiState.Empty)
        assertTrue((state as ChatListUiState.Empty).reason.contains("محادثة"))
    }

    @Test
    fun theChosenFilterIsRememberedAndComesBackAfterARestart() {
        val store = InMemoryChatFilterStore()
        val chat = StubChat(DataResult.Success(Page(listOf(conversation("a", unread = 2), conversation("b")), null)))
        val first = controller(chat, store).also { it.refresh() }
        first.selectFilter(ChatFilter.Unread)
        assertEquals(ChatFilter.Unread, store.read())

        val second = controller(chat, store).also { it.refresh() }
        assertEquals(ChatFilter.Unread, second.filter)
        assertEquals(listOf("a"), (second.state.value as ChatListUiState.Ready).rows.map { it.id })
    }

    @Test
    fun aFilterWithNoServerSupportShowsItsReasonRatherThanAnEmptyList() {
        val chat = StubChat(DataResult.Success(Page(listOf(conversation("a", unread = 2)), null)))
        val c = controller(chat).also { it.refresh() }
        c.selectFilter(ChatFilter.Favorites)
        val empty = c.state.value as ChatListUiState.Empty
        assertTrue(empty.reason.contains("مفضلة"))
    }

    @Test
    fun markingReadCallsTheServerWithTheLastSeqAndClearsTheBadge() {
        val chat = StubChat(DataResult.Success(Page(listOf(conversation("a", unread = 2)), null)))
        val c = controller(chat).also { it.refresh() }
        val row = (c.state.value as ChatListUiState.Ready).rows.single()
        c.perform(ChatAction.MarkRead, row)

        assertEquals(listOf("a" to 7L), chat.readCalls)
        val after = c.state.value as ChatListUiState.Ready
        assertEquals(0, after.rows.single().unread)
        assertNull(after.notice)
    }

    @Test
    fun aRefusedReadKeepsTheBadgeAndSaysWhy() {
        val chat = StubChat(
            conversations = DataResult.Success(Page(listOf(conversation("a", unread = 2)), null)),
            markReadResult = DataResult.Failure(DataError.Transport("offline")),
        )
        val c = controller(chat).also { it.refresh() }
        c.perform(ChatAction.MarkRead, (c.state.value as ChatListUiState.Ready).rows.single())

        val after = c.state.value as ChatListUiState.Ready
        assertEquals(2, after.rows.single().unread)
        assertTrue(after.notice!!.contains("مفيش اتصال"))
    }

    @Test
    fun aSwipeWithNoEndpointChangesNothingAndNamesTheMissingCall() {
        val chat = StubChat(DataResult.Success(Page(listOf(conversation("a", unread = 2)), null)))
        val c = controller(chat).also { it.refresh() }
        val row = (c.state.value as ChatListUiState.Ready).rows.single()

        ChatAction.entries.filter { !it.wired }.forEach { action ->
            c.perform(action, row)
            val after = c.state.value as ChatListUiState.Ready
            assertEquals(2, after.rows.single().unread)
            assertEquals(action.unavailableReasonAr, after.notice)
        }
        assertTrue(chat.readCalls.isEmpty())
    }

    @Test
    fun aFailedFirstLoadIsTheErrorStateWithRetry() {
        val chat = StubChat(DataResult.Failure(DataError.Transport("offline")))
        val state = controller(chat).also { it.refresh() }.state.value
        val failed = state as ChatListUiState.Failed
        assertTrue(failed.canRetry)
        assertTrue(failed.message.contains("مفيش اتصال"))
    }

    @Test
    fun aFailedRefreshKeepsTheRowsAndSaysTheyAreStale() {
        val chat = StubChat(DataResult.Success(Page(listOf(conversation("a")), null)))
        val c = controller(chat).also { it.refresh() }
        chat.conversations = DataResult.Failure(DataError.Transport("offline"))
        c.refresh()

        val after = c.state.value as ChatListUiState.Ready
        assertEquals(1, after.rows.size)
        assertTrue(after.offline)
        assertTrue(after.notice!!.contains("آخر نسخة"))
    }

    @Test
    fun retryingAfterAFailureLoadsTheList() {
        val chat = StubChat(DataResult.Failure(DataError.Transport("offline")))
        val c = controller(chat).also { it.refresh() }
        assertTrue(c.state.value is ChatListUiState.Failed)

        chat.conversations = DataResult.Success(Page(listOf(conversation("a")), null))
        c.refresh()
        assertTrue(c.state.value is ChatListUiState.Ready)
    }

    private fun conversation(id: String, unread: Int = 0) = Conversation(
        id = id,
        type = "direct",
        groupId = null,
        groupName = null,
        peer = PublicUser(
            id = "u-$id",
            displayName = "أحمد",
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
        lastMessage = Message(
            id = "m-$id",
            conversationId = id,
            seq = 7,
            senderId = "u-$id",
            senderName = "أحمد",
            type = "text",
            body = "سلام",
            replyToMessageId = null,
            state = "sent",
            createdAt = "2026-12-13T10:30:00Z",
            deletedAt = null,
        ),
        createdAt = "2026-12-01T10:00:00Z",
    )
}
