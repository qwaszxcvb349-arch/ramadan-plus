package com.ramadanplus.ui.chat

import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.fake.InMemoryBackend
import java.util.TimeZone
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Searching across every conversation, not inside one.
 *
 * The server searches one conversation at a time, so this is the layer that runs it across the list
 * and groups the answers. What is proved here is what the screen draws: which conversation a hit
 * belongs to, that a conversation with no hits is left out, and that a search which stopped short
 * says so instead of reading as a complete one.
 */
class ChatAllSearchControllerTest {

    private val cairo = TimeZone.getTimeZone("Africa/Cairo")
    private var now = 1_800_000_000_000L
    private val backend = InMemoryBackend(clock = { now })
    private val chat = backend.chat
    private val ahmed = backend.addAccount("أحمد")
    private val sara = backend.addAccount("سارة")
    private val khaled = backend.addAccount("خالد")

    @Test
    fun `a query under two characters is never sent`() = runBlocking {
        backend.befriend(ahmed.id, sara.id)
        backend.signInAs(ahmed.id)
        val model = ChatAllSearchController(chat, cairo)
        assertTrue(model.search("خ", ahmed.id) is ChatAllSearchUiState.TooShort)
        assertTrue(model.search("   ", ahmed.id) is ChatAllSearchUiState.TooShort)
    }

    @Test
    fun `hits are grouped under the conversation they are in`() = runBlocking {
        backend.befriend(ahmed.id, sara.id)
        backend.befriend(ahmed.id, khaled.id)
        val withSara = backend.conversationBetween(ahmed.id, sara.id)!!
        val withKhaled = backend.conversationBetween(ahmed.id, khaled.id)!!

        backend.signInAs(sara.id)
        chat.send(withSara, "c1", "الختمة بدأت", null)
        backend.signInAs(khaled.id)
        chat.send(withKhaled, "c2", "مفيش ختمة النهاردة", null)
        chat.send(withKhaled, "c3", "كلام عادي", null)

        backend.signInAs(ahmed.id)
        val state = ChatAllSearchController(chat, cairo).search("ختمة", ahmed.id)
            as ChatAllSearchUiState.Ready

        assertEquals("two conversations have a hit", 2, state.groups.size)
        assertEquals("one hit in each of the two", 2, state.hitCount)
        assertFalse("nothing was skipped", state.truncated)
        val saraGroup = state.groups.first { it.conversationId == withSara }
        assertEquals("سارة", saraGroup.title)
        assertEquals("الختمة بدأت", saraGroup.hits.single().text)
        assertEquals(
            "the match is marked where it is",
            listOf(2..5),
            saraGroup.hits.single().ranges,
        )
        assertTrue(
            "a conversation with no hit is not in the list",
            state.groups.none { it.conversationId == withKhaled && it.hits.isEmpty() },
        )
    }

    @Test
    fun `a search that stops at the limit says how far it got`() = runBlocking {
        // One more conversation than the limit, each with a hit, so the search has to stop.
        val friends = (1..ChatSearchAll.MAX_CONVERSATIONS + 1).map { index ->
            backend.addAccount("صديق $index").also { backend.befriend(ahmed.id, it.id) }
        }
        friends.forEachIndexed { index, friend ->
            val conversation = backend.conversationBetween(ahmed.id, friend.id)!!
            backend.signInAs(friend.id)
            chat.send(conversation, "m$index", "ختمة $index", null)
        }

        backend.signInAs(ahmed.id)
        val state = ChatAllSearchController(chat, cairo).search("ختمة", ahmed.id)
            as ChatAllSearchUiState.Ready

        assertEquals("it searched the limit", ChatSearchAll.MAX_CONVERSATIONS, state.searched)
        assertEquals("and knows how many there were", friends.size, state.total)
        assertTrue("so it says it stopped short", state.truncated)
        assertEquals(ChatSearchAll.MAX_CONVERSATIONS, state.groups.size)
    }

    @Test
    fun `a search where every call is refused says why instead of showing nothing`() = runBlocking {
        backend.befriend(ahmed.id, sara.id)
        backend.conversationBetween(ahmed.id, sara.id)
        backend.signInAs(ahmed.id)

        val failing = object : com.ramadanplus.data.api.ChatApi by chat {
            override suspend fun search(
                conversationId: String,
                query: String,
                limit: Int,
            ): DataResult<com.ramadanplus.data.model.Page<com.ramadanplus.data.model.Message>> =
                DataResult.Failure(DataError.Transport("no route"))
        }
        val state = ChatAllSearchController(failing, cairo).search("ختمة", ahmed.id)
        assertTrue("the reason is the answer", state is ChatAllSearchUiState.Failed)
    }
}
