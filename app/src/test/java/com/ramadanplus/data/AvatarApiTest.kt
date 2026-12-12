package com.ramadanplus.data

import com.ramadanplus.data.http.HttpAccountsApi
import com.ramadanplus.data.http.HttpGroupsApi
import com.ramadanplus.data.http.HttpMediaApi
import com.ramadanplus.data.media.MediaQuota
import com.ramadanplus.data.net.InMemoryTokenStore
import com.ramadanplus.ui.media.AvatarRules
import com.ramadanplus.ui.media.mediaIdFromUrl
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * The picture rules, the media id read back out of a URL, and the three calls that set a picture.
 *
 * The HTTP half runs against a real loopback server with the real client, so what is asserted is the
 * request that left the phone - in particular that removing a picture sends `null` rather than an
 * absent field, which the server would read as "leave it alone".
 */
class AvatarApiTest {

    private lateinit var server: LocalApiServer

    @Before
    fun setUp() {
        server = LocalApiServer().start()
    }

    @After
    fun tearDown() {
        server.close()
    }

    private fun pngBytes(size: Int = 24): ByteArray =
        byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A) + ByteArray(size)

    @Test
    fun `a real png is accepted and named for its type`() {
        val bytes = pngBytes()
        assertNull(AvatarRules.problem(bytes, "image/png"))
        assertEquals("avatar.png", AvatarRules.fileNameFor(bytes))
    }

    @Test
    fun `a file that is not an image is refused in arabic`() {
        val problem = AvatarRules.problem("hello".toByteArray(), "image/png")
        assertTrue("was: $problem", problem!!.contains("مش صورة"))
    }

    @Test
    fun `an empty file and an oversized one are refused before upload`() {
        assertTrue(AvatarRules.problem(ByteArray(0), "image/png")!!.contains("فاضي"))
        val huge = pngBytes() + ByteArray(AvatarRules.MAX_BYTES)
        assertTrue(AvatarRules.problem(huge, "image/png")!!.contains("كبيرة"))
    }

    @Test
    fun `the media id is the last segment of the url`() {
        assertEquals("med_9", mediaIdFromUrl("https://host/v1/media/med_9"))
        assertEquals("med_9", mediaIdFromUrl("https://host/v1/media/med_9/"))
        assertEquals("med_9", mediaIdFromUrl("https://host/v1/media/med_9?x=1"))
        assertNull(mediaIdFromUrl(null))
        assertNull(mediaIdFromUrl(""))
        assertNull(mediaIdFromUrl("https://host/v1/media/"))
    }

    @Test
    fun `a full account is explained, and the server's own arabic sentence wins`() {
        val bare = DataError.Server(413, "http_413", "HTTP 413: ")
        val message = MediaQuota.arabicFor(bare)!!
        assertTrue("was: $message", message.contains("200") && message.contains("20"))

        val spoken = DataError.Server(413, "quota_exceeded", "وصلت للحد: ٢٠٠ ملف")
        assertEquals("وصلت للحد: ٢٠٠ ملف", MediaQuota.arabicFor(spoken))

        assertNull(MediaQuota.arabicFor(DataError.Server(500, "internal", "boom")))
        assertNull(MediaQuota.arabicFor(DataError.Transport("no route")))
    }

    @Test
    fun `setting a picture patches its media id and removing it sends an explicit null`() = runBlocking {
        server.respond(
            "PATCH",
            "/v1/me",
            200,
            """{"id":"u1","display_name":"أحمد","avatar_url":"https://h/v1/media/med_9"}""",
        )
        val accounts = HttpAccountsApi(clientFor(server), InMemoryTokenStore(null))

        val set = accounts.setAvatar("med_9")
        assertTrue(set is DataResult.Success)
        assertEquals("https://h/v1/media/med_9", (set as DataResult.Success).value.avatarUrl)

        accounts.setAvatar(null)

        val bodies = server.requestsTo("PATCH", "/v1/me").map { String(it.bodyBytes, Charsets.UTF_8) }
        assertTrue("first body was ${bodies.firstOrNull()}", bodies.first().contains("\"avatar_media_id\":\"med_9\""))
        assertTrue(
            "removing a picture must send an explicit null, body was ${bodies.last()}",
            bodies.last().contains("\"avatar_media_id\":null"),
        )
    }

    @Test
    fun `a group picture is patched the same way`() = runBlocking {
        server.respond(
            "PATCH",
            "/v1/groups/g1",
            200,
            """{"id":"g1","name":"عيلة","avatar_url":"https://h/v1/media/med_3"}""",
        )
        val groups = HttpGroupsApi(clientFor(server))

        assertTrue(groups.setAvatar("g1", "med_3") is DataResult.Success)
        val body = String(server.requestsTo("PATCH", "/v1/groups/g1").single().bodyBytes, Charsets.UTF_8)
        assertTrue("body was $body", body.contains("\"avatar_media_id\":\"med_3\""))
    }

    @Test
    fun `deleting the old file is a DELETE on its media path`() = runBlocking {
        server.respond("DELETE", "/v1/media/med_1", 204, "")
        server.respond(
            "DELETE",
            "/v1/media/med_2",
            409,
            """{"error":{"code":"conflict","message":"still used"}}""",
        )
        val media = HttpMediaApi(clientFor(server))

        assertTrue(media.delete("med_1") is DataResult.Success)
        val refused = media.delete("med_2")
        assertTrue(
            "a file still in use answers conflict",
            (refused as DataResult.Failure).error is DataError.Conflict,
        )
    }
}
