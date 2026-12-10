package com.ramadanplus.data

import com.ramadanplus.data.model.Tokens
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A token that reaches a log line or a crash report is a live session handed to whoever reads
 * the log. The model redacts itself, and this test keeps it that way.
 */
class TokensTest {

    @Test
    fun `toString never prints either token`() {
        val tokens = Tokens(
            accessToken = "at_secret_access_value",
            accessExpiresAt = "2026-12-11T00:00:00.000Z",
            refreshToken = "rt_secret_refresh_value",
            refreshExpiresAt = "2027-01-10T00:00:00.000Z",
        )
        val text = tokens.toString()
        assertFalse(text.contains("at_secret_access_value"))
        assertFalse(text.contains("rt_secret_refresh_value"))
        assertTrue(text.contains("redacted"))
        assertTrue(text.contains("2026-12-11T00:00:00.000Z"))
    }
}
