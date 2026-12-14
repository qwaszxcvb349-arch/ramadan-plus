package com.ramadanplus.chat

import com.ramadanplus.ui.chat.VoicePlayback
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * §1.4's voice row, checked as numbers.
 *
 * The three things that can go wrong silently: the played fraction landing one bar off at the end, a
 * speed pill that cycles past ٢× and never comes back, and a label that renders as Latin digits in an
 * RTL row. Each is a case here.
 */
class VoicePlaybackTest {

    @Test
    fun theSpeedsCycleOneThenOneAndAHalfThenTwoAndBack() {
        assertEquals(1.5f, VoicePlayback.next(1f), 0.001f)
        assertEquals(2f, VoicePlayback.next(1.5f), 0.001f)
        assertEquals(1f, VoicePlayback.next(2f), 0.001f)
    }

    @Test
    fun anUnknownSpeedStartsTheCycleAtOneRatherThanSticking() {
        assertEquals(1.5f, VoicePlayback.next(0.75f), 0.001f)
    }

    @Test
    fun theLabelUsesArabicDigitsAndTheArabicDecimalSeparator() {
        assertEquals("١×", VoicePlayback.speedLabel(1f))
        assertEquals("١٫٥×", VoicePlayback.speedLabel(1.5f))
        assertEquals("٢×", VoicePlayback.speedLabel(2f))
        assertTrue("a Latin dot in the label would be reordered by bidi", !VoicePlayback.speedLabel(1.5f).contains('.'))
    }

    @Test
    fun thePlayedBarsAreTheFractionOfTheTrackAndNeverPastItsEnd() {
        assertEquals(0, VoicePlayback.playedBars(0f, 36))
        assertEquals(18, VoicePlayback.playedBars(0.5f, 36))
        assertEquals(36, VoicePlayback.playedBars(1f, 36))
        assertEquals(36, VoicePlayback.playedBars(1.4f, 36))
        assertEquals(0, VoicePlayback.playedBars(-0.2f, 36))
        assertEquals(0, VoicePlayback.playedBars(0.5f, 0))
    }

    @Test
    fun theHeadIsDrawnOnlyOncePlaybackHasStarted() {
        assertNull(VoicePlayback.headOffset(0f, 156f))
        assertEquals(78f, VoicePlayback.headOffset(0.5f, 156f)!!, 0.01f)
        assertEquals(156f, VoicePlayback.headOffset(1f, 156f)!!, 0.01f)
        assertEquals(156f, VoicePlayback.headOffset(3f, 156f)!!, 0.01f)
    }

    @Test
    fun thePlayedAndUnplayedColoursAreNotTheSameInEitherMode() {
        assertTrue(VoicePlayback.playedColor(night = false) != VoicePlayback.unplayedColor(night = false))
        assertTrue(VoicePlayback.playedColor(night = true) != VoicePlayback.unplayedColor(night = true))
    }
}
