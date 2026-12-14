package com.ramadanplus.data.contacts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The shapes a phone book actually holds, and the one shape the service receives.
 *
 * These are the rules that decide whether a person in the phone book can be found on the service at
 * all: a number normalised wrongly is a person who never matches, silently, with nothing on screen
 * to say why. So every case here is a shape a real phone book contains.
 */
class PhoneBookNumbersTest {

    @Test
    fun `a local Egyptian number takes the country code`() {
        assertEquals("+201012345678", normalizeToE164("01012345678"))
    }

    @Test
    fun `a number typed with the country code is kept`() {
        assertEquals("+201012345678", normalizeToE164("201012345678"))
        assertEquals("+201012345678", normalizeToE164("+201012345678"))
        assertEquals("+201012345678", normalizeToE164("00201012345678"))
    }

    @Test
    fun `spaces, dashes and brackets do not change the number`() {
        assertEquals("+201012345678", normalizeToE164("0101 234 5678"))
        assertEquals("+201012345678", normalizeToE164("(010) 1234-5678"))
        assertEquals("+201012345678", normalizeToE164("  +20 101 234 5678  "))
    }

    @Test
    fun `something too short to be a phone number is not made into one`() {
        assertNull(normalizeToE164("1234"))
        assertNull(normalizeToE164(""))
        assertNull(normalizeToE164("—"))
    }

    @Test
    fun `the same person hashes the same way however the number was typed`() {
        assertEquals(hashForMatch("+201012345678"), hashForMatch(normalizeToE164("0101 234 5678")!!))
    }

    @Test
    fun `the hash is the number's digest and nothing else`() {
        val hash = hashForMatch("+201012345678")
        assertEquals("64 hex characters", 64, hash.length)
        assertTrue("lowercase hex only", hash.all { it in "0123456789abcdef" })
        assertNotEquals(hash, hashForMatch("+201012345679"))
        assertTrue("the number itself is not in what is sent", !hash.contains("201012345678"))
    }
}
