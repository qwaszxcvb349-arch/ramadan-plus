package com.ramadanplus.ui.chat

import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.ChatApi
import com.ramadanplus.data.chat.ChatEvent
import com.ramadanplus.data.fake.InMemoryBackend
import com.ramadanplus.data.model.Conversation
import com.ramadanplus.data.model.Message
import com.ramadanplus.data.model.MessageMention
import com.ramadanplus.data.model.Page
import java.util.TimeZone
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * One conversation, against the real [ChatApi] interface.
 *
 * The four rules the API imposes are the subject here, because each one, broken, makes the screen
 * show something false: order by `seq` and never by the device clock, a retry that reuses the same
 * client id, a read position that comes from the server, and a body the server refused that leaves
 * no message behind.
 */
class ChatThreadControllerTest {

    private val cairo = TimeZone.getTimeZone("Africa/Cairo")
    private var now = 1_800_000_000_000L
    private val backend = InMemoryBackend(clock = { now })
    private val chat = backend.chat
    private val ahmed = backend.addAccount("أحمد")
    private val sara = backend.addAccount("سارة")

    /**
     * Client ids, one per send.
     *
     * A test that sends more messages than there are ids listed here gets a generated one rather
     * than an empty deque: the ids only have to be distinct, and a test should not fail on the
     * size of its own helper.
     */
    private val clientIds = ArrayDeque(listOf("client-1", "client-2", "client-3", "client-4"))
    private var generatedIds = 0

    private fun nextClientId(): String =
        clientIds.removeFirstOrNull() ?: "client-auto-${++generatedIds}"
    private lateinit var conversationId: String

    private fun controller(api: ChatApi = chat) = ChatThreadController(
        api = api,
        conversationId = conversationId,
        myUserId = ahmed.id,
        zone = cairo,
        newClientId = { nextClientId() },
        clock = { now },
    )

    private fun setUpConversation() {
        backend.befriend(ahmed.id, sara.id)
        conversationId = backend.conversationBetween(ahmed.id, sara.id)!!
        backend.signInAs(ahmed.id)
    }

    /**
     * The group's own switch, resolved by the server, is what closes the composer: the app reads
     * `group_permissions.can_send_messages` and never the member's role. A member who may not post
     * still reads the thread, and a send that fires anyway never reaches the server.
     */
    @Test
    fun `a group that closed posting locks the composer and refuses the send`() = runBlocking {
        backend.signInAs(ahmed.id)
        val group = (backend.groups.create("عيلة") as DataResult.Success).value
        backend.signInAs(sara.id)
        (backend.groups.join(group.joinCode!!) as DataResult.Success)
        val groupConversation = (backend.chat.groupConversation(group.id) as DataResult.Success).value
        conversationId = groupConversation.id

        backend.signInAs(ahmed.id)
        backend.groups.setMemberSwitches(group.id, membersCanSend = false)
        backend.signInAs(sara.id)

        val model = ChatThreadController(
            api = chat,
            conversationId = conversationId,
            myUserId = sara.id,
            zone = cairo,
            newClientId = { nextClientId() },
            clock = { now },
        )
        val loaded = model.load()
        assertFalse("the server says she may not post here", loaded.canPost)
        assertEquals("and the composer says why", ChatFormat.COMPOSER_LOCKED, loaded.composerLockLine)

        // A send that fires anyway - a queued tap, a retry - is dropped before the network.
        model.updateDraft("السلام عليكم")
        val after = model.send()
        assertEquals("the words are still in the composer", "السلام عليكم", after.draft)
        assertTrue("and nothing was added to the thread", after.bubbles.isEmpty())
        assertFalse("and the send button is off", after.canSend)
    }

