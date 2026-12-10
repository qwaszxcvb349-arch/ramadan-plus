package com.ramadanplus.ui.deeds

import com.ramadanplus.core.points.AwardKind
import com.ramadanplus.core.points.AwardResult
import com.ramadanplus.core.points.FajrBadge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The Fajr record: 25 points a day, a run of days, the four badges, and no penalty for a miss.
 *
 * The record is the person's own word, so there is nothing to verify and nothing to repair: the
 * tests here are about the arithmetic of the run and about what a new day does to it.
 */
class FajrRecordTest {

    private fun record(controller: WorshipController, day: Long): WorshipState =
        controller.setFajr(localMillis(day, hour = 5), OFFSET_SUMMER, recorded = true).state

    @Test
    fun `recording fajr awards its points and starts the run`() {
        val controller = controllerOn(FakeStorage())
        val state = record(controller, DAY_2026_03_01)

        assertTrue(state.fajr.recordedToday)
        assertEquals(AwardKind.Fajr.points, state.totalPoints)
        assertEquals(1, state.fajr.streak)
        assertEquals(1, state.fajr.totalDays)
        assertEquals(FajrBadge.Three, state.fajr.nextBadge)
        assertEquals(2, state.fajr.daysToNextBadge)
    }

    @Test
    fun `un-recording the same day takes the points back`() {
        val storage = FakeStorage()
        val controller = controllerOn(storage)
        record(controller, DAY_2026_03_01)

        val state = controller.setFajr(localMillis(DAY_2026_03_01, hour = 6), OFFSET_SUMMER, recorded = false).state

        assertFalse(state.fajr.recordedToday)
        assertEquals(0, state.totalPoints)
        assertEquals(0, state.fajr.streak)
        assertEquals(0, state.fajr.totalDays)
        assertTrue(storage.snapshot.ledger.isEmpty())
    }

    @Test
    fun `the same day never counts twice`() {
        val storage = FakeStorage()
        val controller = controllerOn(storage)
        record(controller, DAY_2026_03_01)

        val again = controller.award(
            kind = AwardKind.Fajr,
            actionId = WorshipController.fajrActionId(DayKey(DAY_2026_03_01)),
            atEpochMillis = localMillis(DAY_2026_03_01, hour = 7),
        )

        assertTrue(again is AwardResult.Duplicate)
        assertEquals(AwardKind.Fajr.points, controller.state(
            localMillis(DAY_2026_03_01, hour = 7), OFFSET_SUMMER,
        ).totalPoints)
    }

    @Test
    fun `a run that is still alive reads on a new day before it is recorded`() {
        val controller = controllerOn(FakeStorage())
        record(controller, DAY_2026_03_01)

        val nextMorning = controller.state(localMillis(DAY_2026_03_02, hour = 4), OFFSET_SUMMER)

        assertFalse(nextMorning.fajr.recordedToday)
        assertEquals("yesterday's run is not over until a day is missed", 1, nextMorning.fajr.streak)
        assertEquals(AwardKind.Fajr.points, nextMorning.totalPoints)

        val recorded = record(controller, DAY_2026_03_02)
        assertEquals(2, recorded.fajr.streak)
        assertEquals(2, recorded.fajr.totalDays)
        assertEquals(2 * AwardKind.Fajr.points, recorded.totalPoints)
    }

    @Test
    fun `a missed day ends the run and costs nothing`() {
        val controller = controllerOn(FakeStorage())
        record(controller, DAY_2026_03_01)

        val twoDaysLater = controller.state(localMillis(DAY_2026_03_01 + 2, hour = 8), OFFSET_SUMMER)

        assertEquals(0, twoDaysLater.fajr.streak)
        assertEquals("the recorded day still counts as a day of participation", 1, twoDaysLater.fajr.totalDays)
        assertEquals(AwardKind.Fajr.points, twoDaysLater.totalPoints)
        assertEquals(1, twoDaysLater.level)
    }

    @Test
    fun `the three day badge is earned on the third day and only once`() {
        val controller = controllerOn(FakeStorage())

        assertNull(record(controller, DAY_2026_03_01).fajr.badgeEarnedToday)
        assertNull(record(controller, DAY_2026_03_01 + 1).fajr.badgeEarnedToday)

        val third = record(controller, DAY_2026_03_01 + 2)
        assertEquals(FajrBadge.Three, third.fajr.badgeEarnedToday)
        assertEquals(listOf(FajrBadge.Three), third.fajr.earnedBadges)
        assertEquals(FajrBadge.Seven, third.fajr.nextBadge)
        assertEquals(4, third.fajr.daysToNextBadge)

        val fourth = record(controller, DAY_2026_03_01 + 3)
        assertNull("the badge is not earned again the next day", fourth.fajr.badgeEarnedToday)
        assertEquals(4, fourth.fajr.streak)
        assertEquals(listOf(FajrBadge.Three), fourth.fajr.earnedBadges)
    }

    @Test
    fun `a badge stays after the run breaks`() {
        val controller = controllerOn(FakeStorage())
        repeat(3) { offset -> record(controller, DAY_2026_03_01 + offset) }

        // Four days of silence, then one day back.
        val back = record(controller, DAY_2026_03_01 + 7)

        assertEquals(1, back.fajr.streak)
        assertEquals(4, back.fajr.totalDays)
        assertEquals(listOf(FajrBadge.Three), back.fajr.earnedBadges)
        assertEquals(FajrBadge.Seven, back.fajr.nextBadge)
    }

    @Test
    fun `all four badges are earned by thirty consecutive days`() {
        val controller = controllerOn(FakeStorage())
        var state = record(controller, DAY_2026_03_01)
        for (offset in 1..29) {
            state = record(controller, DAY_2026_03_01 + offset)
        }

        assertEquals(30, state.fajr.streak)
        assertEquals(30, state.fajr.totalDays)
        assertEquals(FajrBadge.entries.toList(), state.fajr.earnedBadges)
        assertEquals(FajrBadge.Thirty, state.fajr.badgeEarnedToday)
        assertNull(state.fajr.nextBadge)
        assertEquals(0, state.fajr.daysToNextBadge)
        assertEquals(30 * AwardKind.Fajr.points, state.totalPoints)
        // 750 points is in the 600 band of the server's threshold table, which is level four.
        assertEquals(4, state.level)
    }

    @Test
    fun `the fajr record and the deed of the day add up in one total`() {
        val controller = controllerOn(FakeStorage())
        val noon = localMillis(DAY_2026_03_01, hour = 12)

        controller.setFajr(noon, OFFSET_SUMMER, recorded = true)
        val state = controller.toggleDeed(noon, OFFSET_SUMMER).state

        assertEquals(AwardKind.Fajr.points + AwardKind.DailyDeed.points, state.totalPoints)
    }
}
