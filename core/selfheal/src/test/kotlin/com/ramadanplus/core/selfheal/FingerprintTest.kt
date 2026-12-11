package com.ramadanplus.core.selfheal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Two reports are the same bug when nothing that varies between them is part of the key. These
 * tests are the reason a crash loop opens one incident instead of two hundred.
 */
class FingerprintTest {

    @Test
    fun `the same crash on two phones with different ids is one fingerprint`() {
        val first = crash(message = "No Channel found for pkg com.ramadanplus, channelId=adhan, id=8812")
        val second = crash(message = "No Channel found for pkg com.ramadanplus, channelId=adhan, id=9917")
        assertEquals(Fingerprint.of(first), Fingerprint.of(second))
    }

    @Test
    fun `a line number in the frame does not split the fingerprint`() {
        val before = crash(frame = "com.ramadanplus.prayer.AdhanNotifier.show(AdhanNotifier.kt:74)")
        val after = crash(frame = "com.ramadanplus.prayer.AdhanNotifier.show(AdhanNotifier.kt:118)")
        assertEquals(Fingerprint.of(before), Fingerprint.of(after))
    }

    @Test
    fun `a different exception is a different bug`() {
        val channel = crash()
        val nullPointer = crash(type = "java.lang.NullPointerException", message = "null")
        assertNotEquals(Fingerprint.of(channel), Fingerprint.of(nullPointer))
    }

    @Test
    fun `a different frame is a different bug`() {
        val notifier = crash()
        val service = crash(frame = "com.ramadanplus.playback.QuranPlaybackService.onCreate(QuranPlaybackService.kt:31)")
        assertNotEquals(Fingerprint.of(notifier), Fingerprint.of(service))
    }

    @Test
    fun `quoted values and numbers are stripped from the normalised message`() {
        val normalised = Fingerprint.normaliseMessage("Room 'Adhan' failed after 3 retries at 12:40")
        assertEquals("room _ failed after # retries at #:#", normalised)
    }

    @Test
    fun `the fingerprint is sixteen lowercase hex characters`() {
        val fingerprint = Fingerprint.of(crash())
        assertEquals(16, fingerprint.length)
        assertTrue(fingerprint.all { it in "0123456789abcdef" })
    }
}