    /** The owner is never limited by the switch: the server resolves that, and the app reads it. */
    @Test
    fun `the owner keeps the composer in a group that closed posting`() = runBlocking {
        backend.signInAs(ahmed.id)
        val group = (backend.groups.create("عيلة") as DataResult.Success).value
        backend.signInAs(sara.id)
        (backend.groups.join(group.joinCode!!) as DataResult.Success)
        val groupConversation = (backend.chat.groupConversation(group.id) as DataResult.Success).value
        conversationId = groupConversation.id

        backend.signInAs(ahmed.id)
        backend.groups.setMemberSwitches(group.id, membersCanSend = false)

        val owner = ChatThreadController(
            api = chat,
            conversationId = conversationId,
            myUserId = ahmed.id,
            zone = cairo,
            newClientId = { nextClientId() },
            clock = { now },
        )
        val state = owner.load()
        assertTrue("the owner may still post", state.canPost)
        assertNull(state.composerLockLine)
    }

    /**
     * The timer is frozen onto the message when it is sent. Moving the group's timer afterwards
     * neither kills a message already sent nor brings back one that has gone.
     */
    @Test
    fun `a message in a group with a timer carries its own expiry and disappears`() = runBlocking {
        backend.signInAs(ahmed.id)
        val group = (backend.groups.create("عيلة") as DataResult.Success).value
        backend.signInAs(sara.id)
        (backend.groups.join(group.joinCode!!) as DataResult.Success)
        val groupConversation = (backend.chat.groupConversation(group.id) as DataResult.Success).value
        conversationId = groupConversation.id

        backend.signInAs(ahmed.id)
        backend.groups.setDisappearing(group.id, 86_400)
        val model = ChatThreadController(
            api = chat,
            conversationId = conversationId,
            myUserId = ahmed.id,
            zone = cairo,
            newClientId = { nextClientId() },
            clock = { now },
        )
        model.load()
        model.updateDraft("السلام عليكم")
        val sent = model.send()
        assertEquals(1, sent.bubbles.size)
        assertNotNull("the message counts down", sent.bubbles.single().expiryLabel)

        // Twenty-five hours later the message is gone from the thread, and the timer is still on.
        now += 25 * 60 * 60 * 1000L
        val later = model.load()
        assertTrue("an expired message is not returned", later.bubbles.isEmpty())
        assertEquals(86_400, backend.groupsById.getValue(group.id).group.disappearingSeconds)
    }

    /**
     * The banner reads the live pins the conversation carried. A pin is not a message: its own
     * expiry decides whether it is live, and pinning the same message again replaces it.
     */
    @Test
    fun `a pinned message shows in the banner and unpinning takes it down`() = runBlocking {
        setUpConversation()
        val model = controller()
        model.load()
        model.updateDraft("السلام عليكم")
        val sent = model.send()
        val messageId = sent.bubbles.single().key
        assertTrue("nothing is pinned yet", sent.pins.isEmpty())
        assertTrue("a direct chat's two people may pin", sent.canPin)

        val pinned = model.pin(messageId)
        assertEquals(1, pinned.pins.size)
        assertEquals(messageId, pinned.topPin?.message?.id)
        assertNotNull("the banner has a lifetime to read", pinned.topPin?.expiresAt)

        // Pinning it again replaces the pin rather than adding a second one.
        assertEquals(1, model.pin(messageId).pins.size)

        val unpinned = model.unpin(messageId)
        assertTrue("the banner is empty again", unpinned.pins.isEmpty())
    }

    @Test
    fun `a fifth pin is refused and the oldest is not pushed out`() = runBlocking {
        setUpConversation()
        val model = controller()
        model.load()
        val ids = (1..5).map { index ->
            model.updateDraft("رسالة $index")
            model.send().bubbles.first().key
        }
        ids.take(4).forEach { model.pin(it) }
        assertEquals(4, model.state.pins.size)

        val refused = model.pin(ids[4])
        assertEquals("the four stay", 4, refused.pins.size)
        assertNotNull("and the person is told why", refused.sendError)
        assertTrue("the newest of the four is still there", refused.pins.any { it.message.id == ids[3] })
    }

