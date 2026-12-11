package com.ramadanplus.ui.deeds

import com.ramadanplus.core.points.AwardKind
import com.ramadanplus.core.points.PointEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What happens to a phone that was already using the app when the deed plan became shared.
 *
 * The plan used to be seeded from a random id made once per install, so a phone can be holding a
 * check-off for a deed that today no longer shows. These tests hold the repair to three promises:
 * the deed the person actually ticked stays their deed for the rest of today, the points they
 * earned stay, and one day can never pay twice because of it.
 */
class DeedPlanMigrationTest {

    private val day = DayKey(DAY_2026_03_01)
    private val now = localMillis(DAY_2026_03_01, hour = 9)

    @Test
    fun `a tick made under the old plan keeps its deed and its points`() {
        val planned = DeedsSchedule().baseIndex(null, day)
        val tickedInstead = DeedCatalogue.all.indices.first { it != planned }
        val storage = FakeStorage(
            WorshipSnapshot(
                ledger = listOf(
                    PointEntry(
                        actionId = "deed:${day.ordinal}:$tickedInstead",
                        kind = AwardKind.DailyDeed,
                        points = AwardKind.DailyDeed.points,
                        atEpochMillis = now,
                    ),
                ),
            ),
        )

        val state = controllerOn(storage).state(now, OFFSET_SUMMER)

        assertEquals("today's deed stays the one that was ticked", tickedInstead, state.deed.index)
        assertTrue(state.deedChecked)
        assertEquals(AwardKind.DailyDeed.points, state.totalPoints)
    }

    @Test
    fun `the repair is written once and not on every read`() {
        val planned = DeedsSchedule().baseIndex(null, day)
        val tickedInstead = DeedCatalogue.all.indices.first { it != planned }
        val storage = FakeStorage(
            WorshipSnapshot(
                ledger = listOf(
                    PointEntry("deed:${day.ordinal}:$tickedInstead", AwardKind.DailyDeed, 15, now),
                ),
            ),
        )
        val controller = controllerOn(storage)

        controller.state(now, OFFSET_SUMMER)
        val afterFirstRead = storage.saveCount
        controller.state(now, OFFSET_SUMMER)
        controller.state(now, OFFSET_SUMMER)

        assertEquals("the repair is one write, not one per read", 1, afterFirstRead)
        assertEquals(1, storage.saveCount)
        assertEquals(1, storage.snapshot.swaps.count { it.day == day.ordinal })
    }

    @Test
    fun `a day pays once even when its deed changes under it`() {
        val storage = FakeStorage()
        val controller = controllerOn(storage)

        controller.toggleDeed(now, OFFSET_SUMMER)
        assertEquals(AwardKind.DailyDeed.points, controller.state(now, OFFSET_SUMMER).totalPoints)

        // Asking for another deed releases the points and gives a different deed.
        val afterSwap = controller.requestAnotherDeed(now, OFFSET_SUMMER).state
        assertFalse(afterSwap.deedChecked)
        assertEquals(0, afterSwap.totalPoints)

        // Ticking the new deed pays once, not twice.
        val afterSecondTick = controller.toggleDeed(now, OFFSET_SUMMER).state
        assertTrue(afterSecondTick.deedChecked)
        assertEquals(AwardKind.DailyDeed.points, afterSecondTick.totalPoints)
        assertEquals(1, storage.snapshot.ledger.size)
    }
}
