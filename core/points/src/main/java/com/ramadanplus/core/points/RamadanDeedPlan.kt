package com.ramadanplus.core.points

/**
 * Phase 7: a catalogue of 45 deeds, of which 30 are chosen for a user's Ramadan, with no
 * repeats until the group is exhausted, and the same plan for the same user and cycle.
 *
 * The shuffle is seeded from the user id and the cycle, so the plan survives reinstalls and
 * two devices agree without a server round trip.
 */
class RamadanDeedPlan(
    private val catalogueSize: Int = CATALOGUE_SIZE,
    private val planSize: Int = PLAN_SIZE,
) {
    init {
        require(catalogueSize >= planSize) { "catalogue must hold at least planSize deeds" }
        require(planSize > 0) { "planSize must be positive" }
    }

    fun plan(userId: String, cycle: Int): List<Int> {
        val indices = (0 until catalogueSize).toMutableList()
        val random = java.util.Random(seed(userId, cycle))
        for (i in indices.lastIndex downTo 1) {
            val j = random.nextInt(i + 1)
            val tmp = indices[i]
            indices[i] = indices[j]
            indices[j] = tmp
        }
        return indices.take(planSize).toList()
    }

    /** The deed for a day of Ramadan (day 1 = first day), cycling the plan if the month is longer. */
    fun deedForDay(userId: String, cycle: Int, day: Int): Int {
        require(day >= 1) { "day starts at 1" }
        val plan = plan(userId, cycle)
        return plan[(day - 1) % plan.size]
    }

    private fun seed(userId: String, cycle: Int): Long {
        var hash = 1125899906842597L
        for (ch in userId) hash = 31 * hash + ch.code
        return hash * 31 + cycle
    }

    companion object {
        const val CATALOGUE_SIZE = 45
        const val PLAN_SIZE = 30
    }
}
