package com.ramadanplus.ui.deeds

import com.ramadanplus.core.points.FajrBadge
import com.ramadanplus.core.points.FajrBadges

/** The Fajr record as the screen shows it: today's mark, the run, the total, and the badges. */
data class FajrState(
    val recordedToday: Boolean,
    val streak: Int,
    val longestRun: Int,
    val totalDays: Int,
    val earnedBadges: List<FajrBadge>,
    val nextBadge: FajrBadge?,
    val daysToNextBadge: Int,
    val badgeEarnedToday: FajrBadge?,
)

/**
 * Everything the deeds screen draws, for one day.
 *
 * It is derived, not stored: [com.ramadanplus.ui.deeds.WorshipController] rebuilds it from the
 * snapshot every time, so there is no second copy of the truth to fall out of step at midnight.
 */
data class WorshipState(
    val day: DayKey,
    val weekdayAr: String,
    val deed: DeedAssignment,
    val deedChecked: Boolean,
    val canSwap: Boolean,
    /** False when the device clock is showing a day that is older than the newest record. */
    val canEdit: Boolean,
    val totalPoints: Int,
    val level: Int,
    val pointsIntoLevel: Int,
    val pointsToNextLevel: Int,
    val topLevel: Boolean,
    val fajr: FajrState,
)

/**
 * Runs of days, over the Fajr record.
 *
 * A day is recorded or it is not; there is no partial state and nothing to repair. Both numbers
 * the screen needs fall out of the set of recorded days, which is why nothing has to be rewritten
 * when the day changes.
 */
object FajrStreak {

    /**
     * The run that is still alive on [today]: the days counted back from today, or, if today is
     * not recorded yet, back from yesterday. A run that ended before yesterday is over and reads
     * zero, which is how a missed day shows without any penalty being applied.
     */
    fun current(days: Set<Long>, today: DayKey): Int {
        val start = if (today.ordinal in days) today else today.previous()
        if (start.ordinal !in days) return 0
        var count = 0
        var cursor = start
        while (cursor.ordinal in days) {
            count++
            cursor = cursor.previous()
        }
        return count
    }

    /**
     * The longest run ever recorded. Badges are earned from this, not from [current], because the
     * specification says a missed day never takes a badge away: once a run of 3 existed, it
     * existed.
     */
    fun longestRun(days: Set<Long>): Int {
        var best = 0
        for (ordinal in days) {
            if (ordinal - 1 in days) continue // not the first day of a run
            var count = 0
            var cursor = ordinal
            while (cursor in days) {
                count++
                cursor++
            }
            if (count > best) best = count
        }
        return best
    }

    fun earnedBadges(days: Set<Long>): List<FajrBadge> = FajrBadges.forStreak(longestRun(days))

    fun nextBadge(days: Set<Long>): FajrBadge? {
        val longest = longestRun(days)
        return FajrBadge.entries.firstOrNull { it.days > longest }
    }
}
