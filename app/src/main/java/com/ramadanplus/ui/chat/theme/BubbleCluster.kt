package com.ramadanplus.ui.chat.theme

/**
 * Which bubble starts, continues and ends a run (messaging spec §1.3's cluster rule).
 *
 * A run is one sender's messages with no more than two minutes between them. The first and last
 * bubble of a run carry one squared spine corner, the ones in between carry two, and a bubble on its
 * own carries one: that is what makes a conversation read as paragraphs instead of a stack of boxes.
 *
 * Pure, and tested on its own, because the drawing cannot be checked by eye for the case that matters
 * - a run of three where the middle one is squared twice.
 */
object BubbleCluster {

    /** The gap after which two messages from the same sender stop being one paragraph. */
    const val SAME_RUN_MS: Long = 2 * 60 * 1000

    /** One message, as the rule needs it: who wrote it and when. */
    data class Entry(val mine: Boolean, val sentAtMillis: Long)

    /**
     * The position of each entry in its run, in the same order.
     *
     * Times may arrive out of order from a server; the comparison is by the gap between neighbours in
     * the list as drawn, which is the order the person reads, not by sorting. A negative gap (a clock
     * that went backwards, or a queued message stamped earlier) still counts as one run, because two
     * bubbles touching on screen must not be drawn as if they were strangers.
     */
    fun positions(entries: List<Entry>): List<BubbleRadii.Position> {
        if (entries.isEmpty()) return emptyList()
        // A gap of two minutes or less keeps the run; so does any negative gap. Only a positive gap
        // longer than two minutes breaks it, which is why this is `<=` and not a range check.
        fun together(a: Entry, b: Entry) =
            a.mine == b.mine && (b.sentAtMillis - a.sentAtMillis) <= SAME_RUN_MS
        val sameAsPrevious = entries.indices.map { i -> i > 0 && together(entries[i - 1], entries[i]) }
        val sameAsNext = entries.indices.map { i -> i < entries.lastIndex && together(entries[i], entries[i + 1]) }
        return entries.indices.map { i ->
            when {
                sameAsPrevious[i] && sameAsNext[i] -> BubbleRadii.Position.MIDDLE
                sameAsPrevious[i] -> BubbleRadii.Position.LAST
                sameAsNext[i] -> BubbleRadii.Position.FIRST
                else -> BubbleRadii.Position.SINGLE
            }
        }
    }
}
