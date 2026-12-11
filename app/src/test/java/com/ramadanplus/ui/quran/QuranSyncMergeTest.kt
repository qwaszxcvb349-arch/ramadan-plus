package com.ramadanplus.ui.quran

import com.ramadanplus.data.model.QuranBookmark
import com.ramadanplus.data.model.QuranProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Two phones, one reading position: the rules that decide which place wins.
 *
 * A wrong answer here is the worst kind of quiet bug - it moves someone's mushaf back to a page
 * they already finished, or forwards to a page they never opened. The rules are pure, so they are
 * tested directly rather than through a screen.
 */
class QuranSyncMergeTest {

    private fun remote(surah: Int?, ayah: Int?, at: String?) =
        QuranProgress(surah = surah, ayah = ayah, page = 42, juz = 1, clientUpdatedAt = at)

    @Test
    fun `an instant is written the way the contract asks, in UTC`() {
        // 2026-12-11T12:00:00Z
        assertEquals("2026-12-11T12:00:00Z", QuranSyncMerge.isoUtc(1796990400000L))
    }

    @Test
    fun `a newer place from another phone is adopted`() {
        assertTrue(
            QuranSyncMerge.shouldAdopt(
                remote(2, 255, "2026-12-11T12:00:00Z"),
                "2026-12-11T11:59:59Z",
            ),
        )
    }

    @Test
    fun `an older place from another phone is not adopted`() {
        assertFalse(
            QuranSyncMerge.shouldAdopt(
                remote(2, 255, "2026-12-11T10:00:00Z"),
                "2026-12-11T12:00:00Z",
            ),
        )
    }

    @Test
    fun `the same instant means the two already agree, so nothing moves`() {
        assertFalse(
            QuranSyncMerge.shouldAdopt(
                remote(2, 255, "2026-12-11T12:00:00Z"),
                "2026-12-11T12:00:00Z",
            ),
        )
    }

    @Test
    fun `a phone that never read anything adopts the server's place`() {
        assertTrue(QuranSyncMerge.shouldAdopt(remote(2, 255, "2026-12-11T12:00:00Z"), null))
    }

    @Test
    fun `an account with no place at all is not adopted`() {
        assertFalse(QuranSyncMerge.shouldAdopt(remote(null, null, null), "2026-12-11T12:00:00Z"))
    }

    @Test
    fun `bookmarks the other phone made are added, and the ones already here are not`() {
        val local = listOf(VerseMark(2, 255, 42, "", 1L, serverId = "bm-1"))
        val remoteRows = listOf(
            QuranBookmark("bm-1", 2, 255, 42, null, null),
            QuranBookmark("bm-2", 18, 10, 293, "الكهف", null),
        )

        val missing = QuranSyncMerge.marksMissingLocally(local, remoteRows) { _, _ -> 1 }

        assertEquals(1, missing.size)
        assertEquals(18, missing[0].surah)
        assertEquals("الكهف", missing[0].label)
        assertEquals("bm-2", missing[0].serverId)
    }

    @Test
    fun `a bookmark with no usable page is placed by the bundled division`() {
        val missing = QuranSyncMerge.marksMissingLocally(
            emptyList(),
            listOf(QuranBookmark("bm-3", 36, 1, 0, null, null)),
        ) { surah, ayah -> if (surah == 36 && ayah == 1) 440 else 0 }

        assertEquals(440, missing[0].page)
    }

    @Test
    fun `a server bookmark that arrives twice is added once`() {
        val remoteRows = listOf(
            QuranBookmark("bm-1", 2, 255, 42, null, null),
            QuranBookmark("bm-9", 2, 255, 42, null, null),
        )

        assertEquals(1, QuranSyncMerge.marksMissingLocally(emptyList(), remoteRows) { _, _ -> 42 }.size)
    }
}
