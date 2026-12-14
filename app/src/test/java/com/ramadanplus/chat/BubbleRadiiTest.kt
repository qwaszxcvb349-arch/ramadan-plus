package com.ramadanplus.chat

import com.ramadanplus.ui.chat.theme.BubbleRadii
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The tail-free bubble's four corners, position by position.
 *
 * The point of this test is that the squared corner sits on the sender's spine and moves with the
 * position in a run: a bubble drawn with the wrong one of these looks almost right, which is the kind
 * of wrong that survives a review.
 */
class BubbleRadiiTest {

    private fun corners(position: BubbleRadii.Position, mine: Boolean) = BubbleRadii.corners(position, mine)

    @Test
    fun aSingleBubbleIsRoundExceptOnItsSpine() {
        assertEquals(listOf(18f, 18f, 18f, 4f), corners(BubbleRadii.Position.SINGLE, mine = true))
        assertEquals(listOf(18f, 18f, 4f, 18f), corners(BubbleRadii.Position.SINGLE, mine = false))
    }

    @Test
    fun theFirstOfARunIsTheSameAsASingle() {
        assertEquals(
            corners(BubbleRadii.Position.SINGLE, mine = true),
            corners(BubbleRadii.Position.FIRST, mine = true),
        )
    }

    @Test
    fun theMiddleOfARunIsSquaredOnBothSpineCorners() {
        assertEquals(listOf(4f, 18f, 18f, 4f), corners(BubbleRadii.Position.MIDDLE, mine = true))
        assertEquals(listOf(18f, 4f, 4f, 18f), corners(BubbleRadii.Position.MIDDLE, mine = false))
    }

    @Test
    fun theLastOfARunIsSquaredOnlyWhereItMeetsTheOneAboveIt() {
        assertEquals(listOf(4f, 18f, 18f, 18f), corners(BubbleRadii.Position.LAST, mine = true))
        assertEquals(listOf(18f, 4f, 18f, 18f), corners(BubbleRadii.Position.LAST, mine = false))
    }

    @Test
    fun theSquaredCornersAreOnTheSpineAndNowhereElse() {
        // The middle of a run is squared twice, on both spine corners, because it touches a bubble
        // above and below; every other position is squared once. The first version of this test
        // asserted one for every position and failed a geometry that was right.
        val expected = mapOf(
            BubbleRadii.Position.SINGLE to 1,
            BubbleRadii.Position.FIRST to 1,
            BubbleRadii.Position.MIDDLE to 2,
            BubbleRadii.Position.LAST to 1,
        )
        for (position in BubbleRadii.Position.entries) {
            val count = corners(position, mine = true).count { it == 4f }
            assertEquals("$position squares", expected.getValue(position), count)
        }
        // And the square is never on the outer edge: top-end stays round at every position, both sides.
        for (position in BubbleRadii.Position.entries) {
            assertEquals("$position mine top-end", 18f, corners(position, mine = true)[1])
            assertEquals("$position theirs top-start", 18f, corners(position, mine = false)[0])
        }
    }
}
