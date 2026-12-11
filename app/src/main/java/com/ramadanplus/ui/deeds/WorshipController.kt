package com.ramadanplus.ui.deeds

import com.ramadanplus.core.points.AwardKind
import com.ramadanplus.core.points.AwardResult
import com.ramadanplus.core.points.FajrBadge
import com.ramadanplus.core.points.FajrBadges
import com.ramadanplus.core.points.PointEntry
import com.ramadanplus.core.points.PointsEngine

sealed interface DeedActionResult {
    val state: WorshipState

    data class Changed(override val state: WorshipState) : DeedActionResult
    data class Frozen(override val state: WorshipState) : DeedActionResult
    data class NoOtherDeed(override val state: WorshipState) : DeedActionResult
}

sealed interface FajrActionResult {
    val state: WorshipState

    data class Changed(override val state: WorshipState) : FajrActionResult
    data class Frozen(override val state: WorshipState) : FajrActionResult
}

/**
 * The daily worship loop: one deed a day with a check-off, the Fajr record, and the points and
 * badges that come from them.
 *
 * It owns no state of its own. Every call reads the snapshot, changes it, writes it back, and
 * rebuilds the [WorshipState] from the clock. That is the whole rollover design: the day is an
 * input, never a stored field, so there is no midnight job that can fail to run, no "yesterday
 * was not closed" state, and no way for yesterday's check-off to appear on today's card.
 *
 * What carries over a rollover: the points ledger (so the total and the level), the recorded Fajr
 * days (so the streak and the badges), and the swaps of past days (so history stays history).
 * What does not: today's check-off, because it is looked up under today's day key and today's deed.
 *
 * Awarding goes through [PointsEngine], which already refuses a repeated action id. The ledger is
 * read by day, not by the deed's index: a day pays once whatever deed it holds, which is what makes
 * a plan that changed under an install safe (see [snapshotFor]).
 */
