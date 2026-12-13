package com.ramadanplus.ui.chat

import com.ramadanplus.data.DataResult
import com.ramadanplus.data.fake.InMemoryBackend
import com.ramadanplus.data.json.Json
import com.ramadanplus.data.model.ChatMember
import com.ramadanplus.data.model.GroupMember
import com.ramadanplus.data.model.Message
import com.ramadanplus.data.model.MessageMention
import java.util.TimeZone
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Mentions in a group: the @ list, the reference that travels, and the marking in the bubble.
 *
 * The two facts that must not blur are the subject of most of this: the id is the mention (so a
 * rename does not break it, and a name deleted from the composer cannot send a mention), and the
 * name is only what the bubble can mark.
 */
class ChatMentionTest {

    private val cairo = TimeZone.getTimeZone("Africa/Cairo")
    private var now = 1_800_000_000_000L
    private val backend = InMemoryBackend(clock = { now })
    private val chat = backend.chat
    private val ahmed = backend.addAccount("أحمد")
    private val sara = backend.addAccount("سارة")
    private val khaled = backend.addAccount("خالد")

    private val clientIds = ArrayDeque(listOf("client-1", "client-2", "client-3"))
    private lateinit var groupConversationId: String
    private lateinit var directConversationId: String

    private fun controller(conversationId: String, withGroups: Boolean = true) = ChatThreadController(
        api = chat,
        conversationId = conversationId,
        myUserId = ahmed.id,
        zone = cairo,
        newClientId = { clientIds.removeFirst() },
        clock = { now },
        groups = if (withGroups) backend.groups else null,
    )

    /** A group with the two other accounts in it, signed in as Ahmed. */
    private fun setUpGroup() = runBlocking {
        backend.signInAs(ahmed.id)
        val group = (backend.groups.create("فريق") as DataResult.Success).value
        groupConversationId = group.conversationId!!
        val stored = backend.groupOf(group.id)!!
        for ((index, account) in listOf(sara, khaled).withIndex()) {
            stored.members += GroupMember(
                userId = account.id,
                displayName = account.displayName,
                avatarUrl = null,
                role = "member",
                joinedAt = backend.now(),
                points = 0,
            )
            backend.conversations.getValue(groupConversationId).memberIds += account.id
            now += 1_000L + index
        }
    }

    private fun setUpDirect() = runBlocking {
        backend.befriend(ahmed.id, sara.id)
        backend.signInAs(ahmed.id)
        directConversationId = backend.conversationBetween(ahmed.id, sara.id)!!
    }

    @Test
    fun `typing an at sign in a group opens the member list, and it narrows as the name is typed`() =
        runBlocking {
            setUpGroup()
            val controller = controller(groupConversationId)
            val loaded = controller.load()

            assertTrue("a group is where a mention can be made", loaded.isGroup)
            assertEquals(setOf(sara.displayName, khaled.displayName), loaded.members.map { it.name }.toSet())
            assertFalse("no list before an @ is typed", loaded.mentionPickerOpen)

            val opened = controller.updateDraft("@")
            assertTrue(opened.mentionPickerOpen)
            assertEquals(2, opened.mentionChoices.size)

            val narrowed = controller.updateDraft("@سا")
            assertEquals(listOf(sara.displayName), narrowed.mentionChoices.map { it.name })

            val nothing = controller.updateDraft("@زز")
            assertTrue(nothing.mentionPickerOpen)
            assertTrue("a name that matches nobody says so", nothing.mentionChoicesEmpty)
        }

    @Test
    fun `picking a member writes the name into the message and keeps the id`() = runBlocking {
        setUpGroup()
        val controller = controller(groupConversationId)
        controller.load()

        controller.updateDraft("@")
        val picked = controller.pickMention(sara.id)

        assertEquals("@${sara.displayName} ", picked.draft)
        assertEquals(listOf(MessageMention(sara.id, sara.displayName)), picked.pendingMentions)
        assertNull("the list closes once a name is picked", picked.mentionQuery)
    }

    @Test
    fun `sending carries the member ids, not just the names in the text`() = runBlocking {
        setUpGroup()
        val controller = controller(groupConversationId)
        controller.load()
        controller.updateDraft("يا @")
        controller.pickMention(sara.id)
        controller.updateDraft(controller.state.draft + "شوفي ده")

        controller.send()

        val page = (chat.messages(groupConversationId) as DataResult.Success).value
        val sent = page.items.first()
        assertEquals(listOf(sara.id), sent.mentions.map { it.userId })
        assertEquals(sara.displayName, sent.mentions.first().name)
        assertTrue(sent.body!!.contains("@${sara.displayName}"))
    }

