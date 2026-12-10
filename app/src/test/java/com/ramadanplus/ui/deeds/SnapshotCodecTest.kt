package com.ramadanplus.ui.deeds

import com.ramadanplus.core.points.AwardKind
import com.ramadanplus.core.points.PointEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The stored form of the snapshot.
 *
 * A row that cannot be read is dropped rather than repaired, because a repaired row is points
 * nobody earned. These tests cover the shapes a corrupt file can take.
 */
class SnapshotCodecTest {

    @Test
    fun `an entry survives the round trip`() {
        val entry = PointEntry("deed:20513:7", AwardKind.DailyDeed, AwardKind.DailyDeed.points, 1_800_000_000_000L)
        val back = SnapshotCodec.entriesFromRaw(SnapshotCodec.entriesToRaw(listOf(entry)))

        assertEquals(listOf(entry), back)
    }

    @Test
    fun `an action id with a colon or a pipe is preserved`() {
        val entry = PointEntry("group|chat:20513:1", AwardKind.WardCompletion, AwardKind.WardCompletion.points, 42L)
        val back = SnapshotCodec.entriesFromRaw(SnapshotCodec.entriesToRaw(listOf(entry)))

        assertEquals(entry.actionId, back.single().actionId)
    }

    @Test
    fun `a row with an unknown award is dropped`() {
        assertNull(SnapshotCodec.entryFromRaw("deed:20513:1\u001FNotAnAward\u001F1000"))
    }

    @Test
    fun `malformed rows are dropped instead of guessed`() {
        assertNull(SnapshotCodec.entryFromRaw(""))
        assertNull(SnapshotCodec.entryFromRaw("just-one-field"))
        assertNull(SnapshotCodec.entryFromRaw("\u001FDailyDeed\u001F1000"))
        assertNull(SnapshotCodec.entryFromRaw("deed:1\u001FDailyDeed\u001Fnot-a-number"))
        assertNull(SnapshotCodec.entryFromRaw("deed:1\u001FDailyDeed"))
    }

    @Test
    fun `one bad row does not take the good rows with it`() {
        val good = SnapshotCodec.entryToRaw(
            PointEntry("fajr:20513", AwardKind.Fajr, AwardKind.Fajr.points, 10L),
        )
        val back = SnapshotCodec.entriesFromRaw(setOf(good, "broken", "also\u001Fbroken"))

        assertEquals(1, back.size)
        assertEquals("fajr:20513", back.single().actionId)
        assertEquals(AwardKind.Fajr.points, back.single().points)
    }

    @Test
    fun `entries come back in time order`() {
        val late = PointEntry("b", AwardKind.QuranPage, AwardKind.QuranPage.points, 2_000L)
        val early = PointEntry("a", AwardKind.QuranPage, AwardKind.QuranPage.points, 1_000L)
        val back = SnapshotCodec.entriesFromRaw(SnapshotCodec.entriesToRaw(listOf(late, early)))

        assertEquals(listOf("a", "b"), back.map { it.actionId })
    }

    @Test
    fun `swaps survive the round trip in day and attempt order`() {
        val swaps = listOf(
            DeedSwap(day = 20514, attempt = 0, index = 3),
            DeedSwap(day = 20513, attempt = 1, index = 9),
            DeedSwap(day = 20513, attempt = 0, index = 2),
        )
        val back = SnapshotCodec.swapsFromRaw(SnapshotCodec.swapsToRaw(swaps))

        assertEquals(listOf(2, 9, 3), back.map { it.index })
        assertEquals(20513L, back.first().day)
    }

    @Test
    fun `a malformed swap row is dropped`() {
        assertNull(SnapshotCodec.swapFromRaw("20513\u001F0"))
        assertNull(SnapshotCodec.swapFromRaw("not-a-day\u001F0\u001F1"))
        assertNull(SnapshotCodec.swapFromRaw("20513\u001F-1\u001F1"))
        assertTrue(SnapshotCodec.swapsFromRaw(setOf("20513\u001F0\u001F1", "junk")).size == 1)
    }

    @Test
    fun `fajr days survive the round trip`() {
        val days = setOf(20513L, 20514L, 20515L)
        assertEquals(days, SnapshotCodec.fajrDaysFromRaw(SnapshotCodec.fajrDaysToRaw(days)))
    }

    @Test
    fun `a malformed fajr day is dropped`() {
        assertEquals(setOf(20513L), SnapshotCodec.fajrDaysFromRaw(setOf("20513", "yesterday")))
    }
}
