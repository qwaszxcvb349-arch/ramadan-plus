package com.ramadanplus.ui.chat

import com.ramadanplus.data.DataResult
import com.ramadanplus.data.fake.InMemoryBackend
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Opening a chat by user id.
 *
 * The friends screens only know a user id, so this is the path that has to exist for a friendship
 * that was accepted days ago. Two things must hold: it is idempotent, and a refusal is a refusal
 * rather than an empty thread.
 */
class ChatWithUserControllerTest {

    private var now = 1_800_000_000_000L
    private val backend = InMemoryBackend(clock = { now })
    private val chat = backend.chat
    private val ahmed = backend.addAccount("أحمد")
    private val sara = backend.addAccount("سارة")
    private val stranger = backend.addAccount("خالد")

    @Test
    fun `opening the same friend twice answers the same conversation, with its history`() = runBlocking {
        backend.befriend(ahmed.id, sara.id)
        backend.signInAs(ahmed.id)

        val first = ChatWithUserController(chat, sara.id).resolve()
        assertTrue("expected a conversation, got $first", first is ChatWithUserState.Resolved)
        val conversationId = (first as ChatWithUserState.Resolved).conversationId

        chat.send(conversationId, "c-1", "السلام عليكم").value()

        val second = ChatWithUserController(chat, sara.id).resolve()
        assertEquals(ChatWithUserState.Resolved(conversationId), second)
        // The first conversation's history is still there: opening it again made nothing new.
        assertEquals(1, backend.messagesIn(conversationId).size)
        assertEquals(1, backend.conversations.size)
    }

    @Test
    fun `a person who is not a friend is refused, with the contract's code`() = runBlocking {
        backend.signInAs(ahmed.id)

        val state = ChatWithUserController(chat, stranger.id).resolve()

        assertTrue("expected a refusal, got $state", state is ChatWithUserState.Failed)
        assertEquals("forbidden", (state as ChatWithUserState.Failed).error.code)
        assertTrue(backend.conversations.isEmpty())
    }

    @Test
    fun `an id that is nobody's is not_found, not an empty conversation`() = runBlocking {
        backend.signInAs(ahmed.id)

        val state = ChatWithUserController(chat, "usr_nobody").resolve()

        assertEquals("not_found", (state as ChatWithUserState.Failed).error.code)
    }

    @Test
    fun `asking for a conversation with yourself is refused rather than created`() = runBlocking {
        backend.signInAs(ahmed.id)

        val state = ChatWithUserController(chat, ahmed.id).resolve()

        assertEquals("validation_failed", (state as ChatWithUserState.Failed).error.code)
    }

    @Test
    fun `a failed resolution never reports a conversation id to navigate to`() = runBlocking {
        backend.signInAs(ahmed.id)

        val state = ChatWithUserController(chat, stranger.id).resolve()

        assertTrue("nothing may navigate on a failure", state !is ChatWithUserState.Resolved)
    }

    private fun <T> DataResult<T>.value(): T = when (this) {
        is DataResult.Success -> value
        is DataResult.Failure -> throw AssertionError("expected success, got ${error.code}: ${error.message}")
    }
}
