package com.ramadanplus.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The polling rule, tested where it cannot be faked: nothing older than the last thing shown is
 * shown again, and the delay it reports is the delay the person actually waited.
 */
class PushPollDecisionTest {

    private fun gift(id: String, at: Long) = PollItem(
        id = id,
        kind = NotificationKind.Gifts,
        title = "وصلتك هدية",
        body = "من صديق",
        createdAtEpochSeconds = at,
    )

    @Test
    fun `an empty poll changes nothing and reports no delay`() {
        val outcome = PushPollDecision.decide(emptyList(), lastSeenId = "g1", lastSeenAt = 100, now = 200)

        assertFalse(outcome.hasSomethingToShow)
        assertEquals("g1", outcome.newestId)
        assertNull(outcome.worstDelaySeconds)
    }

    @Test
    fun `only what is newer than the last shown is shown`() {
        val items = listOf(gift("g1", 100), gift("g2", 150), gift("g3", 170))

        val outcome = PushPollDecision.decide(items, lastSeenId = "g1", lastSeenAt = 100, now = 200)

        assertEquals(listOf("g2", "g3"), outcome.fresh.map { it.id })
        assertEquals("g3", outcome.newestId)
    }

    @Test
    fun `the delay is measured from the oldest wait, not promised from the interval`() {
        // The 15-minute interval is the schedule; this number is what the person actually waited.
        val items = listOf(gift("g2", 100), gift("g3", 850))

        val outcome = PushPollDecision.decide(items, lastSeenId = "g1", lastSeenAt = 50, now = 1000)

        assertEquals(900L, outcome.worstDelaySeconds)
    }

    @Test
    fun `an item seen before is not shown twice even if its id repeats`() {
        val items = listOf(gift("g1", 100))

        val outcome = PushPollDecision.decide(items, lastSeenId = "g1", lastSeenAt = 90, now = 200)

        assertFalse(outcome.hasSomethingToShow)
        assertTrue(outcome.fresh.isEmpty())
    }

    @Test
    fun `a clock that runs backwards cannot report a negative wait`() {
        val items = listOf(gift("g2", 500))

        val outcome = PushPollDecision.decide(items, lastSeenId = "g1", lastSeenAt = 100, now = 400)

        assertEquals(0L, outcome.worstDelaySeconds)
    }
}
