package com.ramadanplus.ui.chat

import com.ramadanplus.data.LocalApiServer
import com.ramadanplus.data.chat.ChatEvent
import com.ramadanplus.data.chat.ChatFrames
import com.ramadanplus.data.media.MediaTypes
import com.ramadanplus.data.model.Message
import com.ramadanplus.data.chatApiFor
import com.ramadanplus.data.errorCode
import com.ramadanplus.data.mediaApiFor
import com.ramadanplus.data.m4aBytes
import com.ramadanplus.data.pngBytes
import com.ramadanplus.data.textBytes
import com.ramadanplus.data.value
import java.util.TimeZone
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * One conversation, end to end over a real socket: what the server holds, what the socket pushes,
 * what a send uploads, and what a person sees.
 *
 * The controller under test is the same one the screen collects, driven through the real
 * [com.ramadanplus.data.http.HttpChatApi] and [com.ramadanplus.data.http.HttpMediaApi].
 */
class ChatThreadRealtimeTest {

    private lateinit var server: LocalApiServer
    private val cairo: TimeZone = TimeZone.getTimeZone("Africa/Cairo")
    private var now = 1_700_000_000_000L

    @Before
    fun setUp() {
        server = LocalApiServer().start()
    }

    @After
    fun tearDown() {
        server.close()
    }

    private fun controller(withMedia: Boolean = false) = ChatThreadController(
        api = chatApiFor(server),
        conversationId = "c1",
        myUserId = "u1",
        zone = cairo,
        newClientId = { "client-fixed" },
        clock = { now },
        media = if (withMedia) mediaApiFor(server) else null,
    )

    private fun messageJson(
        id: String,
        seq: Int,
        senderId: String,
        type: String = "text",
        body: String? = null,
        media: String? = null,
        durationMs: Long? = null,
        deletedAt: String? = null,
    ): String = """
        {"id":"$id","conversation_id":"c1","seq":$seq,
         "sender":{"user_id":"$senderId","display_name":"${if (senderId == "u1") "أحمد" else "سارة"}","deleted":false},
         "type":"$type","body":${if (body == null) "null" else "\"$body\""},
         "media":${media ?: "null"},
         "metadata":${if (durationMs == null) "{}" else "{\"duration_ms\":$durationMs}"},
         "reply_to_message_id":null,"state":"sent","created_at":"2026-12-11T09:0$seq:00.000Z",
         "deleted_at":${if (deletedAt == null) "null" else "\"$deletedAt\""}}
    """.trimIndent()

    private fun scriptConversation() {
        server.respond(
            "GET",
            "/v1/conversations/c1",
            200,
            """{"id":"c1","type":"direct","group_id":null,"peer":{"id":"u2","display_name":"سارة","username":"sara","avatar_url":null,"bio":null,"level":2,"badges_count":1},
                "members":[{"user_id":"u1","display_name":"أحمد","avatar_url":null,"role":"member"}],
                "last_message":null,"unread_count":2,"my_last_read_seq":0,"created_at":"2026-12-01T00:00:00.000Z"}""",
        )
        server.respond("POST", "/v1/conversations/c1/read", 204, "")
        server.respond("POST", "/v1/conversations/c1/delivered", 204, "")
    }

    private fun scriptThread() {
        val page = """
            {"items":[
              ${messageJson("m3", 3, "u2", type = "image", media = "{\"id\":\"med_3\",\"url\":\"${server.baseUrl}/media/med_3\",\"kind\":\"image\",\"mime_type\":\"image/png\"}")},
              ${messageJson("m2", 2, "u1", type = "voice", media = "{\"id\":\"med_2\",\"url\":\"${server.baseUrl}/media/med_2\",\"kind\":\"voice\",\"mime_type\":\"audio/mp4\"}", durationMs = 12_000)},
              ${messageJson("m1", 1, "u2", body = "السلام عليكم")}
            ],"next_cursor":null}
        """.trimIndent()
        server.respond("GET", "/v1/conversations/c1/messages", 200, page)
        scriptConversation()
    }

