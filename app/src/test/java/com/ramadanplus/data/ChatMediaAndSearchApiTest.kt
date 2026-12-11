package com.ramadanplus.data

import com.ramadanplus.data.model.Message
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import kotlinx.coroutines.runBlocking

/**
 * The three chat calls the media and delivery work added, checked against the wire.
 *
 * What is asserted is what the server would have to parse: the `type`, the `media_id`, the stable
 * `client_id`, the voice note's length in `metadata`, the search query as an encoded parameter,
 * and the delivery ids as a capped, de-duplicated array.
 */
class ChatMediaAndSearchApiTest {

    private lateinit var server: LocalApiServer

    @Before
    fun setUp() {
        server = LocalApiServer().start()
    }

    @After
    fun tearDown() {
        server.close()
    }

    private fun messageJson(
        id: String = "m1",
        seq: Int = 3,
        type: String = "image",
        body: String? = null,
        media: String = "{\"id\":\"med_1\",\"url\":\"http://127.0.0.1/v1/media/med_1\",\"kind\":\"image\",\"mime_type\":\"image/png\"}",
        metadata: String = "{\"duration_ms\":7000}",
    ): String = """
        {"id":"$id","conversation_id":"c1","seq":$seq,
         "sender":{"user_id":"u1","display_name":"أحمد","avatar_url":null,"deleted":false},
         "type":"$type","body":${if (body == null) "null" else "\"$body\""},
         "media":${if (media.isEmpty()) "null" else media},
         "metadata":$metadata,"reply_to_message_id":null,"state":"sent",
         "created_at":"2026-12-11T09:00:00.000Z","edited_at":null,"deleted_at":null}
    """.trimIndent()

    @Test
    fun `an image message is sent with its media id, its type and the same client id on a retry`() = runBlocking {
        server.respond("POST", "/v1/conversations/c1/messages", 201, messageJson())

        val first = chatApiFor(server).sendMedia(
            conversationId = "c1",
            clientId = "client-1",
            type = "image",
            mediaId = "med_1",
        ).value()
        val again = chatApiFor(server).sendMedia(
            conversationId = "c1",
            clientId = "client-1",
            type = "image",
            mediaId = "med_1",
        ).value()

        assertEquals("med_1", first.media?.id)
        assertEquals("image", first.media?.kind)
        assertEquals("m1", again.id)
        val bodies = server.requestsTo("POST", "/v1/conversations/c1/messages").map { it.body }
        assertEquals(2, bodies.size)
        assertTrue(bodies[0].contains("\"type\":\"image\""))
        assertTrue(bodies[0].contains("\"media_id\":\"med_1\""))
        assertTrue(bodies[0].contains("\"client_id\":\"client-1\""))
        assertEquals(bodies[0], bodies[1])
    }

    @Test
    fun `a voice note carries its length so the other side can draw it before downloading`() = runBlocking {
        server.respond(
            "POST",
            "/v1/conversations/c1/messages",
            201,
            messageJson(type = "voice", media = "{\"id\":\"med_2\",\"url\":\"u\",\"kind\":\"voice\",\"mime_type\":\"audio/mp4\"}"),
        )

        val message: Message = chatApiFor(server).sendMedia(
            conversationId = "c1",
            clientId = "client-2",
            type = "voice",
            mediaId = "med_2",
            durationMs = 7_000,
        ).value()

        assertEquals(7_000L, message.durationMs)
        val body = server.requestsTo("POST", "/v1/conversations/c1/messages").single().body
        assertTrue(body, body.contains("\"metadata\":{\"duration_ms\":7000}"))
    }

    @Test
    fun `a media message without a media id is refused before it is sent`() = runBlocking {
        val result = chatApiFor(server).sendMedia("c1", "client-3", "image", "")

        assertEquals("validation_failed", result.errorCode())
        assertTrue(server.requests.isEmpty())
    }

    @Test
    fun `a text message type cannot be sent through the media call`() = runBlocking {
        val result = chatApiFor(server).sendMedia("c1", "client-4", "text", "med_1")

        assertEquals("validation_failed", result.errorCode())
        assertTrue(server.requests.isEmpty())
    }

    @Test
    fun `search asks the server for the query and reads the hits back`() = runBlocking {
        server.respond(
            "GET",
            "/v1/conversations/c1/search",
            200,
            """{"items":[${messageJson(id = "m9", seq = 9, type = "text", body = "رمضان كريم", media = "", metadata = "{}")}],"next_cursor":null}""",
        )

        val page = chatApiFor(server).search("c1", "رمضان").value()

        assertEquals(1, page.items.size)
        assertEquals("رمضان كريم", page.items.first().body)
        val request = server.requestsTo("GET", "/v1/conversations/c1/search").single()
        // The Arabic query is percent-encoded on the wire, and the server must see it intact.
        assertTrue(request.query!!, request.query.contains("q=%D8%B1%D9%85%D8%B6%D8%A7%D9%86"))
    }

    @Test
    fun `a one letter search is answered without a request`() = runBlocking {
        val page = chatApiFor(server).search("c1", "ر").value()

        assertTrue(page.items.isEmpty())
        assertNull(page.nextCursor)
        assertTrue(server.requests.isEmpty())
    }

    @Test
    fun `delivery receipts are de-duplicated, capped and posted once`() = runBlocking {
        server.respond("POST", "/v1/conversations/c1/delivered", 204, "")

        val ids = listOf("m1", "m1", "m2") + (1..250).map { "x$it" }
        chatApiFor(server).markDelivered("c1", ids).value()

        val body = server.requestsTo("POST", "/v1/conversations/c1/delivered").single().body
        assertTrue(body.contains("\"message_ids\":["))
        assertEquals(1, body.split("\"m1\"").size - 1)
        // 200 is the server's ceiling for one call.
        assertEquals(200, body.split("\",\"").size)
    }

    @Test
    fun `an empty delivery report makes no request at all`() = runBlocking {
        chatApiFor(server).markDelivered("c1", emptyList()).value()

        assertTrue(server.requests.isEmpty())
    }
}