class WorshipController(
    private val storage: WorshipStorage,
    private val cycle: RamadanCycle? = null,
    private val schedule: DeedsSchedule = DeedsSchedule(),
) {

    fun state(nowMillis: Long, zoneOffsetMillis: Int): WorshipState {
        val snapshot = snapshotFor(nowMillis, zoneOffsetMillis)
        val day = DayKey.of(nowMillis, zoneOffsetMillis)
        val assignment = schedule.assignment(cycle, day, snapshot.swaps)
        val engine = engineFor(snapshot)
        val fajrDays = snapshot.fajrDays
        val streak = FajrStreak.current(fajrDays, day)
        val longest = FajrStreak.longestRun(fajrDays)
        val nextBadge = FajrBadge.entries.firstOrNull { it.days > longest }
        val recordedToday = day.ordinal in fajrDays

        return WorshipState(
            day = day,
            weekdayAr = day.weekdayAr(),
            deed = assignment,
            deedChecked = snapshot.ledger.any { deedIndexOn(it.actionId, day) != null },
            canSwap = schedule.swapCandidates(cycle, day, snapshot.swaps).isNotEmpty(),
            canEdit = day.ordinal >= latestRecordedDay(snapshot),
            totalPoints = engine.total,
            level = engine.level,
            pointsIntoLevel = engine.pointsIntoLevel(),
            pointsToNextLevel = engine.pointsToNextLevel(),
            // At the top of the table there is no next level, so the screen must not promise one.
            topLevel = engine.level >= PointsEngine.LEVEL_THRESHOLDS.size,
            fajr = FajrState(
                recordedToday = recordedToday,
                streak = streak,
                longestRun = longest,
                totalDays = fajrDays.size,
                earnedBadges = FajrBadges.forStreak(longest),
                nextBadge = nextBadge,
                daysToNextBadge = nextBadge?.let { it.days - longest } ?: 0,
                // The streak counted back from today can only equal a badge's length on the day
                // that run reached it, so this is exactly "earned today".
                badgeEarnedToday = if (recordedToday) FajrBadges.newlyEarned(streak) else null,
            ),
        )
    }

    /** Checks or unchecks today's deed. Unchecking takes the points back: it is a mis-tap fix. */
    fun toggleDeed(nowMillis: Long, zoneOffsetMillis: Int): DeedActionResult {
        val snapshot = snapshotFor(nowMillis, zoneOffsetMillis)
        val before = state(nowMillis, zoneOffsetMillis)
        if (!before.canEdit) return DeedActionResult.Frozen(before)

        val day = before.day
        val actionId = deedActionId(day, before.deed.index)
        val ledger = if (before.deedChecked) {
            revokeDeed(snapshot, day)
        } else {
            val engine = engineFor(snapshot)
            engine.award(actionId, AwardKind.DailyDeed, nowMillis)
            engine.entries()
        }
        storage.save(snapshot.copy(ledger = ledger))
        return DeedActionResult.Changed(state(nowMillis, zoneOffsetMillis))
    }

    /**
     * Replaces today's deed with one the person has not been given yet, releasing the points if
     * the deed being replaced was already checked. The swap belongs to today only.
     */
    fun requestAnotherDeed(nowMillis: Long, zoneOffsetMillis: Int): DeedActionResult {
        val snapshot = snapshotFor(nowMillis, zoneOffsetMillis)
        val before = state(nowMillis, zoneOffsetMillis)
        if (!before.canEdit) return DeedActionResult.Frozen(before)

        val day = before.day
        val candidates = schedule.swapCandidates(cycle, day, snapshot.swaps)
        if (candidates.isEmpty()) return DeedActionResult.NoOtherDeed(before)

        val ledger = if (before.deedChecked) {
            revokeDeed(snapshot, day)
        } else {
            snapshot.ledger
        }
        val attempt = (snapshot.swaps.filter { it.day == day.ordinal }.maxOfOrNull { it.attempt } ?: -1) + 1
        val swaps = snapshot.swaps + DeedSwap(day = day.ordinal, attempt = attempt, index = candidates.first())
        storage.save(WorshipSnapshot(ledger = ledger, fajrDays = snapshot.fajrDays, swaps = swaps))
        return DeedActionResult.Changed(state(nowMillis, zoneOffsetMillis))
    }

    /**
     * Records or un-records today's Fajr. The specification is explicit that this is the person's
     * own word and that the app does not verify the prayer, so the only thing stored is the mark.
     * Un-recording is allowed the same day only, which is a correction; a past day is frozen.
     */
    fun setFajr(nowMillis: Long, zoneOffsetMillis: Int, recorded: Boolean): FajrActionResult {
        val snapshot = snapshotFor(nowMillis, zoneOffsetMillis)
        val before = state(nowMillis, zoneOffsetMillis)
        if (!before.canEdit) return FajrActionResult.Frozen(before)

        val day = before.day
        val actionId = fajrActionId(day)
        val ledger = if (recorded) {
            val engine = engineFor(snapshot)
            engine.award(actionId, AwardKind.Fajr, nowMillis)
            engine.entries()
        } else {
            revoke(snapshot, actionId)
        }
        val fajrDays = if (recorded) snapshot.fajrDays + day.ordinal else snapshot.fajrDays - day.ordinal
        storage.save(WorshipSnapshot(ledger = ledger, fajrDays = fajrDays, swaps = snapshot.swaps))
        return FajrActionResult.Changed(state(nowMillis, zoneOffsetMillis))
    }

    /**
     * An award from another part of the app - a Quran page, a ward, adhkar - into the same
     * ledger, so the screen here shows one total and the level stays honest.
     */
    fun award(kind: AwardKind, actionId: String, atEpochMillis: Long): AwardResult {
        val snapshot = storage.load()
        val engine = engineFor(snapshot)
        val result = engine.award(actionId, kind, atEpochMillis)
        if (result is AwardResult.Awarded) {
            storage.save(snapshot.copy(ledger = engine.entries()))
        }
        return result
    }

    /**
     * The snapshot, after the one repair a plan change needs.
     *
     * The plan used to be seeded from a random id made once per install, so a phone can be holding
     * a check-off for today against a deed today no longer shows. Rewriting that check-off would
     * either lose points the person earned or let one day pay twice, and clearing it would tell
     * them they had not done what they did. So the deed they ticked stays today's deed: it is
     * written down as today's swap, which is exactly what a swap is, and from tomorrow the shared
     * plan is what they see.
     *
     * Idempotent: once a swap exists for the day, or the tick already matches the plan, nothing is
     * written. It runs on every entry point so no path can act on a half-repaired snapshot.
     */
    private fun snapshotFor(nowMillis: Long, zoneOffsetMillis: Int): WorshipSnapshot {
        val snapshot = storage.load()
        val day = DayKey.of(nowMillis, zoneOffsetMillis)
        if (snapshot.swaps.any { it.day == day.ordinal }) return snapshot
        val ticked = snapshot.ledger.firstNotNullOfOrNull { deedIndexOn(it.actionId, day) } ?: return snapshot
        if (ticked == schedule.baseIndex(cycle, day)) return snapshot
        val repaired = snapshot.copy(
            swaps = snapshot.swaps + DeedSwap(day = day.ordinal, attempt = 0, index = ticked),
        )
        storage.save(repaired)
        return repaired
    }

    /**
     * The catalogue index a `deed:<day>:<index>` action id carries, or null for any other action.
     * This is how the ledger answers "is today's deed done", so the deed's index cannot make a day
     * look undone or pay twice.
     */
    private fun deedIndexOn(actionId: String, day: DayKey): Int? {
        val parts = actionId.split(':')
        if (parts.size != 3 || parts[0] != "deed") return null
        if (parts[1].toLongOrNull() != day.ordinal) return null
        return parts[2].toIntOrNull()?.takeIf { it in DeedCatalogue.all.indices }
    }

    private fun revokeDeed(snapshot: WorshipSnapshot, day: DayKey): List<PointEntry> {
        val kept = snapshot.ledger.filterNot { deedIndexOn(it.actionId, day) != null }
        val engine = PointsEngine()
        engine.restore(kept)
        return engine.entries()
    }

    private fun engineFor(snapshot: WorshipSnapshot): PointsEngine =
        PointsEngine().apply { restore(snapshot.ledger) }

    private fun revoke(snapshot: WorshipSnapshot, actionId: String): List<PointEntry> {
        val kept = snapshot.ledger.filterNot { it.actionId == actionId }
        val engine = PointsEngine()
        engine.restore(kept)
        return engine.entries()
    }

    /**
     * The newest day any record mentions. A day older than this is shown read-only: after a
     * rollover, yesterday's Fajr can no longer be un-recorded. It is read from the records
     * themselves rather than from a high-water mark, so a wrong device clock that recorded
     * nothing leaves nothing behind to freeze the app.
     */
    private fun latestRecordedDay(snapshot: WorshipSnapshot): Long {
        var latest = Long.MIN_VALUE
        snapshot.fajrDays.forEach { if (it > latest) latest = it }
        snapshot.swaps.forEach { if (it.day > latest) latest = it.day }
        snapshot.ledger.forEach { entry ->
            val day = dayOfActionId(entry.actionId)
            if (day != null && day > latest) latest = day
        }
        return latest
    }

    /** Reads the day out of an action id of the form `deed:<day>:<index>` or `fajr:<day>`. */
    private fun dayOfActionId(actionId: String): Long? =
        actionId.split(':').firstOrNull { segment ->
            segment.length >= 4 && segment.all { it in '0'..'9' }
        }?.toLongOrNull()

    companion object {
        fun deedActionId(day: DayKey, index: Int): String = "deed:${day.ordinal}:$index"

        fun fajrActionId(day: DayKey): String = "fajr:${day.ordinal}"
    }
}
