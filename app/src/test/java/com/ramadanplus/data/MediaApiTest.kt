package com.ramadanplus.data

import com.ramadanplus.data.api.MediaUpload
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import kotlinx.coroutines.runBlocking

/**
 * Uploading and downloading a file, over a real socket, with the real multipart body.
 *
 * The upload is the one request in this app whose body is not text, and the download is the one
 * answer that must survive byte for byte. Both are asserted against the bytes the server actually
 * received and sent, not against a mock that could agree with a bug.
 */
class MediaApiTest {

    private lateinit var server: LocalApiServer

    @Before
    fun setUp() {
        server = LocalApiServer().start()
    }

    @After
    fun tearDown() {
        server.close()
    }

    @Test
    fun `an image is uploaded as multipart with its own bytes and the session header`() = runBlocking {
        server.respond(
            "POST",
            "/v1/media",
            201,
            """{"id":"med_1","kind":"image","mime_type":"image/png","byte_size":20,"url":"${server.baseUrl}/media/med_1"}""",
        )
        val bytes = pngBytes()

        val upload = mediaApiFor(server).upload("image", "image/png", "photo.png", bytes).value()

        assertEquals("med_1", upload.id)
        assertEquals("image/png", upload.mimeType)
        assertEquals("${server.baseUrl}/media/med_1", upload.url)

        val request = server.requestsTo("POST", "/v1/media").single()
        assertEquals(listOf("Bearer access-token-for-tests"), request.header("authorization"))
        assertTrue(
            "content type was " + request.header("content-type"),
            request.header("content-type")!!.single().startsWith("multipart/form-data; boundary="),
        )
        val body = request.bodyBytes
        assertTrue("kind field is missing", String(body, Charsets.UTF_8).contains("name=\"kind\"\r\n\r\nimage"))
        assertTrue("file field is missing", String(body, Charsets.UTF_8).contains("name=\"file\"; filename=\"photo.png\""))
        assertTrue("the declared type is missing", String(body, Charsets.UTF_8).contains("Content-Type: image/png"))
        assertTrue("the file's bytes are not in the body verbatim", indexOf(body, bytes) >= 0)
    }

    @Test
    fun `a file that is not an accepted type never reaches the network`() = runBlocking {
        val result = mediaApiFor(server).upload("image", "image/png", "photo.png", textBytes())

        assertEquals("validation_failed", result.errorCode())
        assertTrue(server.requests.isEmpty())
    }

    @Test
    fun `a file over the kind's limit never reaches the network`() = runBlocking {
        val tooBig = pngBytes("x".repeat(1_048_577))

        val result = mediaApiFor(server).upload("sticker", "image/png", "sticker.png", tooBig)

        assertEquals("validation_failed", result.errorCode())
        assertTrue(server.requests.isEmpty())
    }

    @Test
    fun `a downloaded picture comes back byte for byte`() = runBlocking {
        val stored = pngBytes("a-real-picture-would-be-longer")
        server.respondBytes("GET", "/v1/media/med_9", 200, stored, "image/png")

        val bytes = mediaApiFor(server).download("${server.baseUrl}/media/med_9").value()

        assertArrayEquals(stored, bytes)
        val request = server.requestsTo("GET", "/v1/media/med_9").single()
        assertEquals(listOf("Bearer access-token-for-tests"), request.header("authorization"))
    }

    @Test
    fun `a media url on another host is refused instead of being sent the session token`() = runBlocking {
        val result = mediaApiFor(server).download("https://someone-else.example/v1/media/med_9")

        assertEquals("validation_failed", result.errorCode())
        assertTrue(server.requests.isEmpty())
    }

    @Test
    fun `a voice note is accepted with its own mime type`() = runBlocking {
        server.respond(
            "POST",
            "/v1/media",
            201,
            """{"id":"med_2","kind":"voice","mime_type":"audio/mp4","byte_size":22,"url":"${server.baseUrl}/media/med_2"}""",
        )

        val upload: MediaUpload = mediaApiFor(server).upload("voice", "audio/mp4", "voice.m4a", m4aBytes()).value()

        assertEquals("med_2", upload.id)
        val request = server.requestsTo("POST", "/v1/media").single()
        assertNotNull(indexOf(request.bodyBytes, m4aBytes()).takeIf { it >= 0 })
    }

    @Test
    fun `a file name cannot break out of its header`() {
        val cleaned = com.ramadanplus.data.http.Multipart.safeFileName("a\"b\r\nc.png")

        assertEquals("abc.png", cleaned)
    }

    private fun indexOf(haystack: ByteArray, needle: ByteArray): Int {
        if (needle.isEmpty() || haystack.size < needle.size) return -1
        outer@ for (start in 0..haystack.size - needle.size) {
            for (offset in needle.indices) {
                if (haystack[start + offset] != needle[offset]) continue@outer
            }
            return start
        }
        return -1
    }
}
