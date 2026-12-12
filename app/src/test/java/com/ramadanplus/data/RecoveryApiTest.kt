package com.ramadanplus.data

import com.ramadanplus.data.http.HttpAccountsApi
import com.ramadanplus.data.net.InMemoryTokenStore
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * The two recovery calls, driven against a loopback server with the real client.
 *
 * The code is shown in groups of four for a person to read, so what matters here is that the spaces
 * never reach the server, and that the fresh code the server answers is read back out of the same
 * two shapes a registration uses.
 */
class RecoveryApiTest {

    private lateinit var server: LocalApiServer

    @Before
    fun setUp() {
        server = LocalApiServer().start()
    }

    @After
    fun tearDown() {
        server.close()
    }

    private fun accounts() = HttpAccountsApi(clientFor(server), InMemoryTokenStore(null))

    @Test
    fun `recovering sends the code without its spaces and a new password`() = runBlocking {
        server.respond(
            "POST",
            "/v1/auth/email/recover",
            200,
            """{"user":{"id":"u1","display_name":"عينة"},"tokens":{"access_token":"a","refresh_token":"r"},"recovery_code":"ZZZZ-YYYY-XXXX"}""",
        )

        val answer = accounts().recoverWithCode("ahmed@example.com", "ABCD EFGH IJKL", "new-password-1")

        assertTrue(answer is DataResult.Success)
        assertEquals("ZZZZ-YYYY-XXXX", (answer as DataResult.Success).value.recoveryCode)

        val body = String(server.requestsTo("POST", "/v1/auth/email/recover").single().bodyBytes, Charsets.UTF_8)
        assertTrue("body was $body", body.contains("\"code\":\"ABCDEFGHIJKL\""))
        assertTrue("body was $body", body.contains("\"new_password\":\"new-password-1\""))
        assertTrue("body was $body", body.contains("\"email\":\"ahmed@example.com\""))
    }

    @Test
    fun `a short code or password is refused before it leaves the phone`() = runBlocking {
        val accounts = accounts()
        assertTrue(accounts.recoverWithCode("a@b.c", "", "long-enough-1") is DataResult.Failure)
        assertTrue(accounts.recoverWithCode("a@b.c", "ABCD-EFGH", "short") is DataResult.Failure)
        assertTrue(server.requestsTo("POST", "/v1/auth/email/recover").isEmpty())
    }

    @Test
    fun `a wrong code is the server's refusal, read as itself`() = runBlocking {
        server.respond(
            "POST",
            "/v1/auth/email/recover",
            401,
            """{"error":{"code":"unauthorized","message":"wrong email or code"}}""",
        )
        val answer = accounts().recoverWithCode("a@b.c", "ABCD-EFGH-IJKL", "long-enough-1")
        assertTrue((answer as DataResult.Failure).error is DataError.Unauthorized)
    }

    @Test
    fun `rotating reads the new code, and a Google account answers conflict`() = runBlocking {
        server.respond("POST", "/v1/auth/email/recovery-code", 200, """{"recovery_code":"NEWC-ODE1-2345"}""")
        assertEquals("NEWC-ODE1-2345", (accounts().rotateRecoveryCode() as DataResult.Success).value)

        server.respond(
            "POST",
            "/v1/auth/email/recovery-code",
            409,
            """{"error":{"code":"conflict","message":"this account has no password"}}""",
        )
        assertTrue(accounts().rotateRecoveryCode() is DataResult.Failure)
    }
}
