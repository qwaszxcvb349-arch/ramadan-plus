package com.ramadanplus.core.selfheal

/**
 * The record of what went wrong and what was done about it.
 *
 * Ported from ARTEMIS (`artemis/core/repair.py`, `HealthMonitor`): every failure is logged, every
 * automatic fix is logged separately, and both are bounded so a repeating fault cannot grow the
 * app's memory without limit. The distinction is the one that matters on a phone someone relies on:
 * a fix is only written to the fix log after the repair has been verified, so "fixed" in this log
 * never means "attempted".
 */
class HealMonitor(
    private val clock: () -> Long = System::currentTimeMillis,
    private val capacity: Int = 50,
) {

    data class Entry(val at: Long, val kind: String, val detail: String)

    private val errorLog = ArrayDeque<Entry>()
    private val fixLog = ArrayDeque<Entry>()

    fun recordError(kind: String, detail: String) {
        push(errorLog, Entry(clock(), kind, trim(detail)))
    }

    fun recordFix(detail: String) {
        push(fixLog, Entry(clock(), "fix", trim(detail)))
    }

    /** Newest first. */
    fun errors(limit: Int = 20): List<Entry> = errorLog.toList().takeLast(limit).reversed()

    /** Newest first. */
    fun fixes(limit: Int = 20): List<Entry> = fixLog.toList().takeLast(limit).reversed()

    fun errorCount(): Int = errorLog.size

    fun fixCount(): Int = fixLog.size

    private fun push(log: ArrayDeque<Entry>, entry: Entry) {
        log.addLast(entry)
        while (log.size > capacity) log.removeFirst()
    }

    private fun trim(detail: String): String =
        if (detail.length <= 300) detail else detail.substring(0, 300)
}
