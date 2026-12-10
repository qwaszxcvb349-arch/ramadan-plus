package com.ramadanplus.ui.deeds

import com.ramadanplus.core.points.AwardKind
import com.ramadanplus.core.points.AwardResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The rollover: what counts for today, what resets, what carries over.
 *
 * Every test here drives the loop through the clock only. Nothing calls a "new day" method,
 * because there is none: the day is an input to every read, so these tests are also the argument
 * that no midnight job is needed and that a missed midnight cannot lose anything.
 */
class WorshipRolloverTest {

    @Test
    fun `checking today's deed awards its points`() {
        val storage = FakeStorage()
        val controller = controllerOn(storage)
        val noon = localMillis(DAY_2026_03_01, hour = 12)

        assertEquals(0, controller.state(noon, OFFSET_SUMMER).totalPoints)

        val result = controller.toggleDeed(noon, OFFSET_SUMMER)

        assertTrue(result is DeedActionResult.Changed)
        assertTrue(result.state.deedChecked)
        assertEquals(AwardKind.DailyDeed.points, result.state.totalPoints)
        assertEquals(1, storage.snapshot.ledger.size)
    }

    @Test
    fun `unchecking the same day takes the points back`() {
        val storage = FakeStorage()
        val controller = controllerOn(storage)
        val noon = localMillis(DAY_2026_03_01, hour = 12)

        controller.toggleDeed(noon, OFFSET_SUMMER)
        val result = controller.toggleDeed(noon, OFFSET_SUMMER)

        assertFalse(result.state.deedChecked)
        assertEquals(0, result.state.totalPoints)
        assertTrue(storage.snapshot.ledger.isEmpty())
    }

    @Test
    fun `after the day rolls over the check-off is gone and the points stay`() {
        val storage = FakeStorage()
        val controller = controllerOn(storage)
        val today = localMillis(DAY_2026_03_01, hour = 12)
        val tomorrow = localMillis(DAY_2026_03_02, hour = 9)

        val checked = controller.toggleDeed(today, OFFSET_SUMMER).state
        val next = controller.state(tomorrow, OFFSET_SUMMER)

        assertEquals(DayKey(DAY_2026_03_02), next.day)
        assertFalse("today's check-off must not appear on the new day", next.deedChecked)
        assertEquals("points carry over", AwardKind.DailyDeed.points, next.totalPoints)
        assertNotEquals("the new day brings a different deed", checked.deed.index, next.deed.index)
        assertEquals(1, storage.snapshot.ledger.size)
    }

    @Test
    fun `the rollover needs no write at midnight`() {
        val storage = FakeStorage()
        val controller = controllerOn(storage)
        controller.toggleDeed(localMillis(DAY_2026_03_01, hour = 12), OFFSET_SUMMER)
        val writesAfterChecking = storage.saveCount

        val next = controller.state(localMillis(DAY_2026_03_02, hour = 0), OFFSET_SUMMER)

        assertEquals("reading across midnight must not write", writesAfterChecking, storage.saveCount)
        assertEquals(DayKey(DAY_2026_03_02), next.day)
        assertFalse(next.deedChecked)
    }

    @Test
    fun `a check-off in the last second counts for that day and not the next`() {
        val storage = FakeStorage()
        val controller = controllerOn(storage)
        val lastSecond = localMillis(DAY_2026_03_01, hour = 23, minute = 59, second = 59)

        val result = controller.toggleDeed(lastSecond, OFFSET_SUMMER)
        assertEquals(DayKey(DAY_2026_03_01), result.state.day)

        val nextMinute = controller.state(lastSecond + 1_000L, OFFSET_SUMMER)
        assertEquals(DayKey(DAY_2026_03_02), nextMinute.day)
        assertFalse(nextMinute.deedChecked)
        assertEquals(AwardKind.DailyDeed.points, nextMinute.totalPoints)
    }

    @Test
    fun `reopening the app on the same day does not count the deed twice`() {
        val storage = FakeStorage()
        controllerOn(storage).toggleDeed(localMillis(DAY_2026_03_01, hour = 12), OFFSET_SUMMER)

        val reopened = controllerOn(storage)
        val state = reopened.state(localMillis(DAY_2026_03_01, hour = 20), OFFSET_SUMMER)

        assertTrue(state.deedChecked)
        assertEquals(AwardKind.DailyDeed.points, state.totalPoints)

        val again = reopened.award(
            kind = AwardKind.DailyDeed,
            actionId = WorshipController.deedActionId(state.day, state.deed.index),
            atEpochMillis = localMillis(DAY_2026_03_01, hour = 20),
        )
        assertTrue("the ledger must refuse the same action twice", again is AwardResult.Duplicate)
        assertEquals(AwardKind.DailyDeed.points, reopened.state(
            localMillis(DAY_2026_03_01, hour = 20), OFFSET_SUMMER,
        ).totalPoints)
    }

