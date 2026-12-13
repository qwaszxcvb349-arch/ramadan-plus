package com.ramadanplus.notifications

/**
 * What a poll found, decided without Android so the rule can be tested on its own.
 *
 * The poller reads one list of things waiting for this person, each with the instant the server
 * created it, and asks two questions: is it newer than the last thing we told them about, and how
 * late are we telling them. The second number is the one that matters to a person, so it is
 * computed here rather than described in a promise.
 */
data class PollItem(
    val id: String,
    val kind: NotificationKind,
    val title: String,
    val body: String,
    val createdAtEpochSeconds: Long,
)

/** What one poll concluded. */
data class PollOutcome(
    val newestId: String?,
    val fresh: List<PollItem>,
    /** How long the newest fresh item waited, in seconds. Null when there was nothing fresh. */
    val worstDelaySeconds: Long?,
) {
    val hasSomethingToShow: Boolean get() = fresh.isNotEmpty()
}

object PushPollDecision {

    /**
     * [lastSeenId] is the newest id already shown, and [lastSeenAt] the newest creation instant
     * already shown - an id alone is not enough, because a deleted item would make the next poll
     * treat everything as new again. [now] is the instant the poll ran.
     */
    fun decide(
        items: List<PollItem>,
        lastSeenId: String?,
        lastSeenAt: Long,
        now: Long,
    ): PollOutcome {
        if (items.isEmpty()) {
            return PollOutcome(newestId = lastSeenId, fresh = emptyList(), worstDelaySeconds = null)
        }
        val newest = items.maxByOrNull { it.createdAtEpochSeconds }!!
        val fresh = items
            .filter { it.createdAtEpochSeconds > lastSeenAt && it.id != lastSeenId }
            .sortedBy { it.createdAtEpochSeconds }
        val worst = fresh.maxOfOrNull { (now - it.createdAtEpochSeconds).coerceAtLeast(0L) }
        return PollOutcome(newestId = newest.id, fresh = fresh, worstDelaySeconds = worst)
    }
}
