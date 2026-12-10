package com.ramadanplus.data

import com.ramadanplus.data.fake.InMemoryBackend
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InMemoryChatTest {

    private var now = 1_800_000_000_000L
    private val backend = InMemoryBackend(clock = { now })
    private val chat = backend.chat
    private val ahmed = backend.addAccount("أحمد")
    private val sara = backend.addAccount("سارة")
    private val stranger = backend.addAccount("خالد")

    @Test
    fun `a direct conversation needs a friendship and is idempotent`() = runBlocking {
        backend.signInAs(ahmed.id)
        assertEquals("forbidden", chat.directConversation(sara.id).errorCode())

        backend.befriend(ahmed.id, sara.id)
        val first = chat.directConversation(sara.id).value()
        val again = chat.directConversation(sara.id).value()
        assertEquals(first.id, again.id)
        assertEquals("direct", first.type)
        assertEquals(sara.id, first.peer?.id)
    }

    @Test
    fun `seq is assigned by the backend and gaps are impossible`() = runBlocking {
        backend.befriend(ahmed.id, sara.id)
        val conversation = backend.conversationBetween(ahmed.id, sara.id)!!

        backend.signInAs(ahmed.id)
        chat.send(conversation, "c-1", "السلام عليكم").value()
        chat.send(conversation, "c-2", "كيف الحال؟").value()
        backend.signInAs(sara.id)
        chat.send(conversation, "c-3", "الحمد لله").value()

        assertEquals(listOf(1L, 2L, 3L), backend.messagesIn(conversation).map { it.seq })
    }

    @Test
    fun `the page is newest first and ordered by seq, not by the device clock`() = runBlocking {
        backend.befriend(ahmed.id, sara.id)
        val conversation = backend.conversationBetween(ahmed.id, sara.id)!!
        backend.signInAs(ahmed.id)

        chat.send(conversation, "c-1", "الأول").value()
        // The phone's clock jumps backwards, as a real device does on a timezone or NTP
        // correction. Ordering must not follow it.
        now -= 3_600_000L
        chat.send(conversation, "c-2", "الثاني").value()

        val page = chat.messages(conversation).value()
        assertEquals(listOf(2L, 1L), page.items.map { it.seq })
        assertTrue(
            "the newest message must carry the older timestamp here, or this test proves nothing",
            page.items.first().createdAt < page.items.last().createdAt,
        )
    }

    @Test
    fun `the same client id is the same message`() = runBlocking {
        backend.befriend(ahmed.id, sara.id)
        val conversation = backend.conversationBetween(ahmed.id, sara.id)!!
        backend.signInAs(ahmed.id)

        val first = chat.send(conversation, "client-abc", "مرة واحدة").value()
        val retry = chat.send(conversation, "client-abc", "مرة واحدة").value()

        assertEquals(first.id, retry.id)
        assertEquals(first.seq, retry.seq)
        assertEquals(1, backend.messagesIn(conversation).size)
    }

    @Test
    fun `a page pages backwards with a cursor`() = runBlocking {
        backend.befriend(ahmed.id, sara.id)
        val conversation = backend.conversationBetween(ahmed.id, sara.id)!!
        backend.signInAs(ahmed.id)
        repeat(5) { index -> chat.send(conversation, "c-$index", "رسالة $index").value() }

        val firstPage = chat.messages(conversation, limit = 2).value()
        assertEquals(listOf(5L, 4L), firstPage.items.map { it.seq })
        assertEquals("seq:4", firstPage.nextCursor)

        val secondPage = chat.messages(conversation, cursor = firstPage.nextCursor, limit = 2).value()
        assertEquals(listOf(3L, 2L), secondPage.items.map { it.seq })

        val lastPage = chat.messages(conversation, cursor = secondPage.nextCursor, limit = 2).value()
        assertEquals(listOf(1L), lastPage.items.map { it.seq })
        assertNull(lastPage.nextCursor)
    }

    @Test
    fun `unread comes from the server and reading moves the mark forward only`() = runBlocking {
        backend.befriend(ahmed.id, sara.id)
        val conversation = backend.conversationBetween(ahmed.id, sara.id)!!

        backend.signInAs(sara.id)
        chat.send(conversation, "c-1", "واحدة").value()
        chat.send(conversation, "c-2", "اثنتان").value()

        backend.signInAs(ahmed.id)
        assertEquals(2, chat.conversation(conversation).value().unreadCount)

        chat.markRead(conversation, upToSeq = 2).value()
        assertEquals(0, chat.conversation(conversation).value().unreadCount)
        assertEquals(2L, chat.conversation(conversation).value().myLastReadSeq)

        // A late, older mark must not move the position backwards.
        chat.markRead(conversation, upToSeq = 1).value()
        assertEquals(2L, chat.conversation(conversation).value().myLastReadSeq)
    }

    @Test
    fun `a stranger cannot read or write a conversation`() = runBlocking {
        backend.befriend(ahmed.id, sara.id)
        val conversation = backend.conversationBetween(ahmed.id, sara.id)!!

        backend.signInAs(stranger.id)
        assertEquals("not_found", chat.messages(conversation).errorCode())
        assertEquals("not_found", chat.send(conversation, "x-1", "دخيل").errorCode())
        assertEquals("not_found", chat.conversation(conversation).errorCode())
    }

    @Test
    fun `only the sender deletes, and a deleted message keeps its place`() = runBlocking {
        backend.befriend(ahmed.id, sara.id)
        val conversation = backend.conversationBetween(ahmed.id, sara.id)!!
        backend.signInAs(ahmed.id)
        val message = chat.send(conversation, "c-1", "سأحذفها").value()

        backend.signInAs(sara.id)
        assertEquals("forbidden", chat.deleteMessage(message.id).errorCode())

        backend.signInAs(ahmed.id)
        chat.deleteMessage(message.id).value()
        val deleted = backend.messagesIn(conversation).single()
        assertEquals(message.seq, deleted.seq)
        assertNull(deleted.body)
        assertTrue(deleted.deletedAt != null)
        assertEquals("not_found", chat.deleteMessage("msg_missing").errorCode())
    }

    @Test
    fun `an empty message is refused before it is sent`() = runBlocking {
        backend.befriend(ahmed.id, sara.id)
        val conversation = backend.conversationBetween(ahmed.id, sara.id)!!
        backend.signInAs(ahmed.id)

        assertEquals("validation_failed", chat.send(conversation, "c-1", "   ").errorCode())
        assertEquals("validation_failed", chat.send(conversation, " ", "نص").errorCode())
        assertEquals(0, backend.messagesIn(conversation).size)
    }

    @Test
    fun `unfriending stops new messages but keeps the conversation`() = runBlocking {
        backend.befriend(ahmed.id, sara.id)
        val conversation = backend.conversationBetween(ahmed.id, sara.id)!!
        backend.signInAs(ahmed.id)
        chat.send(conversation, "c-1", "قبل").value()

        backend.friends.remove(sara.id).value()
        assertEquals("forbidden", chat.send(conversation, "c-2", "بعد").errorCode())
        assertEquals(1, chat.messages(conversation).value().items.size)
    }
}
