package com.ramadanplus.ui.adhkar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.GregorianCalendar

/**
 * The counter rules. These are the rules a reader feels immediately if they are wrong: a count that
 * goes past the number the book prints, a morning tap showing up in the evening, or yesterday's
 * finished session greeting them as already done today.
 */
class AdhkarProgressTest {

    private fun dhikr(
        id: String,
        repeat: Int,
        times: Set<AdhkarTime> = setOf(AdhkarTime.MORNING, AdhkarTime.EVENING),
        text: String = "ذكر $id",
    ) = Dhikr(
        order = id.hashCode() and 0xFF,
        id = id,
        times = times,
        repeat = repeat,
        title = id,
        reference = "مسلم ١",
        note = "",
        printedRepeat = "",
        sourcePage = 54,
        text = text,
        eveningText = null,
        eveningQuote = "",
    )

    private val a = dhikr("a", 3)
    private val b = dhikr("b", 2)
    private val eveningOnly = dhikr("c", 1, times = setOf(AdhkarTime.EVENING))
    private val items = listOf(a, b, eveningOnly)

    private val start = AdhkarProgress("2026-12-11")

    @Test
    fun `a tap counts once and stops at the printed number`() {
        var progress = start
        repeat(5) { progress = progress.tap(AdhkarTime.MORNING, a) }

        assertEquals("three taps is the whole dhikr, extra taps are mis-taps", 3, progress.countOf(AdhkarTime.MORNING, a))
        assertTrue(progress.isDone(AdhkarTime.MORNING, a))
        assertEquals(progress, progress.tap(AdhkarTime.MORNING, a))
    }

    @Test
    fun `the two sessions keep separate counts for the same dhikr`() {
        var progress = start.tap(AdhkarTime.MORNING, a).tap(AdhkarTime.MORNING, a)
        progress = progress.tap(AdhkarTime.EVENING, a)

        assertEquals(2, progress.countOf(AdhkarTime.MORNING, a))
        assertEquals(1, progress.countOf(AdhkarTime.EVENING, a))
    }

    @Test
    fun `a session is complete only when every dhikr in it is`() {
        var progress = start
        repeat(3) { progress = progress.tap(AdhkarTime.MORNING, a) }
        assertFalse("b is untouched", progress.isSessionComplete(AdhkarTime.MORNING, items))
        assertEquals(1, progress.doneCount(AdhkarTime.MORNING, items))

        repeat(2) { progress = progress.tap(AdhkarTime.MORNING, b) }
        assertTrue("morning is done", progress.isSessionComplete(AdhkarTime.MORNING, items))
        assertFalse("the evening session has not been started", progress.isSessionComplete(AdhkarTime.EVENING, items))

        // The evening session holds the same two dhikr plus the evening-only one, so finishing it
        // means saying all three in the evening, whatever was said in the morning.
        repeat(3) { progress = progress.tap(AdhkarTime.EVENING, a) }
        repeat(2) { progress = progress.tap(AdhkarTime.EVENING, b) }
        assertFalse("one evening dhikr is still untouched", progress.isSessionComplete(AdhkarTime.EVENING, items))
        progress = progress.tap(AdhkarTime.EVENING, eveningOnly)
        assertTrue(progress.isSessionComplete(AdhkarTime.EVENING, items))
    }

    @Test
    fun `progress totals count every tap of the session`() {
        var progress = start.tap(AdhkarTime.MORNING, a).tap(AdhkarTime.MORNING, a).tap(AdhkarTime.MORNING, b)

        assertEquals(3, progress.tapCount(AdhkarTime.MORNING, items))
        assertEquals(5, progress.totalTaps(AdhkarTime.MORNING, items))
        assertEquals("nothing was tapped in the evening", 0, progress.tapCount(AdhkarTime.EVENING, items))
        assertEquals(6, progress.totalTaps(AdhkarTime.EVENING, items))
    }

    @Test
    fun `resetting one dhikr leaves the rest of the session alone`() {
        var progress = start
        repeat(3) { progress = progress.tap(AdhkarTime.MORNING, a) }
        repeat(2) { progress = progress.tap(AdhkarTime.MORNING, b) }

        progress = progress.resetItem(AdhkarTime.MORNING, a)

        assertEquals(0, progress.countOf(AdhkarTime.MORNING, a))
        assertEquals(2, progress.countOf(AdhkarTime.MORNING, b))
        assertFalse(progress.isSessionComplete(AdhkarTime.MORNING, items))
    }

    @Test
    fun `resetting a session clears that session and only that session`() {
        var progress = start
        repeat(3) { progress = progress.tap(AdhkarTime.MORNING, a) }
        repeat(2) { progress = progress.tap(AdhkarTime.MORNING, b) }
        repeat(3) { progress = progress.tap(AdhkarTime.EVENING, a) }

        progress = progress.resetSession(AdhkarTime.MORNING, items)

        assertEquals(0, progress.countOf(AdhkarTime.MORNING, a))
        assertEquals(0, progress.countOf(AdhkarTime.MORNING, b))
        assertEquals(3, progress.countOf(AdhkarTime.EVENING, a))
    }

    @Test
    fun `yesterday's counts do not carry into today`() {
        val yesterday = AdhkarProgress("2026-12-10", mapOf("morning:a" to 3, "evening:a" to 1))

        val today = AdhkarProgress.forDay("2026-12-11", yesterday)

        assertEquals("2026-12-11", today.dateKey)
        assertTrue("a new day starts with nothing done", today.counts.isEmpty())
        assertFalse(today.isSessionComplete(AdhkarTime.MORNING, items))
    }

    @Test
    fun `the same day keeps its counts`() {
        val stored = AdhkarProgress("2026-12-11", mapOf("morning:a" to 2))

        assertSame(stored, AdhkarProgress.forDay("2026-12-11", stored))
    }

    @Test
    fun `the day key is the local date, zero padded`() {
        val calendar = GregorianCalendar(2026, Calendar.JANUARY, 5)

        assertEquals("2026-01-05", AdhkarProgress.dayKey(calendar))
    }

    @Test
    fun `the default session follows the hour`() {
        assertEquals(AdhkarTime.MORNING, AdhkarTime.forHour(4))
        assertEquals(AdhkarTime.MORNING, AdhkarTime.forHour(11))
        assertEquals(AdhkarTime.EVENING, AdhkarTime.forHour(12))
        assertEquals(AdhkarTime.EVENING, AdhkarTime.forHour(23))
        assertEquals(AdhkarTime.EVENING, AdhkarTime.forHour(3))
    }

    @Test
    fun `the evening wording is used in the evening only`() {
        val withEvening = a.copy(eveningText = "ذكر المساء")

        assertEquals("ذكر a", withEvening.textFor(AdhkarTime.MORNING))
        assertEquals("ذكر المساء", withEvening.textFor(AdhkarTime.EVENING))
        assertEquals("ذكر a", a.textFor(AdhkarTime.EVENING))
    }
}
