package com.ramadanplus.ui.invite

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The rules behind the four §37 screens, on the JVM.
 *
 * The code and the link get the most attention: the link is the one thing on these screens that
 * leaves the app, and it is built from a code somebody typed, so it has to come out the same way
 * whatever keyboard produced the code.
 */
class InviteFormatTest {

    @Test
    fun `the invite link is on our own domain and carries the code`() {
        assertEquals("https://ramadan.plus/j/B4JN2M", InviteFormat.inviteLink("B4JN2M"))
        // A code typed with spaces, dashes or lower case builds the same link.
        assertEquals("https://ramadan.plus/j/B4JN2M", InviteFormat.inviteLink(" b4j-n2m "))
        // No code, no link: a bare `ramadan.plus/j/` would send somebody to a page that joins nothing.
        assertNull(InviteFormat.inviteLink(null))
        assertNull(InviteFormat.inviteLink("   "))
    }

    @Test
    fun `a code is grouped in threes and isolated for a right-to-left paragraph`() {
        assertEquals("B4J N2M", InviteFormat.grouped("b4jn2m"))
        // U+2066 LEFT-TO-RIGHT ISOLATE, then U+2069 POP DIRECTIONAL ISOLATE.
        assertEquals("\u2066B4J N2M\u2069", InviteFormat.isolatedCode("B4JN2M"))
    }

    @Test
    fun `the QR carries the friend code itself`() {
        assertEquals("RM7K2Q", InviteFormat.friendCodePayload("rm7k2q"))
        assertNull(InviteFormat.friendCodePayload(null))
        assertNull(InviteFormat.friendCodePayload(""))
    }

    @Test
    fun `a friend code is recognisable and a group code is not`() {
        assertTrue(InviteFormat.looksLikeFriendCode("RM7K2Q"))
        assertTrue(InviteFormat.looksLikeFriendCode(" rm7k2q "))
        assertFalse(InviteFormat.looksLikeFriendCode("B4JN2M"))
        assertFalse(InviteFormat.looksLikeFriendCode("RM7K2"))
        assertFalse(InviteFormat.looksLikeFriendCode(""))
    }

    @Test
    fun `the share text carries both the link and the code to type`() {
        val arabic = InviteFormat.shareInviteText(
            arabic = true,
            groupName = "أهل القرآن",
            link = "https://ramadan.plus/j/B4JN2M",
            joinCode = "B4JN2M",
        )
        assertTrue(arabic.contains("أهل القرآن"))
        assertTrue(arabic.contains("https://ramadan.plus/j/B4JN2M"))
        assertTrue(arabic.contains("B4J N2M"))

        val english = InviteFormat.shareInviteText(
            arabic = false,
            groupName = "Quran people",
            link = "https://ramadan.plus/j/B4JN2M",
            joinCode = "B4JN2M",
        )
        assertTrue(english.contains("Quran people"))
        assertTrue(english.contains("https://ramadan.plus/j/B4JN2M"))
        assertTrue(english.contains("B4J N2M"))
    }

    @Test
    fun `the friend share text names the code and who it belongs to`() {
        val arabic = InviteFormat.shareFriendText(arabic = true, displayName = "أحمد", friendCode = "RM7K2Q")
        assertTrue(arabic.contains("RM7 K2Q"))
        assertTrue(arabic.contains("أحمد"))

        // An account with no display name still sends something a person can act on.
        val nameless = InviteFormat.shareFriendText(arabic = false, displayName = "  ", friendCode = "RM7K2Q")
        assertTrue(nameless.contains("RM7 K2Q"))
        assertTrue(nameless.contains("my account"))
    }

    @Test
    fun `the search over managed groups matches the name only`() {
        val names = listOf("أهل القرآن", "الجيران", "Quran circle")
        assertEquals(names, InviteFormat.filterByName(names, "", { it }))
        assertEquals(listOf("الجيران"), InviteFormat.filterByName(names, "جيرا", { it }))
        assertEquals(listOf("Quran circle"), InviteFormat.filterByName(names, "quran", { it }))
        // The role label is not a name, so a search for it finds nothing rather than everything.
        assertEquals(emptyList<String>(), InviteFormat.filterByName(names, "مشرف", { it }))
    }
}
