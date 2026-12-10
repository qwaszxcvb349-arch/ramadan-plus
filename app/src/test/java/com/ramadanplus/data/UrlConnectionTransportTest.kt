package com.ramadanplus.data

import com.ramadanplus.data.net.HttpRequest
import com.ramadanplus.data.net.UrlConnectionTransport
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.net.ServerSocket

/** The real transport, over a real socket. */
class UrlConnectionTransportTest {

    private lateinit var server: LocalApiServer
    private val transport = UrlConnectionTransport(connectTimeoutMillis = 5_000, readTimeoutMillis = 5_000)

    @Before
    fun setUp() {
        server = LocalApiServer().start()
    }

    @After
    fun tearDown() {
        server.close()
    }

    @Test
    fun `a GET returns the status, body and headers`() = runBlocking {
        server.respond("GET", "/v1/health", 200, """{"status":"ok"}""")
        val response = transport.execute(
            HttpRequest("GET", server.baseUrl + "/health", mapOf("Accept" to "application/json")),
        ).value()

        assertEquals(200, response.statusCode)
        assertEquals("""{"status":"ok"}""", response.body)
        assertTrue(response.isSuccess)
        assertEquals(listOf("application/json"), server.requests.single().header("Accept"))
    }

    @Test
    fun `a POST writes the body and the content type`() = runBlocking {
        server.respond("POST", "/v1/points/events", 200, """{"awarded":5}""")
        val response = transport.execute(
            HttpRequest(
                method = "POST",
                url = server.baseUrl + "/points/events",
                headers = mapOf("Content-Type" to "application/json"),
                body = """{"kind":"quran_page","source_id":"page:42"}""",
            ),
        ).value()

        assertEquals(200, response.statusCode)
        val recorded = server.requests.single()
        assertEquals("""{"kind":"quran_page","source_id":"page:42"}""", recorded.body)
        assertEquals(listOf("application/json"), recorded.header("Content-Type"))
    }

    @Test
    fun `an error status is still an answer, and the body is kept`() = runBlocking {
        server.respond("GET", "/v1/points", 500, """{"error":{"code":"internal","message":"boom"}}""")
        val response = transport.execute(HttpRequest("GET", server.baseUrl + "/points")).value()

        assertEquals(500, response.statusCode)
        assertTrue(!response.isSuccess)
        assertTrue(response.body.contains("boom"))
    }

    @Test
    fun `a PATCH goes over a socket because HttpURLConnection refuses the method`() = runBlocking {
        server.respond("PATCH", "/v1/groups/grp_1", 200, """{"id":"grp_1","name":"بعد"}""")

        val response = transport.execute(
            HttpRequest(
                method = "PATCH",
                url = server.baseUrl + "/groups/grp_1",
                headers = mapOf(
                    "Content-Type" to "application/json",
                    "Authorization" to "Bearer at-1",
                ),
                body = """{"name":"بعد"}""",
            ),
        ).value()

        assertEquals(200, response.statusCode)
        assertEquals("""{"id":"grp_1","name":"بعد"}""", response.body)
        val recorded = server.requests.single()
        assertEquals("PATCH", recorded.method)
        assertEquals("""{"name":"بعد"}""", recorded.body)
        assertEquals(listOf("Bearer at-1"), recorded.header("Authorization"))
        assertEquals(listOf("application/json"), recorded.header("Content-Type"))
    }

    @Test
    fun `a closed port is a transport failure with the path, not a crash`() = runBlocking {
        val closedPort = ServerSocket(0).use { it.localPort }
        val result = transport.execute(HttpRequest("GET", "http://127.0.0.1:$closedPort/v1/points"))

        val error = result.error()
        assertTrue("expected a transport failure, got $error", error is DataError.Transport)
        val transportError = error as DataError.Transport
        assertTrue(transportError.reason.contains("/v1/points"))
        assertTrue("no query string may be echoed: ${transportError.reason}", !transportError.reason.contains("?"))
    }
}
