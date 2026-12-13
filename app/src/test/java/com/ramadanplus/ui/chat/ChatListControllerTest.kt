package com.ramadanplus.ui.chat

import com.ramadanplus.data.DataResult
import com.ramadanplus.data.chat.ChatEvent
import com.ramadanplus.data.fake.InMemoryBackend
import java.util.TimeZone
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The conversation list, against the real [com.ramadanplus.data.api.ChatApi] interface and the
 * contract's in-memory implementation.
 *
 * The fake is a test double, not the thing under test: the screen calls `ChatApi`, and these tests
 * drive that same interface, so what is proved here is the code the app ships, not a mock of it.
 */
class ChatListControllerTest {

    private val cairo = TimeZone.getTimeZone("Africa/Cairo")
    private var now = 1_800_000_000_000L
    private val backend = InMemoryBackend(clock = { now })
    private val chat = backend.chat
    private val ahmed = backend.addAccount("أحمد")
    private val sara = backend.addAccount("سارة")
    private val khaled = backend.addAccount("خالد")

    /**
     * The list is the first thing a person looks at, so a message that arrives while it is open has
     * to move it. The row is patched, not the list reloaded.
     */
    @Test
    fun `a new message patches its row and moves it to the top`() = runBlocking {
        backend.befriend(ahmed.id, sara.id)
        backend.befriend(ahmed.id, khaled.id)
        val withSara = backend.conversationBetween(ahmed.id, sara.id)!!
        val withKhaled = backend.conversationBetween(ahmed.id, khaled.id)!!

        backend.signInAs(ahmed.id)
        chat.send(withSara, "client-1", "رسالة قديمة", null)
        val model = ChatListController(chat, cairo)
        val loaded = model.load()
        val rows = (loaded as ChatListUiState.Ready).rows
        assertEquals(2, rows.size)

        // Sara writes; the event reaches the list.
        backend.signInAs(sara.id)
        val fromSara = (chat.send(withSara, "client-2", "وصلت؟", null) as DataResult.Success).value
        backend.signInAs(ahmed.id)

        val after = model.onEvent(ChatEvent.NewMessage(fromSara)) as ChatListUiState.Ready
        assertEquals("the row moves to the top", withSara, after.rows.first().conversationId)
        assertEquals("وصلت؟", after.rows.first().preview)
        assertEquals("and it carries the server's unread count", 1, after.rows.first().unreadCount)
        assertEquals("the other row is untouched", withKhaled, after.rows.last().conversationId)
    }

    @Test
    fun `a deletion re-reads just that row and a read receipt changes nothing`() = runBlocking {
        backend.befriend(ahmed.id, sara.id)
        val conversation = backend.conversationBetween(ahmed.id, sara.id)!!
        backend.signInAs(sara.id)
        val message = (chat.send(conversation, "client-1", "هتتشال", null) as DataResult.Success).value

        backend.signInAs(ahmed.id)
        val model = ChatListController(chat, cairo)
        val loaded = model.load() as ChatListUiState.Ready
        assertEquals("هتتشال", loaded.rows.single().preview)

        // Sara deletes it on her phone.
        backend.signInAs(sara.id)
        chat.deleteMessage(message.id)
        backend.signInAs(ahmed.id)

        val afterDelete = model.onEvent(ChatEvent.MessageDeleted(conversation, message.id))
            as ChatListUiState.Ready
        assertTrue("the preview is no longer the deleted text", afterDelete.rows.single().preview != "هتتشال")

        // A read receipt is not a row fact: the badge is this person's unread, not their reading.
        val before = afterDelete.rows
        val afterRead = model.onEvent(ChatEvent.ReadReceipt(conversation, sara.id, 1))
            as ChatListUiState.Ready
        assertEquals("the rows are untouched", before, afterRead.rows)
    }

