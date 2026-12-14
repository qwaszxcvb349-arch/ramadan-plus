package com.ramadanplus.chat

import com.ramadanplus.ui.chat.theme.BubbleCluster
import com.ramadanplus.ui.chat.theme.BubbleCluster.Entry
import com.ramadanplus.ui.chat.theme.BubbleRadii
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Runs of messages, by the spec's two-minute rule.
 *
 * The cases that matter are the ones a screenshot hides: three in a row where the middle is squared
 * twice, a run that changes sender, and a gap that is exactly two minutes rather than just under it.
 */
class BubbleClusterTest {

    private val t0 = 1_000_000L
    private fun mine(offsetMs: Long) = Entry(mine = true, sentAtMillis = t0 + offsetMs)
    private fun theirs(offsetMs: Long) = Entry(mine = false, sentAtMillis = t0 + offsetMs)

    private fun positions(vararg entries: Entry) = BubbleCluster.positions(entries.toList())

    @Test
    fun oneMessageIsABubbleOnItsOwn() {
        assertEquals(listOf(BubbleRadii.Position.SINGLE), positions(mine(0)))
    }

    @Test
    fun twoInARowAreAFirstAndALast() {
        assertEquals(
            listOf(BubbleRadii.Position.FIRST, BubbleRadii.Position.LAST),
            positions(mine(0), mine(30_000)),
        )
    }

    @Test
    fun threeInARowSquareTheMiddleTwice() {
        assertEquals(
            listOf(BubbleRadii.Position.FIRST, BubbleRadii.Position.MIDDLE, BubbleRadii.Position.LAST),
            positions(mine(0), mine(30_000), mine(60_000)),
        )
    }

    @Test
    fun aChangeOfSenderBreaksTheRun() {
        assertEquals(
            listOf(
                BubbleRadii.Position.SINGLE,
                BubbleRadii.Position.SINGLE,
                BubbleRadii.Position.SINGLE,
            ),
            positions(mine(0), theirs(10_000), mine(20_000)),
        )
    }

    @Test
    fun exactlyTwoMinutesStillCountsAsOneRunAndOneMillisecondMoreDoesNot() {
        assertEquals(
            listOf(BubbleRadii.Position.FIRST, BubbleRadii.Position.LAST),
            positions(mine(0), mine(BubbleCluster.SAME_RUN_MS)),
        )
        assertEquals(
            listOf(BubbleRadii.Position.SINGLE, BubbleRadii.Position.SINGLE),
            positions(mine(0), mine(BubbleCluster.SAME_RUN_MS + 1)),
        )
    }

    @Test
    fun aClockThatWentBackwardsKeepsTheRunTogether() {
        // Two bubbles touching on screen must not be drawn as strangers because a server stamp is a
        // second earlier than the one before it.
        assertEquals(
            listOf(BubbleRadii.Position.FIRST, BubbleRadii.Position.LAST),
            positions(mine(0), mine(-1_000)),
        )
    }

    @Test
    fun anEmptyConversationHasNoPositions() {
        assertEquals(emptyList<BubbleRadii.Position>(), BubbleCluster.positions(emptyList()))
    }
}
