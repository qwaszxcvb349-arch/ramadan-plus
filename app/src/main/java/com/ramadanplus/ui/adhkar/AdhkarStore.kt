package com.ramadanplus.ui.adhkar

import android.content.Context
import java.util.Calendar

/**
 * Where the counters live between visits.
 *
 * On the device only, like the reading progress: the app has no account, and a counter that needed
 * a login would be a feature that stops working for the reader who has not signed up. One
 * preference file, one day key, and the counts encoded as `morning:id=3;evening:id=7`.
 */
class AdhkarStore(
    context: Context,
    private val calendar: () -> Calendar = { Calendar.getInstance() },
) {

    private val prefs = context.applicationContext
        .getSharedPreferences("adhkar_progress", Context.MODE_PRIVATE)

    /** The day the stored counts belong to, `yyyy-MM-dd` local. */
    fun todayKey(): String = AdhkarProgress.dayKey(calendar())

    /**
     * Today's progress. Counts from an earlier day are dropped here rather than in the screen, so
     * every caller gets the same answer about what "today" means.
     */
    fun load(): AdhkarProgress {
        val day = todayKey()
        val storedDay = prefs.getString(KEY_DAY, null)
        val storedCounts = decode(prefs.getString(KEY_COUNTS, null))
        val stored = if (storedDay != null) AdhkarProgress(storedDay, storedCounts) else null
        return AdhkarProgress.forDay(day, stored)
    }

    fun save(progress: AdhkarProgress) {
        prefs.edit()
            .putString(KEY_DAY, progress.dateKey)
            .putString(KEY_COUNTS, encode(progress.counts))
            .apply()
    }

    private fun encode(counts: Map<String, Int>): String =
        counts.entries
            .filter { it.value > 0 }
            .sortedBy { it.key }
            .joinToString(";") { "${it.key}=${it.value}" }

    private fun decode(raw: String?): Map<String, Int> {
        if (raw.isNullOrBlank()) return emptyMap()
        return raw.split(';').mapNotNull { entry ->
            val separator = entry.lastIndexOf('=')
            if (separator <= 0) return@mapNotNull null
            val value = entry.substring(separator + 1).toIntOrNull() ?: return@mapNotNull null
            entry.substring(0, separator) to value
        }.toMap()
    }

    private companion object {
        const val KEY_DAY = "day"
        const val KEY_COUNTS = "counts"
    }
}