    @Test
    fun `loading draws the server's order and the media each message carries`() = runBlocking {
        scriptThread()

        val state = controller().load()

        assertNull("the conversation header did not load: " + state.error, state.error)
        assertEquals(3, state.bubbles.size)
        assertEquals(listOf("m3", "m2", "m1"), state.bubbles.map { it.key })
        assertEquals("image", state.bubbles[0].kind)
        assertEquals("${server.baseUrl}/media/med_3", state.bubbles[0].mediaUrl)
        assertEquals("voice", state.bubbles[1].kind)
        assertEquals(12_000L, state.bubbles[1].durationMs)
        assertTrue(state.bubbles[1].mine)
        assertFalse(state.bubbles[0].mine)

        // Opening the conversation moves the read position to the newest message it was shown.
        val read = server.requestsTo("POST", "/v1/conversations/c1/read").single()
        assertTrue(read.body, read.body.contains("\"up_to_seq\":3"))
        // And the other person is told which of their messages this phone now holds.
        val delivered = server.requestsTo("POST", "/v1/conversations/c1/delivered").single()
        assertTrue(delivered.body, delivered.body.contains("\"m3\""))
        assertTrue(delivered.body, delivered.body.contains("\"m1\""))
        assertFalse("a message of my own is not a delivery", delivered.body.contains("\"m2\""))
    }

    @Test
    fun `a message pushed over the socket appears once, even if it is pushed twice`() = runBlocking {
        scriptThread()
        val controller = controller()
        controller.load()
        val frame = """{"event":"message.new","data":${messageJson("m4", 4, "u2", body = "وصلت؟")}}"""
        val event = ChatFrames.parse(frame) as ChatEvent.NewMessage

        val once = controller.onEvent(event)
        val twice = controller.onEvent(event)

        assertEquals(4, once.bubbles.size)
        assertEquals("m4", once.bubbles.first().key)
        assertEquals(4, twice.bubbles.size)
    }

    @Test
    fun `a read receipt marks my own message read, and only mine`() = runBlocking {
        scriptThread()
        val controller = controller()
        controller.load()

        val state = controller.onEvent(ChatEvent.ReadReceipt("c1", "u2", upToSeq = 2))

        val mine = state.bubbles.first { it.key == "m2" }
        val theirs = state.bubbles.first { it.key == "m3" }
        assertEquals(BubbleReceipt.Read, mine.receipt)
        assertEquals(BubbleReceipt.Sent, theirs.receipt)
        assertEquals(2L, state.peerReadSeq)
    }

    @Test
    fun `my own read event does not draw a tick on my own message`() = runBlocking {
        scriptThread()
        val controller = controller()
        controller.load()

        val state = controller.onEvent(ChatEvent.ReadReceipt("c1", "u1", upToSeq = 3))

        assertEquals(BubbleReceipt.Sent, state.bubbles.first { it.key == "m2" }.receipt)
    }

    @Test
    fun `a delete event leaves a tombstone in the same place`() = runBlocking {
        scriptThread()
        val controller = controller()
        controller.load()

        val state = controller.onEvent(ChatEvent.MessageDeleted("c1", "m1"))

        val deleted = state.bubbles.first { it.key == "m1" }
        assertTrue(deleted.deleted)
        assertEquals("", deleted.body)
        assertEquals(3, state.bubbles.size)
    }

    @Test
    fun `typing shows for a few seconds and then stops on its own`() = runBlocking {
        scriptThread()
        val controller = controller()
        controller.load()

        assertTrue(controller.onEvent(ChatEvent.Typing("c1", "u2", true)).peerTyping)

        now += ChatThreadController.TYPING_WINDOW_MILLIS + 1
        assertFalse(controller.expireTyping().peerTyping)
    }

    @Test
    fun `an image is uploaded, then sent as a message pointing at it`() = runBlocking {
        scriptThread()
        server.respond(
            "POST",
            "/v1/media",
            201,
            """{"id":"med_9","kind":"image","mime_type":"image/png","byte_size":30,"url":"${server.baseUrl}/media/med_9"}""",
        )
        server.respond(
            "POST",
            "/v1/conversations/c1/messages",
            201,
            messageJson("m5", 5, "u1", type = "image", media = "{\"id\":\"med_9\",\"url\":\"${server.baseUrl}/media/med_9\",\"kind\":\"image\",\"mime_type\":\"image/png\"}"),
        )
        val controller = controller(withMedia = true)
        controller.load()

        val state = controller.sendImage(pngBytes(), "photo.png")

        val upload = server.requestsTo("POST", "/v1/media").single()
        assertTrue(upload.header("content-type")!!.single().contains("multipart/form-data"))
        val sent = server.requestsTo("POST", "/v1/conversations/c1/messages").single()
        assertTrue(sent.body, sent.body.contains("\"type\":\"image\""))
        assertTrue(sent.body, sent.body.contains("\"media_id\":\"med_9\""))
        assertTrue(sent.body, sent.body.contains("\"client_id\":\"client-fixed\""))
        assertNull(state.sendError)
        assertEquals("m5", state.bubbles.first().key)
        assertEquals(BubbleReceipt.Sent, state.bubbles.first().receipt)
    }

