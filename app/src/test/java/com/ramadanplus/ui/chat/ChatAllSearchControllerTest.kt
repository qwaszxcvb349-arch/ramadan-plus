package com.ramadanplus.ui.chat

import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.fake.InMemoryBackend
import java.util.TimeZone
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Searching across every conversation, in one call.
 *
 * The server does the searching and the filtering: membership is its join, not a check here. What
 * these tests prove is what the screen draws from that one answer - which conversation each hit
 * belongs to, that a conversation with no hit is left out, and that a refused search says why
 * instead of reading as "there is nothing in your chats".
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
    fun `one call returns hits grouped under the conversation they are in`() = runBlocking {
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
        assertEquals("two hits in all", 2, state.hitCount)
        val saraGroup = state.groups.first { it.conversationId == withSara }
        assertEquals("سارة", saraGroup.title)
        assertFalse(saraGroup.isGroup)
        assertEquals("الختمة بدأت", saraGroup.hits.single().text)
        // The match is marked where it actually is: "الختمة" holds "ختمة" from index 2 to 5.
        assertEquals(listOf(2..5), saraGroup.hits.single().ranges)
        assertTrue(
            "a conversation with no hit is not in the list",
            state.groups.none { it.conversationId == withKhaled && it.hits.isEmpty() },
        )
    }

    @Test
    fun `a conversation the person left cannot appear in the results`() = runBlocking {
        backend.signInAs(ahmed.id)
        val group = (backend.groups.create("عيلة") as DataResult.Success).value
        backend.signInAs(sara.id)
        (backend.groups.join(group.joinCode!!) as DataResult.Success)
        val groupConversation = (backend.groups.groupConversation(group.id) as DataResult.Success).value
        chat.send(groupConversation.id, "c1", "الختمة بدأت", null)

        val before = ChatAllSearchController(chat, cairo).search("ختمة", sara.id)
            as ChatAllSearchUiState.Ready
        assertEquals("she finds it while she is a member", 1, before.hitCount)

        backend.groups.leave(group.id)
        val after = ChatAllSearchController(chat, cairo).search("ختمة", sara.id)
            as ChatAllSearchUiState.Ready
        assertTrue("and not after she leaves", after.isEmpty)
    }

    @Test
    fun `a page that is not the last one says there is more, and the next page continues it`() =
        runBlocking {
            backend.befriend(ahmed.id, sara.id)
            val withSara = backend.conversationBetween(ahmed.id, sara.id)!!
            backend.signInAs(sara.id)
            // One more hit than a page holds, so the server has a next page to give.
            repeat(ChatSearchAll.PAGE_SIZE + 1) { index ->
                chat.send(withSara, "c$index", "ختمة $index", null)
            }

            backend.signInAs(ahmed.id)
            val model = ChatAllSearchController(chat, cairo)
            val first = model.search("ختمة", ahmed.id) as ChatAllSearchUiState.Ready
            assertEquals("a full page", ChatSearchAll.PAGE_SIZE, first.hitCount)
            assertNotNull("and it says there is more", first.nextCursor)

            val second = model.more(first, ahmed.id) as ChatAllSearchUiState.Ready
            assertEquals("the next page continues the same conversation", 1, second.groups.size)
            assertEquals(
                "and holds every hit in all",
                ChatSearchAll.PAGE_SIZE + 1,
                second.hitCount,
            )
            assertNull("with nothing left over", second.nextCursor)
        }

    @Test
    fun `a refused search says why instead of showing nothing`() = runBlocking {
        backend.befriend(ahmed.id, sara.id)
        backend.conversationBetween(ahmed.id, sara.id)
        backend.signInAs(ahmed.id)

        val failing = object : com.ramadanplus.data.api.ChatApi by chat {
            override suspend fun searchEverywhere(
                query: String,
                limit: Int,
                cursor: String?,
            ): DataResult<com.ramadanplus.data.model.Page<com.ramadanplus.data.model.SearchHitMessage>> =
                DataResult.Failure(DataError.Transport("no route"))
        }
        val state = ChatAllSearchController(failing, cairo).search("ختمة", ahmed.id)
        assertTrue("the reason is the answer", state is ChatAllSearchUiState.Failed)
    }
}
