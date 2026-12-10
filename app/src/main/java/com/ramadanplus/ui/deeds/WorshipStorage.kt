package com.ramadanplus.ui.deeds

import com.ramadanplus.core.points.AwardKind
import com.ramadanplus.core.points.PointEntry

/**
 * Everything the worship loop keeps on the device: the points ledger, the recorded Fajr days and
 * the deeds people swapped in.
 *
 * There is no fourth thing. What was done today is read back out of the ledger, the streak is
 * read out of the Fajr days, and the deed of the day is computed from the plan and the swaps.
 * One copy of the truth is what makes the rollover safe: at midnight nothing has to be copied,
 * cleared or repaired, because nothing was ever derived twice.
 *
 * The ledger is the same ledger [com.ramadanplus.core.points.PointsEngine] keeps in memory, and it
 * is stored whole so that other parts of the app (a Quran page, a ward, adhkar) can award through
 * the same controller instead of keeping a second set of points.
 */
data class WorshipSnapshot(
    val ledger: List<PointEntry> = emptyList(),
    val fajrDays: Set<Long> = emptySet(),
    val swaps: List<DeedSwap> = emptyList(),
)

interface WorshipStorage {
    fun load(): WorshipSnapshot
    fun save(snapshot: WorshipSnapshot)
}

/**
 * The stored text form of a [WorshipSnapshot], kept apart from Android so it can be tested on a
 * plain JVM. A row that cannot be read is dropped, not repaired by guesswork: a corrupt row must
 * never turn into points nobody earned.
 */
object SnapshotCodec {

    /** ASCII unit separator: it cannot appear in an action id we build, and it is not a digit. */
    private const val SEP = '\u001F'

    fun entriesToRaw(entries: List<PointEntry>): Set<String> =
        entries.map { entryToRaw(it) }.toSet()

    fun entryToRaw(entry: PointEntry): String =
        entry.actionId + SEP + entry.kind.name + SEP + entry.atEpochMillis.toString()

    fun entryFromRaw(raw: String): PointEntry? {
        val parts = raw.split(SEP)
        if (parts.size != 3) return null
        val actionId = parts[0]
        if (actionId.isBlank()) return null
        val kind = AwardKind.entries.firstOrNull { it.name == parts[1] } ?: return null
        val at = parts[2].toLongOrNull() ?: return null
        return PointEntry(actionId = actionId, kind = kind, points = kind.points, atEpochMillis = at)
    }

    fun entriesFromRaw(raw: Set<String>): List<PointEntry> =
        raw.mapNotNull { entryFromRaw(it) }.sortedBy { it.atEpochMillis }

    fun swapsToRaw(swaps: List<DeedSwap>): Set<String> =
        swaps.map { "${it.day}$SEP${it.attempt}$SEP${it.index}" }.toSet()

    fun swapFromRaw(raw: String): DeedSwap? {
        val parts = raw.split(SEP)
        if (parts.size != 3) return null
        val day = parts[0].toLongOrNull() ?: return null
        val attempt = parts[1].toIntOrNull() ?: return null
        val index = parts[2].toIntOrNull() ?: return null
        if (attempt < 0 || index < 0) return null
        return DeedSwap(day = day, attempt = attempt, index = index)
    }

    fun swapsFromRaw(raw: Set<String>): List<DeedSwap> =
        raw.mapNotNull { swapFromRaw(it) }.sortedWith(compareBy({ it.day }, { it.attempt }))

    fun fajrDaysToRaw(days: Set<Long>): Set<String> = days.map { it.toString() }.toSet()

    fun fajrDaysFromRaw(raw: Set<String>): Set<Long> = raw.mapNotNull { it.toLongOrNull() }.toSet()
}
