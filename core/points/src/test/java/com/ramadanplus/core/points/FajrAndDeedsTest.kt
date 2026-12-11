package com.ramadanplus.core.points

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FajrAndDeedsTest {

    @Test
    fun `fajr badges unlock at 3, 7, 15 and 30 days`() {
        assertEquals(emptyList<FajrBadge>(), FajrBadges.forStreak(2))
        assertEquals(listOf(FajrBadge.Three), FajrBadges.forStreak(3))
        assertEquals(listOf(FajrBadge.Three, FajrBadge.Seven), FajrBadges.forStreak(9))
        assertEquals(4, FajrBadges.forStreak(30).size)
        assertEquals(4, FajrBadges.forStreak(31).size)
    }

    @Test
    fun `only the badge crossed today is reported as new`() {
        assertEquals(FajrBadge.Three, FajrBadges.newlyEarned(3))
        assertEquals(FajrBadge.Thirty, FajrBadges.newlyEarned(30))
        assertNull(FajrBadges.newlyEarned(4))
        assertNull(FajrBadges.newlyEarned(0))
    }

    @Test
    fun `deed plan picks 30 distinct deeds out of 45`() {
        val plan = RamadanDeedPlan().plan(cycle = 1)
        assertEquals(30, plan.size)
        assertEquals(30, plan.toSet().size)
        assertTrue(plan.all { it in 0 until 45 })
    }

    @Test
    fun `deed plan is the same on every phone`() {
        // Two planners stand for two installs. Nothing about either can change the plan, because
        // the seed is the cycle alone: this is the test the old per-install seed failed.
        val onePhone = RamadanDeedPlan()
        val anotherPhone = RamadanDeedPlan()
        assertEquals(onePhone.plan(1), anotherPhone.plan(1))
        assertEquals(onePhone.deedForDay(1, 9), anotherPhone.deedForDay(1, 9))
    }

    @Test
    fun `the plan is stable and a different cycle is a different month`() {
        val planner = RamadanDeedPlan()
        assertEquals(planner.plan(1), planner.plan(1))
        assertEquals(planner.deedForDay(1, 5), planner.plan(1)[4])
        assertNotEquals(planner.plan(1), planner.plan(2))
    }

    @Test
    fun `no deed repeats inside a month of thirty days`() {
        val planner = RamadanDeedPlan()
        val month = (1..30).map { planner.deedForDay(1, it) }
        assertEquals(30, month.toSet().size)
    }

    @Test
    fun `day beyond the plan wraps instead of failing`() {
        val planner = RamadanDeedPlan()
        assertEquals(planner.deedForDay(1, 1), planner.deedForDay(1, 31))
    }
}
