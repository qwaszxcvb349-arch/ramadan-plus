package com.ramadanplus.ui.deeds

import com.ramadanplus.core.points.RamadanDeedPlan

/**
 * A Ramadan the app is running inside: which one, and the local day it began on.
 *
 * The app works with no account and no network, so a cycle can be unknown. When it is unknown the
 * deed still has to be one deed a day, the same one all day, and a different one tomorrow; see
 * [DeedsSchedule.planDayNumber] for the rule that does that without a Hijri conversion.
 */
data class RamadanCycle(
    val number: Int,
    val firstDay: DayKey,
    val lengthDays: Int = RamadanDeedPlan.PLAN_SIZE,
) {
    fun contains(day: DayKey): Boolean =
        day.ordinal >= firstDay.ordinal && day.ordinal < firstDay.ordinal + lengthDays
}

/** The deed chosen for one day, and whether the person asked for it instead of the plan's pick. */
data class DeedAssignment(
    val index: Int,
    val deed: Deed,
    val swapped: Boolean,
)

/**
 * One "give me another deed" for [day] (a [DayKey.ordinal]): the [attempt]-th swap of that day
 * chose catalogue [index]. Swaps are kept per day so a swap made yesterday cannot change today.
 */
data class DeedSwap(
    val day: Long,
    val attempt: Int,
    val index: Int,
)

/**
 * Which deed belongs to which day, and which deeds are left to offer when a person asks for
 * another one. Built on [RamadanDeedPlan], whose seeded shuffle already gives the same 30 deeds
 * for the same user and cycle on every device and after every reinstall.
 *
 * The specification asks that chosen deeds do not repeat until the group is exhausted, by a fair
 * distribution. The rule here is: a swap draws first from the deeds the plan left out, then from
 * plan deeds no other day is using, and only when nothing is left does it reuse one. It is
 * deterministic, so two devices with the same history show the same offer.
 */
class DeedsSchedule(
    private val plan: RamadanDeedPlan = RamadanDeedPlan(),
    private val catalogue: List<Deed> = DeedCatalogue.all,
) {

    init {
        require(catalogue.size == RamadanDeedPlan.CATALOGUE_SIZE) {
            "catalogue must hold ${RamadanDeedPlan.CATALOGUE_SIZE} deeds"
        }
    }

    fun planFor(userId: String, cycle: RamadanCycle?): List<Int> =
        plan.plan(userId, cycle?.number ?: OFFLINE_CYCLE)

    /**
     * The day's position inside the plan, counting from 1.
     *
     * Inside a known cycle it is the day of Ramadan, which is what the specification describes.
     * Outside one, the plan still has to hand out one deed a day with no repeats inside a month,
     * so the day number is the day itself taken modulo the plan length. That needs no Hijri
     * calendar, no network and no account, and it is stable for a given day.
     */
    fun planDayNumber(cycle: RamadanCycle?, day: DayKey): Int =
        if (cycle != null && cycle.contains(day)) {
            (day.ordinal - cycle.firstDay.ordinal + 1).toInt()
        } else {
            Math.floorMod(day.ordinal, RamadanDeedPlan.PLAN_SIZE.toLong()).toInt() + 1
        }

    fun baseIndex(userId: String, cycle: RamadanCycle?, day: DayKey): Int =
        plan.deedForDay(
            userId = userId,
            cycle = cycle?.number ?: OFFLINE_CYCLE,
            day = planDayNumber(cycle, day),
        )

    fun assignment(
        userId: String,
        cycle: RamadanCycle?,
        day: DayKey,
        swaps: List<DeedSwap>,
    ): DeedAssignment {
        val chosen = swaps.filter { it.day == day.ordinal }.maxByOrNull { it.attempt }
        val base = baseIndex(userId, cycle, day)
        val index = chosen?.index?.takeIf { it in catalogue.indices } ?: base
        return DeedAssignment(
            index = index,
            deed = catalogue[index],
            swapped = chosen != null && chosen.index == index,
        )
    }

    /**
     * The deeds this day may be swapped to, best first. Never the deed the day already holds,
     * and never a deed another day has already swapped in.
     */
    fun swapCandidates(
        userId: String,
        cycle: RamadanCycle?,
        day: DayKey,
        swaps: List<DeedSwap>,
    ): List<Int> {
        val heldToday = swaps.filter { it.day == day.ordinal }.map { it.index }.toSet() +
            baseIndex(userId, cycle, day)
        val takenOtherDays = swaps.filter { it.day != day.ordinal }.map { it.index }.toSet()
        val inPlan = planFor(userId, cycle).toSet()

        val unusedOutsidePlan = catalogue.indices.filter {
            it !in inPlan && it !in takenOtherDays && it !in heldToday
        }
        val unusedInsidePlan = catalogue.indices.filter {
            it in inPlan && it !in takenOtherDays && it !in heldToday
        }
        val fresh = unusedOutsidePlan + unusedInsidePlan
        if (fresh.isNotEmpty()) return fresh

        val anythingElse = catalogue.indices.filter { it !in heldToday }
        return anythingElse.ifEmpty { catalogue.indices.toList() }
    }

    companion object {
        /** The cycle number used when the app has no Ramadan cycle: a fixed, documented one. */
        const val OFFLINE_CYCLE = 0
    }
}