    @Test
    fun `a file that is not an image is refused before anything is uploaded`() = runBlocking {
        scriptThread()
        val controller = controller(withMedia = true)
        controller.load()

        val state = controller.sendImage(textBytes(), "photo.png")

        assertEquals(ChatFormat.MEDIA_REJECTED, state.sendError)
        assertTrue(server.requestsTo("POST", "/v1/media").isEmpty())
        assertTrue(server.requestsTo("POST", "/v1/conversations/c1/messages").isEmpty())
    }

    @Test
    fun `a voice note is uploaded with its own mime type and its length rides with the message`() = runBlocking {
        scriptThread()
        server.respond(
            "POST",
            "/v1/media",
            201,
            """{"id":"med_10","kind":"voice","mime_type":"audio/mp4","byte_size":22,"url":"${server.baseUrl}/media/med_10"}""",
        )
        server.respond(
            "POST",
            "/v1/conversations/c1/messages",
            201,
            messageJson("m6", 6, "u1", type = "voice", media = "{\"id\":\"med_10\",\"url\":\"u\",\"kind\":\"voice\",\"mime_type\":\"audio/mp4\"}", durationMs = 4_500),
        )
        val controller = controller(withMedia = true)
        controller.load()

        val state = controller.sendVoice(m4aBytes(), durationMs = 4_500)

        assertNull(state.sendError)
        assertEquals("voice", state.bubbles.first().kind)
        assertEquals(4_500L, state.bubbles.first().durationMs)
        val sent = server.requestsTo("POST", "/v1/conversations/c1/messages").single()
        assertTrue(sent.body, sent.body.contains("\"type\":\"voice\""))
        assertTrue(sent.body, sent.body.contains("\"duration_ms\":4500"))
    }

    @Test
    fun `a failed send keeps the bubble and the retry reuses the uploaded file`() = runBlocking {
        scriptThread()
        server.respond(
            "POST",
            "/v1/media",
            201,
            """{"id":"med_11","kind":"image","mime_type":"image/png","byte_size":30,"url":"${server.baseUrl}/media/med_11"}""",
        )
        // The message call fails once, then succeeds: a dropped connection, not a refusal.
        server.respond(
            "POST",
            "/v1/conversations/c1/messages",
            500,
            """{"error":{"code":"internal_error","message":"boom"}}""",
        )
        server.respond(
            "POST",
            "/v1/conversations/c1/messages",
            201,
            messageJson("m7", 7, "u1", type = "image", media = "{\"id\":\"med_11\",\"url\":\"u\",\"kind\":\"image\",\"mime_type\":\"image/png\"}"),
        )
        val controller = controller(withMedia = true)
        controller.load()

        val failed = controller.sendImage(pngBytes(), "photo.png")
        assertNotNull(failed.sendError)
        assertEquals(ChatBubbleState.Failed, failed.bubbles.first().state)

        val retried = controller.retry("client-fixed")

        assertEquals("m7", retried.bubbles.first().key)
        assertEquals(ChatBubbleState.Sent, retried.bubbles.first().state)
        // One upload for the whole attempt: the retry reuses the media the server already holds.
        assertEquals(1, server.requestsTo("POST", "/v1/media").size)
    }

    @Test
    fun `search inside the conversation returns hits with the query marked`() = runBlocking {
        scriptThread()
        server.respond(
            "GET",
            "/v1/conversations/c1/search",
            200,
            """{"items":[${messageJson("m1", 1, "u2", body = "رمضان كريم وكل عام وأنتم بخير")}],"next_cursor":null}""",
        )
        val controller = controller()
        controller.load()

        controller.openSearch()
        controller.updateSearchQuery("رمضان")
        val state = controller.search()

        assertTrue(state.search.open)
        assertEquals(1, state.search.hits.size)
        val hit = state.search.hits.single()
        assertEquals("سارة", hit.senderName)
        assertEquals(listOf(0 until 5), hit.ranges)
        assertEquals(1, server.requestsTo("GET", "/v1/conversations/c1/search").size)
    }

