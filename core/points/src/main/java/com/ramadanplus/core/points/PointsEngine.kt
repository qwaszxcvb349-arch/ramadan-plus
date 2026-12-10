package com.ramadanplus.core.points

/** One award in the ledger. [actionId] is the idempotency key the server also enforces. */
data class PointEntry(
    val actionId: String,
    val kind: AwardKind,
    val points: Int,
    val atEpochMillis: Long,
)

sealed interface AwardResult {
    data class Awarded(val total: Int, val level: Int, val levelUp: Boolean) : AwardResult
    data class Duplicate(val total: Int, val level: Int) : AwardResult
    data class Rejected(val reason: String) : AwardResult
}

/**
 * The points rules as a pure engine, testable without Android or Firebase.
 *
 * The app never owns the authoritative total: the same logic runs in the Worker against the
 * server ledger. The local copy shows the user an immediate, honest number.
 *
 * Levels follow [LEVEL_THRESHOLDS], the table the backend contract publishes. The first version
 * stepped a level every 500 points, which disagreed with the server: at 400 points the app said
 * level 1 where the server says level 3, and at 1000 the app said 3 against the server's 5. Two
 * screens telling one person different levels is the kind of thing that reads as the app lying.
 */
class PointsEngine(
    private val awardedActionIds: MutableSet<String> = mutableSetOf(),
) {
    private val ledger = mutableListOf<PointEntry>()

    val total: Int get() = ledger.sumOf { it.points }

    val level: Int get() = levelFor(total)

    fun entries(): List<PointEntry> = ledger.toList()

    /** The level for a total: the highest threshold it has reached, counting from level one. */
    fun levelFor(points: Int): Int {
        val safe = points.coerceAtLeast(0)
        var level = 1
        for (index in LEVEL_THRESHOLDS.indices) {
            if (safe >= LEVEL_THRESHOLDS[index]) level = index + 1
        }
        return level
    }

    /** Points earned since the current level began. */
    fun pointsIntoLevel(): Int {
        val safe = total.coerceAtLeast(0)
        return safe - LEVEL_THRESHOLDS[levelFor(safe) - 1]
    }

    /** Points still needed for the next level, or zero at the top level, where there is none. */
    fun pointsToNextLevel(): Int {
        val safe = total.coerceAtLeast(0)
        val level = levelFor(safe)
        if (level >= LEVEL_THRESHOLDS.size) return 0
        return LEVEL_THRESHOLDS[level] - safe
    }

    fun award(actionId: String, kind: AwardKind, atEpochMillis: Long): AwardResult {
        if (actionId.isBlank()) return AwardResult.Rejected("actionId is required")
        if (!awardedActionIds.add(actionId)) return AwardResult.Duplicate(total, level)

        val before = level
        ledger += PointEntry(actionId, kind, kind.points, atEpochMillis)
        val after = level
        return AwardResult.Awarded(total, after, levelUp = after > before)
    }

    /** Server-side restore of an existing ledger, e.g. after a sync. */
    fun restore(entries: List<PointEntry>) {
        ledger.clear()
        awardedActionIds.clear()
        entries.forEach { entry ->
            if (awardedActionIds.add(entry.actionId)) ledger += entry
        }
    }

    companion object {
        /**
         * The server's level thresholds, lowest first. Level N starts at entry N-1, so 0 is level
         * one, 100 is level two, and 10000 is the top level, thirteen.
         */
        val LEVEL_THRESHOLDS: IntArray =
            intArrayOf(0, 100, 300, 600, 1000, 1500, 2200, 3000, 4000, 5200, 6600, 8200, 10000)
    }
}
