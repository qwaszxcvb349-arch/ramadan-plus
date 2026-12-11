package com.ramadanplus.adhan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The sound choice and its fallbacks.
 *
 * Every case here exists because the failure mode is silence at Fajr: a file the person chose that
 * is no longer there, a file too large to keep, a stored value from a build that had a recording this
 * one does not. Each one has to end with a sound that plays and a sentence that says what happened.
 */
class AdhanSoundTest {

    private val noFiles: (String) -> Boolean = { false }
    private val anyFile: (String) -> Boolean = { true }
    private val small: (String) -> Long = { 1024L }

    @Test
    fun `an empty stored value is the default recording`() {
        assertEquals(AdhanSound.default, AdhanSound.decode(null))
        assertEquals(AdhanSound.default, AdhanSound.decode(""))
        assertEquals(AdhanSound.Bundled("makkah_maghrib"), AdhanSound.decode(""))
    }

    @Test
    fun `every bundled choice survives a round trip`() {
        for (key in AdhanSound.bundledKeys) {
            val sound = AdhanSound.Bundled(key)
            assertEquals(sound, AdhanSound.decode(sound.encode()))
        }
    }

    @Test
    fun `a person's own file survives a round trip, spaces and all`() {
        val sound = AdhanSound.Own("/data/user/0/com.ramadanplus/files/adhan/my adhan (1).mp3")
        assertEquals(sound, AdhanSound.decode(sound.encode()))
    }

    @Test
    fun `the phone's alarm survives a round trip`() {
        assertEquals(AdhanSound.SystemAlarm, AdhanSound.decode(AdhanSound.SystemAlarm.encode()))
    }

    @Test
    fun `a key this build does not have falls back to the default, not to silence`() {
        assertEquals(AdhanSound.default, AdhanSound.decode("bundled:recording_from_a_later_build"))
        assertEquals(AdhanSound.default, AdhanSound.decode("nonsense"))
    }

    @Test
    fun `a bundled choice resolves to itself with nothing to explain`() {
        for (key in AdhanSound.bundledKeys) {
            val resolved = resolveAdhanSound(AdhanSound.Bundled(key), noFiles, small)
            assertEquals(AdhanSound.Bundled(key), resolved.sound)
            assertNull(resolved.fellBackAr)
        }
    }

    @Test
    fun `the phone's alarm resolves to itself`() {
        val resolved = resolveAdhanSound(AdhanSound.SystemAlarm, noFiles, small)
        assertEquals(AdhanSound.SystemAlarm, resolved.sound)
        assertNull(resolved.fellBackAr)
    }

    @Test
    fun `an own file that is still there is played`() {
        val own = AdhanSound.Own("/files/adhan/mine.mp3")
        val resolved = resolveAdhanSound(own, anyFile, small)
        assertEquals(own, resolved.sound)
        assertNull(resolved.fellBackAr)
    }

    @Test
    fun `an own file that was deleted falls back to the default with a sentence`() {
        val resolved = resolveAdhanSound(AdhanSound.Own("/files/adhan/gone.mp3"), noFiles, small)
        assertEquals(AdhanSound.default, resolved.sound)
        assertTrue(
            "the sentence has to be Arabic and say it fell back",
            resolved.fellBackAr.orEmpty().contains("مكة"),
        )
    }

    @Test
    fun `an own file larger than the limit falls back to the default with a different sentence`() {
        val resolved = resolveAdhanSound(
            AdhanSound.Own("/files/adhan/huge.wav"),
            anyFile,
            { MAX_OWN_ADHAN_BYTES + 1 },
        )
        assertEquals(AdhanSound.default, resolved.sound)
        assertTrue(
            "the reason has to be the size, not a generic failure",
            resolved.fellBackAr.orEmpty().contains("أكبر"),
        )
    }

    @Test
    fun `an own file exactly at the limit is still played`() {
        val own = AdhanSound.Own("/files/adhan/edge.mp3")
        val resolved = resolveAdhanSound(own, anyFile, { MAX_OWN_ADHAN_BYTES })
        assertEquals(own, resolved.sound)
        assertNull(resolved.fellBackAr)
    }
}