    @Test
    fun `a refused row action keeps the rows and says why`() = runBlocking {
        backend.befriend(ahmed.id, sara.id)
        val withSara = backend.conversationBetween(ahmed.id, sara.id)!!
        backend.signInAs(ahmed.id)
        chat.send(withSara, "c-1", "السلام عليكم").value()

        val controller = ChatListController(chat, cairo)
        val before = controller.load() as ChatListUiState.Ready
        assertNull("nothing has failed yet", before.notice)

        // A conversation that is not this account's is refused by the service, the way a stale row
        // or a race with another device would be.
        val after = controller.setSettings("cnv-not-mine", archived = true) as ChatListUiState.Ready

        assertEquals(
            "the rows must not be thrown away by a refused action",
            before.rows.map { it.conversationId },
            after.rows.map { it.conversationId },
        )
        assertNotNull("the refusal has to reach the person", after.notice)
    }

    @Test
    fun `an unreadable archive is a failure, not an empty archive`() = runBlocking {
        backend.signOutOfEverything()
        val state = ChatListController(chat, cairo).loadArchived()

        assertTrue("expected a failure, got $state", state is ChatListUiState.Failed)
    }

    @Test
    fun `no conversations is an empty state, not an error and not a spinner`() = runBlocking {
        backend.signInAs(ahmed.id)
        val controller = ChatListController(chat, cairo)

        assertEquals(ChatListUiState.Empty, controller.load())
        assertEquals(ChatListUiState.Empty, controller.state)
    }

    @Test
    fun `a session that is not signed in fails with the contract's code`() = runBlocking {
        backend.signOutOfEverything()
        val state = ChatListController(chat, cairo).load()

        assertTrue("expected a failure, got $state", state is ChatListUiState.Failed)
        assertEquals("unauthorized", (state as ChatListUiState.Failed).error.code)
    }

    @Test
    fun `rows arrive in the server's order with the server's unread count`() = runBlocking {
        backend.befriend(ahmed.id, sara.id)
        backend.befriend(ahmed.id, khaled.id)
        val withSara = backend.conversationBetween(ahmed.id, sara.id)!!
        val withKhaled = backend.conversationBetween(ahmed.id, khaled.id)!!

        backend.signInAs(ahmed.id)
        chat.send(withSara, "c-1", "السلام عليكم").value()
        now += 60_000L
        chat.send(withKhaled, "c-2", "كيف حالك؟").value()
        // Sara answers after Khaled, so hers is the most recent conversation and comes first.
        now += 60_000L
        backend.signInAs(sara.id)
        chat.send(withSara, "c-3", "وعليكم السلام").value()
        chat.send(withSara, "c-4", "أخبارك؟").value()
        backend.signInAs(ahmed.id)

        val state = ChatListController(chat, cairo).load()
        assertTrue("expected rows, got $state", state is ChatListUiState.Ready)
        val rows = (state as ChatListUiState.Ready).rows

        assertEquals(listOf(withSara, withKhaled), rows.map { it.conversationId })
        assertEquals("سارة", rows[0].title)
        assertEquals("أخبارك؟", rows[0].preview)
        // Two messages from Sara that Ahmed has not read: the server counts them, not the app.
        assertEquals(2, rows[0].unreadCount)
        assertEquals("٢", rows[0].unreadLabel)
        assertEquals(0, rows[1].unreadCount)
        assertNull(rows[1].unreadLabel)
        assertEquals("خالد", rows[1].title)
        assertTrue(rows[0].timeLabel.isNotEmpty())
    }

    @Test
    fun `a group conversation is titled with the group, not with a member`() = runBlocking {
        backend.signInAs(ahmed.id)
        val group = backend.groups.create("أسرة أحمد", null).value()
        val conversation = chat.groupConversation(group.id).value()

        val state = ChatListController(chat, cairo).load()
        assertTrue("expected rows, got $state", state is ChatListUiState.Ready)
        val row = (state as ChatListUiState.Ready).rows.first { it.conversationId == conversation.id }

        assertEquals("أسرة أحمد", row.title)
        assertTrue(row.isGroup)
        // A conversation with no messages yet says so rather than showing an empty line.
        assertEquals(ChatFormat.NO_MESSAGES_YET, row.preview)
    }

    private fun <T> DataResult<T>.value(): T = when (this) {
        is DataResult.Success -> value
        is DataResult.Failure -> throw AssertionError("expected success, got ${error.code}: ${error.message}")
    }
}
