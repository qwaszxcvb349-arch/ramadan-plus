package com.ramadanplus.ui.adhkar

import java.util.Calendar
import java.util.Locale

/**
 * How far the reader has got with one day's adhkar.
 *
 * The counters are per time of day as well as per dhikr, because the same dhikr appears in both
 * sessions: tapping سبحان الله وبحمده a hundred times in the morning says nothing about the
 * evening. The whole thing is immutable and pure, so the rules (stop at the printed count, one
 * session completing does not touch the other, a new day starts clean) are unit-tested without a
 * device.
 *
 * [dateKey] is the local day the counts belong to. Progress from a previous day is dropped rather
 * than carried over: adhkar are said again every morning and every evening, and a counter left at
 * ٧/٧ from yesterday would tell the reader they had already finished today's.
 */
data class AdhkarProgress(
    val dateKey: String,
    val counts: Map<String, Int> = emptyMap(),
) {

    fun countOf(time: AdhkarTime, dhikr: Dhikr): Int = counts[key(time, dhikr.id)] ?: 0

    fun isDone(time: AdhkarTime, dhikr: Dhikr): Boolean = countOf(time, dhikr) >= dhikr.repeat

    /**
     * One tap. A completed dhikr stays completed: tapping past the printed count is not "more
     * dhikr", it is a mis-tap, and silently counting it would make the tally wrong.
     */
    fun tap(time: AdhkarTime, dhikr: Dhikr): AdhkarProgress {
        if (isDone(time, dhikr)) return this
        return copy(counts = counts + (key(time, dhikr.id) to countOf(time, dhikr) + 1))
    }

    /** Puts one dhikr back to zero, for a mis-tap or a restart. */
    fun resetItem(time: AdhkarTime, dhikr: Dhikr): AdhkarProgress =
        copy(counts = counts - key(time, dhikr.id))

    /** Puts a whole session back to zero. */
    fun resetSession(time: AdhkarTime, items: List<Dhikr>): AdhkarProgress =
        copy(counts = counts - AdhkarCatalog.itemsFor(items, time).map { key(time, it.id) }.toSet())

    /** How many dhikr of the session are finished. */
    fun doneCount(time: AdhkarTime, items: List<Dhikr>): Int =
        AdhkarCatalog.itemsFor(items, time).count { isDone(time, it) }

    /** Total taps so far in the session, for the progress bar. */
    fun tapCount(time: AdhkarTime, items: List<Dhikr>): Int =
        AdhkarCatalog.itemsFor(items, time).sumOf { countOf(time, it) }

    fun totalTaps(time: AdhkarTime, items: List<Dhikr>): Int =
        AdhkarCatalog.totalTaps(items, time)

    /** True only when every dhikr of the session has reached its count. */
    fun isSessionComplete(time: AdhkarTime, items: List<Dhikr>): Boolean {
        val session = AdhkarCatalog.itemsFor(items, time)
        return session.isNotEmpty() && session.all { isDone(time, it) }
    }

    private fun key(time: AdhkarTime, id: String): String = "${time.key}:$id"

    companion object {
        /** Today's progress, carrying yesterday's only if it is the same day. */
        fun forDay(dateKey: String, stored: AdhkarProgress?): AdhkarProgress =
            if (stored != null && stored.dateKey == dateKey) stored else AdhkarProgress(dateKey)

        /** `yyyy-MM-dd` in the device's own time zone, without java.time (minSdk 24). */
        fun dayKey(calendar: Calendar): String = String.format(
            Locale.US,
            "%04d-%02d-%02d",
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH) + 1,
            calendar.get(Calendar.DAY_OF_MONTH),
        )
    }
}