    @Test
    fun `a name deleted from the draft is not mentioned any more`() = runBlocking {
        setUpGroup()
        val controller = controller(groupConversationId)
        controller.load()
        controller.pickMention(sara.id)

        val emptied = controller.updateDraft("رسالة بلا إشارة")
        assertTrue(emptied.pendingMentions.isEmpty())

        controller.send()
        val sent = (chat.messages(groupConversationId) as DataResult.Success).value.items.first()
        assertTrue("nothing was mentioned", sent.mentions.isEmpty())
    }

    @Test
    fun `a mention is marked in the bubble, and the reader's own mention is marked as theirs`() {
        val body = "مرحبا @سارة و @خالد"
        val spans = ChatMentions.spans(
            body,
            listOf(BubbleMention("سارة", isMe = true), BubbleMention("خالد", isMe = false)),
        )

        assertEquals(2, spans.size)
        assertEquals("@سارة", body.substring(spans[0].start, spans[0].end))
        assertEquals("@سارة", spans[0].label)
        assertTrue("the reader's own mention is the one marked for them", spans[0].isMe)
        assertEquals("@خالد", body.substring(spans[1].start, spans[1].end))
        assertFalse(spans[1].isMe)
    }

    @Test
    fun `a member who renamed is drawn with the name the server has now`() {
        // The body still says the name that was typed; the server's mention_users says سارة أحمد.
        val body = "يا @سارة شوفي ده"
        val spans = ChatMentions.spans(body, listOf(BubbleMention("سارة أحمد", isMe = false)))

        assertEquals(1, spans.size)
        assertEquals("the span is where the typed name is", "@سارة", body.substring(spans[0].start, spans[0].end))
        assertEquals("the label is the current name", "@سارة أحمد", spans[0].label)
    }

    @Test
    fun `a mention read from the server carries the current name`() {
        val json = Json.parse(
            """
            {"id":"msg-3","conversation_id":"c-1","seq":3,
             "sender":{"user_id":"u-1","display_name":"أحمد"},
             "type":"text","body":"يا @سارة","mentions":["u-2"],
             "mention_users":[{"user_id":"u-2","display_name":"سارة أحمد","avatar_url":null}],
             "state":"sent","created_at":"2026-12-13T07:00:00Z"}
            """.trimIndent(),
        )

        assertEquals(listOf(MessageMention("u-2", "سارة أحمد")), Message.read(json).mentions)
    }

    @Test
    fun `a mention of a renamed member still points at that member`() = runBlocking {
        setUpGroup()
        val controller = controller(groupConversationId)
        controller.load()
        controller.updateDraft("أهلا @")
        controller.pickMention(sara.id)
        controller.send()

        // Sara renames herself after the message was sent. The message still carries her id.
        val stored = backend.groupOf(backend.conversations.getValue(groupConversationId).groupId!!)!!
        val index = stored.members.indexOfFirst { it.userId == sara.id }
        stored.members[index] = stored.members[index].copy(displayName = "سارة أحمد")

        val reloaded = controller.load()
        val bubble = reloaded.bubbles.first { it.body.contains("@${sara.displayName}") }
        assertEquals("the id still says who was mentioned", 1, bubble.mentions.size)
        assertFalse("the mention is of somebody else, not the reader", bubble.mentionsMe)
    }

    @Test
    fun `a direct conversation has no member list`() = runBlocking {
        setUpDirect()
        val controller = controller(directConversationId)
        val loaded = controller.load()

        assertFalse(loaded.isGroup)
        assertFalse(controller.updateDraft("@").mentionPickerOpen)
    }

    @Test
    fun `a mention read off the wire keeps its id and the name that was written`() {
        val json = Json.parse(
            """
            {"id":"msg-1","conversation_id":"c-1","seq":1,
             "sender":{"user_id":"u-1","display_name":"أحمد"},
             "type":"text","body":"يا @سارة",
             "mentions":["u-2"],
             "mention_users":[{"user_id":"u-2","display_name":"سارة","avatar_url":null}],
             "state":"sent","created_at":"2026-12-13T07:00:00Z"}
            """.trimIndent(),
        )

        val message = Message.read(json)

        assertEquals(listOf(MessageMention("u-2", "سارة")), message.mentions)
    }

    @Test
    fun `a message with no mentions carries none`() {
        val json = Json.parse(
            """
            {"id":"msg-2","conversation_id":"c-1","seq":2,
             "sender":{"user_id":"u-1","display_name":"أحمد"},
             "type":"text","body":"بلا إشارة","state":"sent",
             "created_at":"2026-12-13T07:00:00Z"}
            """.trimIndent(),
        )

        assertTrue(Message.read(json).mentions.isEmpty())
    }

    @Test
    fun `the picker folds the letters Arabic writes two ways`() {
        val members = listOf(ChatMember("u-1", "أحمد"), ChatMember("u-2", "سارة"))

        assertEquals(listOf("أحمد"), ChatMentions.filter(members, "احمد").map { it.name })
    }
}