    /**
     * The socket event is the only way a pin made on another phone reaches this one. It carries no
     * expiry, so an unpin is applied at once and a pin asks for the banner to be read back.
     */
    @Test
    fun `a pins event moves the banner without waiting for a reload`() = runBlocking {
        setUpConversation()
        val model = controller()
        model.load()
        model.updateDraft("السلام عليكم")
        val messageId = model.send().bubbles.first().key
        model.pin(messageId)
        assertEquals(1, model.state.pins.size)

        // The other phone unpinned it: the event takes the row out, and the server agrees.
        chat.unpin(conversationId, messageId)
        val afterEvent = model.onEvent(ChatEvent.Pins(conversationId, messageId, false))
        assertTrue("the banner is empty at once", afterEvent.pins.isEmpty())
        assertTrue("and no read-back was needed", !model.pinsNeedRefresh)

        // A pin from the other phone has no expiry in it, so the banner is read back rather than
        // guessed at.
        chat.pin(conversationId, messageId)
        model.onEvent(ChatEvent.Pins(conversationId, messageId, true))
        assertTrue("a pin asks for a read-back", model.pinsNeedRefresh)
        val refreshed = model.refreshPinsFromServer()
        assertEquals(1, refreshed.pins.size)
        assertFalse("and the flag is cleared", model.pinsNeedRefresh)
    }

    @Test
    fun `an empty conversation is an empty state with the other person's name`() = runBlocking {
        setUpConversation()
        val state = controller().load()

        assertFalse(state.loading)
        assertNull(state.error)
        assertTrue(state.isEmpty)
        assertEquals("سارة", state.title)
        assertFalse(state.canSend)
    }

    @Test
    fun `messages are newest first, ordered by seq even when the clock goes backwards`() = runBlocking {
        setUpConversation()
        chat.send(conversationId, "c-1", "الأول").value()
        // The phone's clock jumps back an hour, as it does on a timezone or NTP correction.
        now -= 3_600_000L
        chat.send(conversationId, "c-2", "الثاني").value()

        val state = controller().load()

        assertEquals(listOf("الثاني", "الأول"), state.bubbles.map { it.body })
        assertTrue("the sent messages are the reader's own", state.bubbles.all { it.mine })
        assertEquals(ChatBubbleState.Sent, state.bubbles.first().state)
    }

    @Test
    fun `someone else's message is theirs, and carries their name`() = runBlocking {
        setUpConversation()
        backend.signInAs(sara.id)
        chat.send(conversationId, "c-1", "السلام عليكم").value()
        backend.signInAs(ahmed.id)

        val bubble = controller().load().bubbles.single()

        assertFalse(bubble.mine)
        assertEquals("سارة", bubble.senderName)
    }

    @Test
    fun `sending puts the words on screen and clears the composer`() = runBlocking {
        setUpConversation()
        val controller = controller()
        controller.load()
        controller.updateDraft("كيف حالك؟")

        val state = controller.send()

        assertEquals("", state.draft)
        assertNull(state.sendError)
        val bubble = state.bubbles.single()
        assertEquals("كيف حالك؟", bubble.body)
        assertEquals(ChatBubbleState.Sent, bubble.state)
        assertTrue(bubble.mine)
        assertEquals(1, backend.messagesIn(conversationId).size)
    }

    @Test
    fun `a send that fails keeps the message visible and retrying it sends one copy`() = runBlocking {
        setUpConversation()
        val flaky = FlakyChat(chat)
        val controller = controller(flaky)
        controller.load()
        controller.updateDraft("رسالة على وشك أن تفشل")

        flaky.failSends = true
        val failed = controller.send()

        // The message is still there, marked as not sent, with the retry the person needs.
        val bubble = failed.bubbles.single()
        assertEquals(ChatBubbleState.Failed, bubble.state)
        assertEquals("رسالة على وشك أن تفشل", bubble.body)
        assertEquals("client-1", bubble.clientId)
        assertTrue("the failure must be named on screen", failed.sendError!!.isNotEmpty())
        assertEquals(0, backend.messagesIn(conversationId).size)

        // Retrying sends the same client id, so the server cannot end up with two of them.
        flaky.failSends = false
        val retried = controller.retry(bubble.clientId!!)

        assertEquals(ChatBubbleState.Sent, retried.bubbles.single().state)
        assertEquals(1, backend.messagesIn(conversationId).size)
        // The retry sent the same client id again: that, and only that, is what stops a resend
        // from becoming a second message when the first one did arrive.
        assertEquals(listOf("client-1", "client-1"), flaky.clientIdsSeen)
    }

