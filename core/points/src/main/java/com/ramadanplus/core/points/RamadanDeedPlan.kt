package com.ramadanplus.core.points

/**
 * Phase 7: a catalogue of 45 deeds, of which 30 are chosen for a Ramadan, with no repeats until
 * the group is exhausted, and one plan that every phone sees.
 *
 * The shuffle is seeded from the cycle alone - not from a user id, and not from the install. So day
 * 9 of a given Ramadan is the same deed on every phone, clearing the app's data does not reshuffle
 * the month, and two people comparing their day are looking at the same deed.
 *
 * That is the owner's decision of 11 December 2026, and the reason for it is visible in the
 * screenshots of that morning: the seed used to be a random id made once per install, and three
 * installs on one day showed three different deeds. A plan per person is not a plan.
 *
 * Seeding each day separately would make the deed a function of the day as well, and it is not done
 * here on purpose: a fresh shuffle per day can hand out the same deed two days running, and the
 * specification asks that chosen deeds do not repeat until the group is exhausted. One order for
 * the month, one deed per day of it.
 */
class RamadanDeedPlan(
    private val catalogueSize: Int = CATALOGUE_SIZE,
    private val planSize: Int = PLAN_SIZE,
) {
    init {
        require(catalogueSize >= planSize) { "catalogue must hold at least planSize deeds" }
        require(planSize > 0) { "planSize must be positive" }
    }

    /** The month's deeds in order. The same list for everyone, for a given cycle. */
    fun plan(cycle: Int): List<Int> {
        val indices = (0 until catalogueSize).toMutableList()
        val random = java.util.Random(seed(cycle))
        for (i in indices.lastIndex downTo 1) {
            val j = random.nextInt(i + 1)
            val tmp = indices[i]
            indices[i] = indices[j]
            indices[j] = tmp
        }
        return indices.take(planSize).toList()
    }

    /** The deed for a day of Ramadan (day 1 = first day), cycling the plan if the month is longer. */
    fun deedForDay(cycle: Int, day: Int): Int {
        require(day >= 1) { "day starts at 1" }
        val plan = plan(cycle)
        return plan[(day - 1) % plan.size]
    }

    /** The seed: one constant and the cycle, so nothing about the phone can change the plan. */
    private fun seed(cycle: Int): Long = SHARED_SEED * 31 + cycle

    companion object {
        const val CATALOGUE_SIZE = 45
        const val PLAN_SIZE = 30

        /** The constant half of the seed. Changing it reshuffles every month for everyone. */
        private const val SHARED_SEED = 1125899906842597L
    }
}
