package com.ramadanplus.ui.quran

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The rules that decide what the bookmark list looks like, held to them.
 *
 * These are the failures nobody sees until it matters: a verse bookmarked twice, a bookmark that
 * comes back after it was deleted, an uploaded mark that is uploaded again. The store on the phone
 * is a thin wrapper over this, so the behaviour is tested here rather than assumed from a screenshot.
 */
class QuranMarksCodecTest {

    private fun mark(surah: Int, ayah: Int, page: Int = 1, at: Long = 1000L, label: String = "") =
        VerseMark(surah = surah, ayah = ayah, page = page, label = label, createdAt = at)

    @Test
    fun `a mark survives a round trip with its server id`() {
        val marks = listOf(
            mark(2, 255, page = 42, at = 10L, label = "آية الكرسي").copy(serverId = "bm-7"),
            mark(1, 1, page = 1, at = 20L),
        )
        val restored = QuranMarksCodec.decodeMarks(QuranMarksCodec.encodeMarks(marks))

        assertEquals(2, restored.size)
        assertEquals(2, restored[0].surah)
        assertEquals(255, restored[0].ayah)
        assertEquals(42, restored[0].page)
        assertEquals("آية الكرسي", restored[0].label)
        assertEquals("bm-7", restored[0].serverId)
        assertNull(restored[1].serverId)
    }

    @Test
    fun `marking the same verse twice leaves one bookmark and keeps its server id`() {
        val first = QuranMarksCodec.addMark(emptyList(), mark(2, 255).copy(serverId = "bm-1"))
        val again = QuranMarksCodec.addMark(first, mark(2, 255, at = 2000L, label = "ثانية"))

        assertEquals(1, again.size)
        assertEquals("ثانية", again[0].label)
        assertEquals("bm-1", again[0].serverId)
        assertEquals(2000L, again[0].createdAt)
    }

    @Test
    fun `the newest mark is first`() {
        var marks = QuranMarksCodec.addMark(emptyList(), mark(1, 1, at = 100L))
        marks = QuranMarksCodec.addMark(marks, mark(3, 5, at = 300L))
        marks = QuranMarksCodec.addMark(marks, mark(4, 9, at = 200L))

        assertEquals(listOf(3 to 5, 4 to 9, 1 to 1), marks.map { it.surah to it.ayah })
    }

    @Test
    fun `a deleted mark does not come back and the others stay`() {
        val marks = listOf(mark(1, 1), mark(2, 2))
        val left = QuranMarksCodec.removeMark(marks, 1, 1)

        assertEquals(listOf(2), left.map { it.surah })
    }

    @Test
    fun `only marks without a server id are waiting to be uploaded, oldest first`() {
        val marks = listOf(
            mark(1, 1, at = 300L).copy(serverId = "bm-3"),
            mark(2, 2, at = 100L),
            mark(3, 3, at = 200L),
        )
        val pending = QuranMarksCodec.pending(marks)

        assertEquals(listOf(2, 3), pending.map { it.surah })
    }

    @Test
    fun `an uploaded mark stops being pending`() {
        val marks = listOf(mark(2, 2, at = 100L))
        val after = QuranMarksCodec.attachServerId(marks, 2, 2, "bm-9")

        assertTrue(QuranMarksCodec.pending(after).isEmpty())
        assertEquals("bm-9", after[0].serverId)
    }

    @Test
    fun `a broken document reads as no marks instead of refusing to open`() {
        assertEquals(emptyList<VerseMark>(), QuranMarksCodec.decodeMarks("{not json"))
        assertEquals(emptyList<VerseMark>(), QuranMarksCodec.decodeMarks(null))
        assertEquals(emptyList<VerseMark>(), QuranMarksCodec.decodeMarks(""))
    }

    @Test
    fun `a row that is not a whole position is dropped and the rest is kept`() {
        val text = """{"items":[{"surah":0,"ayah":5,"page":1},{"surah":2,"ayah":255,"page":42}]}"""
        val marks = QuranMarksCodec.decodeMarks(text)

        assertEquals(1, marks.size)
        assertEquals(255, marks[0].ayah)
    }
}
