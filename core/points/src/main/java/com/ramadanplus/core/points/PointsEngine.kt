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
 * [levelStep] is a product decision the specification does not fix. 500 is a documented
 * default, not a claim about his intent; PROJECT_STATE.md lists it for him to confirm.
 */
class PointsEngine(
    private val levelStep: Int = DEFAULT_LEVEL_STEP,
    private val awardedActionIds: MutableSet<String> = mutableSetOf(),
) {
    private val ledger = mutableListOf<PointEntry>()

    init {
        require(levelStep > 0) { "levelStep must be positive" }
    }

    val total: Int get() = ledger.sumOf { it.points }

    val level: Int get() = levelFor(total)

    fun entries(): List<PointEntry> = ledger.toList()

    fun levelFor(points: Int): Int = points / levelStep + 1

    fun pointsIntoLevel(): Int = total % levelStep

    fun pointsToNextLevel(): Int = levelStep - pointsIntoLevel()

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
        const val DEFAULT_LEVEL_STEP = 500
    }
}
