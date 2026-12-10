package com.ramadanplus.core.quran

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AyahNavigationTest {

    private val fatiha = listOf(
        Ayah(1, 1, "بسم الله"),
        Ayah(1, 2, "الحمد لله"),
        Ayah(1, 3, "الرحمن الرحيم"),
        Ayah(1, 4, "مالك يوم الدين"),
    )

    @Test
    fun `next and previous stop at the edges of the surah`() {
        assertEquals(3, AyahNavigation.next(fatiha, fatiha[1])!!.number)
        assertEquals(2, AyahNavigation.previous(fatiha, fatiha[2])!!.number)
        assertNull("no next after the last ayah", AyahNavigation.next(fatiha, fatiha.last()))
        assertNull("no previous before the first ayah", AyahNavigation.previous(fatiha, fatiha.first()))
    }

    @Test
    fun `seeking inside the ayah stays in the ayah`() {
        val seek = AyahNavigation.resolveSeek(fatiha, fatiha[1], targetMs = 4_000, durationMs = 9_000)
        assertTrue(seek is AyahNavigation.Seek.Within)
        assertEquals(4_000, (seek as AyahNavigation.Seek.Within).positionMs)
    }

    @Test
    fun `seeking past the end of the ayah moves to the next ayah and keeps going`() {
        // This is the case that breaks in most Quran players: the drag goes past the end of the
        // current file, and playback must continue with the next ayah rather than stop.
        val seek = AyahNavigation.resolveSeek(fatiha, fatiha[1], targetMs = 9_000, durationMs = 9_000)
        assertTrue("expected a move to the next ayah, got $seek", seek is AyahNavigation.Seek.MoveTo)
        assertEquals(3, (seek as AyahNavigation.Seek.MoveTo).ayah.number)
        assertTrue(seek.fromStart)

        val justBeforeEnd = AyahNavigation.resolveSeek(fatiha, fatiha[1], targetMs = 8_900, durationMs = 9_000)
        assertTrue("a seek within the tolerance counts as the end", justBeforeEnd is AyahNavigation.Seek.MoveTo)
    }

    @Test
    fun `seeking past the end of the last ayah ends playback`() {
        val seek = AyahNavigation.resolveSeek(fatiha, fatiha.last(), targetMs = 5_000, durationMs = 5_000)
        assertEquals(AyahNavigation.Seek.End, seek)
    }

    @Test
    fun `seeking before the start goes back to the previous ayah`() {
        val seek = AyahNavigation.resolveSeek(fatiha, fatiha[2], targetMs = -500, durationMs = 7_000)
        assertTrue(seek is AyahNavigation.Seek.MoveTo)
        assertEquals(2, (seek as AyahNavigation.Seek.MoveTo).ayah.number)

        val atStart = AyahNavigation.resolveSeek(fatiha, fatiha.first(), targetMs = -500, durationMs = 7_000)
        assertEquals(AyahNavigation.Seek.Within(0), atStart)
    }

    @Test
    fun `an unknown duration does not move the ayah`() {
        val seek = AyahNavigation.resolveSeek(fatiha, fatiha[1], targetMs = 1_000, durationMs = 0)
        assertEquals(AyahNavigation.Seek.Within(1_000), seek)
    }
}
