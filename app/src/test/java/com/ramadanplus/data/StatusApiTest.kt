package com.ramadanplus.data

import com.ramadanplus.data.http.HttpStatusApi
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * The statuses endpoints, driven against a loopback server with the real client.
 *
 * What is asserted is the request that left the phone and the reading of the answer - including the
 * two shapes the backend's note did not pin down, so a correct server is never drawn as an empty
 * screen.
 */
class StatusApiTest {

    private lateinit var server: LocalApiServer

    @Before
    fun setUp() {
        server = LocalApiServer().start()
    }

    @After
    fun tearDown() {
        server.close()
    }

    private fun api() = HttpStatusApi(clientFor(server))

    private fun status(id: String, kind: String = "text", body: String? = "الحمد لله", seen: Boolean = false) =
        """{"id":"$id","user_id":"u1","kind":"$kind","body":${body?.let { "\"$it\"" } ?: "null"},""" +
            """"media_id":null,"media_url":null,"created_at":"2026-12-12T08:00:00Z",""" +
            """"expires_at":"2026-12-13T08:00:00Z","seen":$seen,"seen_count":${if (seen) 1 else 0}}"""

    @Test
    fun `the feed comes back as one tray per author with its unseen count`() = runBlocking {
        server.respond(
            "GET",
            "/v1/statuses",
            200,
            """{"items":[{"user":{"id":"u1","display_name":"أحمد"},"statuses":[${status("s1")}],""" +
                """"unseen_count":2,"latest_at":"2026-12-12T08:00:00Z"}]}""",
        )

        val feed = (api().feed() as DataResult.Success).value

        assertEquals(1, feed.size)
        assertEquals("أحمد", feed.single().user.displayName)
        assertEquals(2, feed.single().unseenCount)
        assertTrue(feed.single().hasUnseen)
        assertEquals("الحمد لله", feed.single().statuses.single().body)
        assertEquals("2026-12-13T08:00:00Z", feed.single().statuses.single().expiresAt)
    }

    @Test
    fun `posting text sends the kind and the body the server expects`() = runBlocking {
        server.respond("POST", "/v1/statuses", 201, status("s9"))

        val posted = api().postText("  الحمد لله  ")

        assertTrue(posted is DataResult.Success)
        val body = String(server.requestsTo("POST", "/v1/statuses").single().bodyBytes, Charsets.UTF_8)
        assertTrue("body was $body", body.contains("\"kind\":\"text\""))
        assertTrue("body was $body", body.contains("\"body\":\"الحمد لله\""))
    }

    @Test
    fun `an over-long status is refused before it leaves the phone`() = runBlocking {
        val refused = api().postText("ا".repeat(701))
        assertTrue(refused is DataResult.Failure)
        assertTrue(server.requestsTo("POST", "/v1/statuses").isEmpty())
    }

    @Test
    fun `one author reads from a bare array and from an envelope`() = runBlocking {
        server.respond("GET", "/v1/statuses/u1", 200, "[${status("s1")},${status("s2")}]")
        assertEquals(2, (api().author("u1") as DataResult.Success).value.size)

        server.respond("GET", "/v1/statuses/u1", 200, """{"statuses":[${status("s1")}]}""")
        assertEquals(1, (api().author("u1") as DataResult.Success).value.size)

        server.respond("GET", "/v1/statuses/u1", 200, """{"items":[${status("s1")}]}""")
        assertEquals(1, (api().author("u1") as DataResult.Success).value.size)
    }

    @Test
    fun `a stranger is a 404 and not an empty list`() = runBlocking {
        server.respond(
            "GET",
            "/v1/statuses/u2",
            404,
            """{"error":{"code":"not_found","message":"no such user"}}""",
        )
        val answer = api().author("u2")
        assertTrue((answer as DataResult.Failure).error is DataError.NotFound)
    }

    @Test
    fun `seen and delete go to their own paths`() = runBlocking {
        server.respond("POST", "/v1/statuses/s1/seen", 204, "")
        server.respond("DELETE", "/v1/statuses/s1", 204, "")

        assertTrue(api().markSeen("s1") is DataResult.Success)
        assertTrue(api().delete("s1") is DataResult.Success)
        assertEquals(1, server.requestsTo("POST", "/v1/statuses/s1/seen").size)
        assertEquals(1, server.requestsTo("DELETE", "/v1/statuses/s1").size)
    }

    @Test
    fun `thirty posts an hour is the server's refusal, read as one`() = runBlocking {
        server.respond(
            "POST",
            "/v1/statuses",
            429,
            """{"error":{"code":"rate_limited","message":"30 posts an hour","retry_after_seconds":600}}""",
        )
        val answer = api().postText("حالة")
        val error = (answer as DataResult.Failure).error
        assertTrue(error is DataError.RateLimited)
        assertEquals(600, (error as DataError.RateLimited).retryAfterSeconds)
        assertNull(null)
    }
}
