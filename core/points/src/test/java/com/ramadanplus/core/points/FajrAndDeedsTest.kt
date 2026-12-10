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
        val plan = RamadanDeedPlan().plan("user-a", cycle = 1)
        assertEquals(30, plan.size)
        assertEquals(30, plan.toSet().size)
        assertTrue(plan.all { it in 0 until 45 })
    }

    @Test
    fun `deed plan is stable for the same user and cycle`() {
        val planner = RamadanDeedPlan()
        assertEquals(planner.plan("user-a", 1), planner.plan("user-a", 1))
        assertEquals(planner.deedForDay("user-a", 1, 5), planner.plan("user-a", 1)[4])
    }

    @Test
    fun `different users and cycles get different plans`() {
        val planner = RamadanDeedPlan()
        assertNotEquals(planner.plan("user-a", 1), planner.plan("user-b", 1))
        assertNotEquals(planner.plan("user-a", 1), planner.plan("user-a", 2))
    }

    @Test
    fun `no deed repeats inside a month of thirty days`() {
        val planner = RamadanDeedPlan()
        val month = (1..30).map { planner.deedForDay("user-a", 1, it) }
        assertEquals(30, month.toSet().size)
    }

    @Test
    fun `day beyond the plan wraps instead of failing`() {
        val planner = RamadanDeedPlan()
        assertEquals(
            planner.deedForDay("user-a", 1, 1),
            planner.deedForDay("user-a", 1, 31),
        )
    }
}