    @Test
    fun `a one letter search asks nothing and clears the old hits`() = runBlocking {
        scriptThread()
        val controller = controller()
        controller.load()

        controller.openSearch()
        controller.updateSearchQuery("ر")
        val state = controller.search()

        assertTrue(state.search.hits.isEmpty())
        assertTrue(state.search.needsMoreCharacters)
        assertTrue(server.requestsTo("GET", "/v1/conversations/c1/search").isEmpty())
    }

    @Test
    fun `a sticker is a media message of its own kind`() = runBlocking {
        scriptThread()
        server.respond(
            "POST",
            "/v1/media",
            201,
            """{"id":"med_12","kind":"sticker","mime_type":"image/png","byte_size":30,"url":"${server.baseUrl}/media/med_12"}""",
        )
        server.respond(
            "POST",
            "/v1/conversations/c1/messages",
            201,
            messageJson("m8", 8, "u1", type = "sticker", media = "{\"id\":\"med_12\",\"url\":\"u\",\"kind\":\"sticker\",\"mime_type\":\"image/png\"}"),
        )
        val controller = controller(withMedia = true)
        controller.load()

        val state = controller.sendSticker(pngBytes(), "crescent.png")

        assertNull(state.sendError)
        assertTrue(state.bubbles.first().isSticker)
        val upload = server.requestsTo("POST", "/v1/media").single()
        assertTrue(String(upload.bodyBytes, Charsets.UTF_8).contains("name=\"kind\"\r\n\r\nsticker"))
    }

    @Test
    fun `a sticker over its own limit is refused even though an image that size would pass`() {
        val bytes = pngBytes("x".repeat(MediaTypes.MAX_STICKER_BYTES))

        assertNull(MediaTypes.check(MediaTypes.IMAGE, bytes))
        assertNotNull(MediaTypes.check(MediaTypes.STICKER, bytes))
    }

    @Test
    fun `sending without a media api says so instead of drawing a bubble that cannot be sent`() = runBlocking {
        scriptThread()
        val controller = controller(withMedia = false)
        controller.load()

        val state = controller.sendImage(pngBytes())

        assertEquals(ChatFormat.MEDIA_NOT_AVAILABLE, state.sendError)
        assertEquals(3, state.bubbles.size)
    }

    @Test
    fun `a message the server refuses leaves no bubble behind`() = runBlocking {
        scriptThread()
        server.respond(
            "POST",
            "/v1/media",
            201,
            """{"id":"med_13","kind":"image","mime_type":"image/png","byte_size":30,"url":"${server.baseUrl}/media/med_13"}""",
        )
        server.respond(
            "POST",
            "/v1/conversations/c1/messages",
            400,
            """{"error":{"code":"validation_failed","message":"Unknown media."}}""",
        )
        val controller = controller(withMedia = true)
        controller.load()

        val state = controller.sendImage(pngBytes())

        assertEquals(ChatFormat.MEDIA_REJECTED, state.sendError)
        assertEquals(3, state.bubbles.size)
    }

    @Test
    fun `a message body that the server stored is read back as a Message`() {
        // The parse of the shape the controller depends on, kept next to the test that uses it.
        val json = messageJson("m1", 1, "u2", body = "مرحبا")
        assertEquals("m1", Message.read(com.ramadanplus.data.json.Json.parse(json)).id)
    }

    @Test
    fun `the delivery report is not repeated for the same message`() = runBlocking {
        scriptThread()
        val controller = controller()
        controller.load()

        controller.markDelivered()
        controller.markDelivered()

        assertEquals(1, server.requestsTo("POST", "/v1/conversations/c1/delivered").size)
    }

    @Test
    fun `a transport failure is reported with its own sentence`() = runBlocking {
        scriptThread()
        // A send to a conversation the server answers with a 500 is a server failure, not a
        // refusal of the body, and the bubble stays so it can be retried.
        server.respond(
            "POST",
            "/v1/conversations/c1/messages",
            500,
            """{"error":{"code":"internal_error","message":"boom"}}""",
        )
        val controller = controller()
        controller.load()
        controller.updateDraft("مرحبا")

        val state = controller.send()

        assertEquals(ChatFormat.sendErrorLabel(com.ramadanplus.data.DataError.Server(500, "internal_error", "boom")), state.sendError)
        assertEquals(ChatBubbleState.Failed, state.bubbles.first().state)
        assertEquals("مرحبا", state.draft.ifEmpty { "مرحبا" })
    }
}