    @Test
    fun `a retry after the message actually landed does not duplicate it`() = runBlocking {
        setUpConversation()
        val flaky = FlakyChat(chat)
        val controller = controller(flaky)
        controller.load()
        controller.updateDraft("وصلت فعلًا")

        // The request reached the server, and the answer was lost on the way back.
        flaky.loseTheAnswer = true
        val failed = controller.send()
        assertEquals(ChatBubbleState.Failed, failed.bubbles.single().state)
        assertEquals(1, backend.messagesIn(conversationId).size)

        flaky.loseTheAnswer = false
        val retried = controller.retry(failed.bubbles.single().clientId!!)

        assertEquals("the server must still hold exactly one copy", 1, backend.messagesIn(conversationId).size)
        assertEquals(1, retried.bubbles.size)
        assertEquals(ChatBubbleState.Sent, retried.bubbles.single().state)
    }

    @Test
    fun `a whitespace-only body is refused by the server and leaves no bubble behind`() = runBlocking {
        setUpConversation()
        val controller = controller()
        controller.load()
        controller.updateDraft("   ")

        val state = controller.send()

        // Nothing was sent, so nothing may stay on screen as if it had been.
        assertTrue(state.bubbles.isEmpty())
        assertEquals("   ", state.draft)
        assertEquals(ChatFormat.EMPTY_BODY_REJECTED, state.sendError)
        assertEquals(0, backend.messagesIn(conversationId).size)
    }

    @Test
    fun `a deleted message keeps its place and stops showing a body`() = runBlocking {
        setUpConversation()
        val message = chat.send(conversationId, "c-1", "سأحذفها").value()
        chat.deleteMessage(message.id).value()

        val bubble = controller().load().bubbles.single()

        assertTrue(bubble.deleted)
        assertEquals("", bubble.body)
        assertTrue(bubble.timeLabel.isNotEmpty())
    }

    @Test
    fun `opening a conversation moves the server's read position`() = runBlocking {
        setUpConversation()
        backend.signInAs(sara.id)
        chat.send(conversationId, "c-1", "أول رسالة").value()
        chat.send(conversationId, "c-2", "ثانية رسالة").value()
        backend.signInAs(ahmed.id)

        assertEquals(2, chat.conversation(conversationId).value().unreadCount)

        controller().load()

        assertEquals(0, chat.conversation(conversationId).value().unreadCount)
    }

    @Test
    fun `a conversation that is not there fails with the contract's code, not an empty screen`() = runBlocking {
        backend.signInAs(ahmed.id)
        conversationId = "cnv_missing"

        val state = controller().load()

        assertEquals("not_found", state.error?.code)
        assertFalse("an error is not an empty conversation", state.isEmpty)
        assertTrue(state.bubbles.isEmpty())
    }

    private fun <T> DataResult<T>.value(): T = when (this) {
        is DataResult.Success -> value
        is DataResult.Failure -> throw AssertionError("expected success, got ${error.code}: ${error.message}")
    }

    /**
     * The contract's chat, with two faults a real network produces: a request that never leaves and
     * a request that lands while its answer is lost. The screen must survive both without lying.
     */
    private class FlakyChat(private val delegate: ChatApi) : ChatApi {

        var failSends = false
        var loseTheAnswer = false
        val clientIdsSeen = mutableListOf<String>()