    @Test
    fun `a day nobody opened is skipped without losing anything`() {
        val storage = FakeStorage()
        val controller = controllerOn(storage)
        controller.toggleDeed(localMillis(DAY_2026_03_01, hour = 12), OFFSET_SUMMER)

        val afterThreeDays = controller.state(localMillis(DAY_2026_03_01 + 3, hour = 8), OFFSET_SUMMER)

        assertEquals(DayKey(DAY_2026_03_01 + 3), afterThreeDays.day)
        assertEquals(AwardKind.DailyDeed.points, afterThreeDays.totalPoints)
        assertFalse(afterThreeDays.deedChecked)
        assertEquals(
            "the deed is the one the plan has for that day, not the next in a queue",
            controller.state(localMillis(DAY_2026_03_01 + 3, hour = 8), OFFSET_SUMMER).deed.index,
            DeedsSchedule().baseIndex("user-a", null, DayKey(DAY_2026_03_01 + 3)),
        )
    }

    @Test
    fun `a clock that jumps back shows the earlier day without counting twice`() {
        val storage = FakeStorage()
        val controller = controllerOn(storage)
        controller.toggleDeed(localMillis(DAY_2026_03_01, hour = 12), OFFSET_SUMMER)

        val back = controller.state(localMillis(DAY_2026_03_01 - 1, hour = 12), OFFSET_SUMMER)
        assertEquals(DayKey(DAY_2026_03_01 - 1), back.day)
        assertFalse("an older day than the newest record is read-only", back.canEdit)
        assertEquals(AwardKind.DailyDeed.points, back.totalPoints)

        val forwardAgain = controller.state(localMillis(DAY_2026_03_01, hour = 13), OFFSET_SUMMER)
        assertTrue(forwardAgain.deedChecked)
        assertEquals(AwardKind.DailyDeed.points, forwardAgain.totalPoints)
        assertEquals(1, storage.snapshot.ledger.size)
    }

    @Test
    fun `a past day cannot be changed once a newer day has a record`() {
        val storage = FakeStorage()
        val controller = controllerOn(storage)
        controller.setFajr(localMillis(DAY_2026_03_01, hour = 5), OFFSET_SUMMER, recorded = true)

        val yesterday = localMillis(DAY_2026_03_01 - 1, hour = 12)

        assertTrue(controller.toggleDeed(yesterday, OFFSET_SUMMER) is DeedActionResult.Frozen)
        assertTrue(controller.setFajr(yesterday, OFFSET_SUMMER, recorded = true) is FajrActionResult.Frozen)
        assertEquals("nothing may be written for a frozen day", 1, storage.saveCount)
    }

    @Test
    fun `swapping the deed releases the points of the deed it replaced`() {
        val storage = FakeStorage()
        val controller = controllerOn(storage)
        val noon = localMillis(DAY_2026_03_01, hour = 12)
        val checked = controller.toggleDeed(noon, OFFSET_SUMMER).state

        val result = controller.requestAnotherDeed(noon, OFFSET_SUMMER)

        assertTrue(result is DeedActionResult.Changed)
        assertTrue(result.state.deed.swapped)
        assertNotEquals(checked.deed.index, result.state.deed.index)
        assertFalse("a new deed starts unchecked", result.state.deedChecked)
        assertEquals(0, result.state.totalPoints)
    }

    @Test
    fun `a swap belongs to its day and survives a restart`() {
        val storage = FakeStorage()
        val controller = controllerOn(storage)
        val noon = localMillis(DAY_2026_03_01, hour = 12)
        val swapped = controller.requestAnotherDeed(noon, OFFSET_SUMMER).state

        val reopened = controllerOn(storage)
        val sameDay = reopened.state(localMillis(DAY_2026_03_01, hour = 22), OFFSET_SUMMER)
        assertEquals(swapped.deed.index, sameDay.deed.index)
        assertTrue(sameDay.deed.swapped)

        val nextDay = reopened.state(localMillis(DAY_2026_03_02, hour = 8), OFFSET_SUMMER)
        assertEquals(
            DeedsSchedule().baseIndex("user-a", null, DayKey(DAY_2026_03_02)),
            nextDay.deed.index,
        )
        assertFalse(nextDay.deed.swapped)
    }

    @Test
    fun `points from another part of the app share the same total and level`() {
        val storage = FakeStorage()
        val controller = controllerOn(storage)
        val noon = localMillis(DAY_2026_03_01, hour = 12)

        controller.award(AwardKind.KhatmaCompletion, "khatma:20513", noon)
        val state = controller.state(noon, OFFSET_SUMMER)

        assertEquals(AwardKind.KhatmaCompletion.points, state.totalPoints)
        // A khatma is 200 points, which reaches the 100 threshold: level two on the server's table.
        assertEquals(2, state.level)
        assertFalse("the deed of the day is still unchecked", state.deedChecked)
    }
}
