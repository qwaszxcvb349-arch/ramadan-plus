package com.ramadanplus.data

import com.ramadanplus.data.net.HttpRequest
import com.ramadanplus.data.net.rawExchange
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The two refusals in the socket transport, neither of which needs a network.
 *
 * Both are checked before a socket is opened, so these tests cannot pass by accident on a machine
 * with no network, and cannot hang on one that has it.
 */
class RawHttpGuardTest {

    private fun reasonOf(result: DataResult<*>): String {
        val failure = result as? DataResult.Failure ?: error("expected a failure, got $result")
        val transport = failure.error as? DataError.Transport
            ?: error("expected a transport error, got ${failure.error}")
        return transport.reason
    }

    @Test
    fun `a bearer token is never sent over plain http`() {
        val result = rawExchange(
            HttpRequest(
                method = "PATCH",
                url = "http://api.example.invalid/v1/groups/grp_1",
                headers = mapOf("Authorization" to "Bearer at-1"),
                body = """{"name":"x"}""",
            ),
            connectTimeoutMillis = 1_000,
            readTimeoutMillis = 1_000,
        )
        assertTrue(reasonOf(result).contains("plain http is not allowed"))
    }

    @Test
    fun `a header with a line break is refused before anything is sent`() {
        val result = rawExchange(
            HttpRequest(
                method = "PATCH",
                url = "https://api.example.invalid/v1/groups/grp_1",
                headers = mapOf("X-Test" to "one\r\nAuthorization: Bearer stolen"),
                body = """{"name":"x"}""",
            ),
            connectTimeoutMillis = 1_000,
            readTimeoutMillis = 1_000,
        )
        assertTrue(reasonOf(result).contains("line break"))
    }

    @Test
    fun `a malformed url is a transport failure, not a crash`() {
        val result = rawExchange(
            HttpRequest(
                method = "PATCH",
                url = "not a url",
                headers = emptyMap(),
                body = "",
            ),
            connectTimeoutMillis = 1_000,
            readTimeoutMillis = 1_000,
        )
        assertTrue(reasonOf(result).isNotEmpty())
    }
}
