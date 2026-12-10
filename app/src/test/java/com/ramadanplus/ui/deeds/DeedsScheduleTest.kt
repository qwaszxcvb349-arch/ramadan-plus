package com.ramadanplus.ui.deeds

import com.ramadanplus.core.points.RamadanDeedPlan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Which deed belongs to which day, and what "طلب عمل آخر" may offer.
 *
 * The specification asks that chosen deeds do not repeat until the group is exhausted. These
 * tests hold the schedule to that, and to the two rules that keep it from surprising a person:
 * the deed of a day never changes by itself, and a swap made on one day cannot change another.
 */
class DeedsScheduleTest {

    private val schedule = DeedsSchedule()
    private val userId = "user-a"
    private val day = DayKey(DAY_2026_03_01)

    @Test
    fun `the plan holds thirty distinct deeds out of forty five`() {
        val plan = schedule.planFor(userId, null)
        assertEquals(RamadanDeedPlan.PLAN_SIZE, plan.size)
        assertEquals(plan.size, plan.toSet().size)
        assertTrue(plan.all { it in DeedCatalogue.all.indices })
    }

    @Test
    fun `the deed of the day is the same all day and different the next day`() {
        val morning = schedule.assignment(userId, null, day, emptyList())
        val night = schedule.assignment(userId, null, day, emptyList())
        val tomorrow = schedule.assignment(userId, null, day.next(), emptyList())

        assertEquals(morning.index, night.index)
        assertNotEquals(morning.index, tomorrow.index)
        assertFalse(morning.swapped)
    }

    @Test
    fun `a month of days never repeats a deed`() {
        val month = (0 until RamadanDeedPlan.PLAN_SIZE)
            .map { schedule.baseIndex(userId, null, day.plusDays(it)) }
        assertEquals(RamadanDeedPlan.PLAN_SIZE, month.toSet().size)
    }

    @Test
    fun `inside a known cycle the deed is the day of Ramadan`() {
        val cycle = RamadanCycle(number = 1, firstDay = day)
        val fifth = day.plusDays(4)

        assertEquals(5, schedule.planDayNumber(cycle, fifth))
        assertEquals(
            RamadanDeedPlan().deedForDay(userId, 1, 5),
            schedule.baseIndex(userId, cycle, fifth),
        )
    }

    @Test
    fun `a swap takes a deed the plan left out`() {
        val inPlan = schedule.planFor(userId, null).toSet()
        val first = schedule.swapCandidates(userId, null, day, emptyList()).first()
        assertFalse("a swap should draw from the 15 deeds outside the plan first", first in inPlan)
    }

    @Test
    fun `a swap never offers the deed the day already holds`() {
        val current = schedule.baseIndex(userId, null, day)
        val candidates = schedule.swapCandidates(userId, null, day, emptyList())
        assertFalse(current in candidates)
    }

    @Test
    fun `swapping walks the deeds outside the plan without repeating one`() {
        var swaps = emptyList<DeedSwap>()
        val offered = mutableListOf<Int>()
        val outsidePlan = DeedCatalogue.all.size - RamadanDeedPlan.PLAN_SIZE

        repeat(outsidePlan) { attempt ->
            val next = schedule.swapCandidates(userId, null, day, swaps).first()
            offered += next
            swaps = swaps + DeedSwap(day = day.ordinal, attempt = attempt, index = next)
        }

        assertEquals(outsidePlan, offered.toSet().size)
        val inPlan = schedule.planFor(userId, null).toSet()
        assertTrue(offered.all { it !in inPlan })
    }

    @Test
    fun `after the deeds outside the plan are used a swap falls back to the rest`() {
        var swaps = emptyList<DeedSwap>()
        val outsidePlan = DeedCatalogue.all.size - RamadanDeedPlan.PLAN_SIZE
        repeat(outsidePlan) { attempt ->
            val next = schedule.swapCandidates(userId, null, day, swaps).first()
            swaps = swaps + DeedSwap(day = day.ordinal, attempt = attempt, index = next)
        }

        val held = swaps.map { it.index }.toSet() + schedule.baseIndex(userId, null, day)
        val next = schedule.swapCandidates(userId, null, day, swaps).first()

        assertFalse(next in held)
    }

    @Test
    fun `one day cannot take a deed another day swapped in`() {
        val otherDay = day.next()
        val taken = schedule.swapCandidates(userId, null, otherDay, emptyList()).first()
        val swaps = listOf(DeedSwap(day = otherDay.ordinal, attempt = 0, index = taken))

        assertFalse(taken in schedule.swapCandidates(userId, null, day, swaps))
    }

    @Test
    fun `the assignment follows the swap for that day only`() {
        val picked = schedule.swapCandidates(userId, null, day, emptyList()).first()
        val swaps = listOf(DeedSwap(day = day.ordinal, attempt = 0, index = picked))

        val assigned = schedule.assignment(userId, null, day, swaps)
        val tomorrow = schedule.assignment(userId, null, day.next(), swaps)

        assertEquals(picked, assigned.index)
        assertTrue(assigned.swapped)
        assertFalse(tomorrow.swapped)
        assertEquals(schedule.baseIndex(userId, null, day.next()), tomorrow.index)
    }

    @Test
    fun `a swap recorded outside the catalogue is ignored instead of crashing`() {
        val swaps = listOf(DeedSwap(day = day.ordinal, attempt = 0, index = 999))
        val assigned = schedule.assignment(userId, null, day, swaps)

        assertEquals(schedule.baseIndex(userId, null, day), assigned.index)
        assertFalse(assigned.swapped)
    }
}
