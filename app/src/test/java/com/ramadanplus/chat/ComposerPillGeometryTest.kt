package com.ramadanplus.chat

import com.ramadanplus.ui.chat.ComposerPillGeometry
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * §1.5's pill, checked against the table's own numbers.
 *
 * The values are the spec's: 48dp at one line, 136dp at five, radius 24 then 20. They are written
 * out here as constants rather than read from the code under test, because a test that asks the code
 * what it does cannot tell whether the table changed.
 */
class ComposerPillGeometryTest {

    @Test
    fun oneLineIsTheTablesHeightAndRadius() {
        assertEquals(48f, ComposerPillGeometry.height(1).value)
        assertEquals(24f, ComposerPillGeometry.radius(1).value)
    }

    @Test
    fun fiveLinesAreTheTablesTopHeightAndTheTighterRadius() {
        assertEquals(136f, ComposerPillGeometry.height(ComposerPillGeometry.MAX_LINES).value)
        assertEquals(20f, ComposerPillGeometry.radius(2).value)
        assertEquals(20f, ComposerPillGeometry.radius(ComposerPillGeometry.MAX_LINES).value)
    }

    @Test
    fun theHeightGrowsByTheSameStepEveryLineAndNeverOvershoots() {
        val heights = (1..ComposerPillGeometry.MAX_LINES).map { ComposerPillGeometry.height(it).value }
        assertEquals(listOf(48f, 70f, 92f, 114f, 136f), heights)
        // Past the last line the field scrolls instead of growing, so the height stops moving.
        assertEquals(136f, ComposerPillGeometry.height(6).value)
        assertEquals(136f, ComposerPillGeometry.height(20).value)
    }

    @Test
    fun aDraftThatHasNotBeenTypedYetIsOneLine() {
        assertEquals(1, ComposerPillGeometry.lineCount(""))
        assertEquals(1, ComposerPillGeometry.lineCount("مرحبا"))
    }

    @Test
    fun lineBreaksCountAndPastFiveTheyStopCounting() {
        assertEquals(2, ComposerPillGeometry.lineCount("أول\nتاني"))
        assertEquals(5, ComposerPillGeometry.lineCount("1\n2\n3\n4\n5"))
        assertEquals(5, ComposerPillGeometry.lineCount("1\n2\n3\n4\n5\n6\n7"))
    }
}
