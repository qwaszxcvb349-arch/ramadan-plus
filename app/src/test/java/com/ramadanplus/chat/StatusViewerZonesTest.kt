package com.ramadanplus.chat

import com.ramadanplus.ui.statuses.StatusViewerZones
import com.ramadanplus.ui.statuses.StatusViewerZones.Action
import com.ramadanplus.ui.statuses.StatusViewerZones.Side
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * §3.2's tap zones: right is next, left is previous, in both languages.
 *
 * The spec fixes the sides rather than mirroring them, so the failure this guards against is a viewer
 * that reverses in Arabic - which is easy to introduce by "fixing" the row for RTL and hard to notice
 * until a thumb goes the wrong way.
 */
class StatusViewerZonesTest {

    @Test
    fun theRightHalfIsNextAndTheLeftHalfIsPrevious() {
        assertEquals(Action.NEXT, StatusViewerZones.action(StatusViewerZones.side(900f, 1000f)))
        assertEquals(Action.PREVIOUS, StatusViewerZones.action(StatusViewerZones.side(100f, 1000f)))
    }

    @Test
    fun theMiddleCountsAsTheForwardHalf() {
        assertEquals(Side.RIGHT, StatusViewerZones.side(500f, 1000f))
        assertEquals(Side.LEFT, StatusViewerZones.side(499f, 1000f))
    }

    @Test
    fun aZeroWidthViewerStillAnswersWithoutDividingByZero() {
        assertEquals(Side.LEFT, StatusViewerZones.side(10f, 0f))
    }
}