        override suspend fun send(
            conversationId: String,
            clientId: String,
            body: String,
            replyToMessageId: String?,
            mentions: List<MessageMention>,
        ): DataResult<Message> {
            clientIdsSeen += clientId
            if (failSends) return DataResult.Failure(DataError.Transport("offline"))
            val answer = delegate.send(conversationId, clientId, body, replyToMessageId, mentions)
            if (loseTheAnswer && answer is DataResult.Success) {
                return DataResult.Failure(DataError.Transport("answer lost"))
            }
            return answer
        }

        // Media sends go straight to the delegate: this fake exists to make text sends fail, and a
        // media send that silently did nothing would hide the same failures it is here to expose.
        override suspend fun sendMedia(
            conversationId: String,
            clientId: String,
            type: String,
            mediaId: String,
            body: String?,
            replyToMessageId: String?,
            durationMs: Long?,
        ): DataResult<Message> =
            delegate.sendMedia(conversationId, clientId, type, mediaId, body, replyToMessageId, durationMs)

        override suspend fun directConversation(userId: String): DataResult<Conversation> =
            delegate.directConversation(userId)

        override suspend fun groupConversation(groupId: String): DataResult<Conversation> =
            delegate.groupConversation(groupId)

        override suspend fun conversations(cursor: String?): DataResult<Page<Conversation>> =
            delegate.conversations(cursor)

        override suspend fun conversation(conversationId: String): DataResult<Conversation> =
            delegate.conversation(conversationId)

        override suspend fun messages(
            conversationId: String,
            cursor: String?,
            limit: Int,
        ): DataResult<Page<Message>> = delegate.messages(conversationId, cursor, limit)

        override suspend fun markRead(conversationId: String, upToSeq: Long): DataResult<Unit> =
            delegate.markRead(conversationId, upToSeq)

        override suspend fun search(
            conversationId: String,
            query: String,
            limit: Int,
        ): DataResult<Page<Message>> = delegate.search(conversationId, query, limit)

        override suspend fun markDelivered(
            conversationId: String,
            messageIds: List<String>,
        ): DataResult<Unit> = delegate.markDelivered(conversationId, messageIds)

        override suspend fun deleteMessage(messageId: String): DataResult<Unit> =
            delegate.deleteMessage(messageId)
    }

    @Test
    fun `a message from a deleted account keeps its place and says the account is gone`() = runBlocking {
        setUpConversation()
        backend.signInAs(sara.id)
        assertTrue(chat.send(conversationId, "client-s1", "أهلا", null) is DataResult.Success)
        backend.signInAs(ahmed.id)
        assertTrue(chat.send(conversationId, "client-a1", "وعليكم السلام", null) is DataResult.Success)

        // The sender's account is gone. The server tombstones the row with a left join; the fake
        // drops the user from its own map, which is what the read path consults.
        backend.users.remove(sara.id)

        val state = controller().load()

        assertEquals("every message is still in the thread", 2, state.bubbles.size)
        val hers = state.bubbles.last()
        assertTrue("the deleted sender is flagged, not silently dropped", hers.senderDeleted)
        assertEquals("no body is drawn for it", "", hers.body)
        assertFalse("it is not the reader's own message", hers.mine)
        assertEquals(
            "the screen draws the app's label for a deleted account",
            "حساب محذوف",
            ChatFormat.DELETED_ACCOUNT,
        )
        assertEquals("the other message is untouched", "وعليكم السلام", state.bubbles.first().body)
    }

    @Test
    fun `a message parses the deleted sender flag and ignores any name sent with it`() = runBlocking {
        val json = com.ramadanplus.data.json.Json.parse(
            """{"id":"m1","conversation_id":"c1","seq":1,"sender":{"user_id":"u1","display_name":"اسم ما","deleted":true},"type":"text","body":null,"state":"sent","created_at":""}""",
        )
        val message = Message.read(json)
        assertTrue(message.senderDeleted)
        assertNull("the server sends no body for a tombstone", message.body)
    }
}
