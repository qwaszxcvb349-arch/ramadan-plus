package com.ramadanplus.ui.extrasb

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * منبه الورد: the plan, the clock time, and today's reading.
 *
 * The plan is checked against the mushaf itself - the shares of a 30-day plan have to add up to
 * 604 pages with no gap and no overlap, or the person either skips pages or reads some twice. The
 * clock is checked at the minute the reminder would otherwise fire for a day that has passed.
 */
class WirdTest {

    @Test
    fun `a thirty day plan covers every page exactly once`() {
        var next = 1
        for (day in 1..WirdPlan.DEFAULT_DAYS) {
            val portion = WirdPlan.portion(day) ?: error("day $day missing")
            assertEquals("day $day must continue where the day before stopped", next, portion.fromPage)
            assertTrue("day $day has pages", portion.pages > 0)
            next = portion.toPage + 1
        }
        assertEquals("the plan ends on the last page of the mushaf", WirdPlan.TOTAL_PAGES + 1, next)
    }

    @Test
    fun `the longest day of a thirty day plan is twenty one pages`() {
        assertEquals(21, WirdPlan.pagesPerDay())
        assertEquals(21, WirdPlan.portion(1)?.pages)
        assertEquals(20, WirdPlan.portion(30)?.pages)
    }

    @Test
    fun `a plan of one page a day is the whole mushaf in 604 days`() {
        assertEquals(1, WirdPlan.pagesPerDay(604))
        assertEquals(604, WirdPlan.portion(604, 604)?.fromPage)
        assertNull("there is no day after the plan", WirdPlan.portion(605, 604))
    }

    @Test
    fun `a plan longer than the mushaf is refused rather than mostly empty`() {
        assertNull(WirdPlan.portion(1, 700))
        assertEquals(0, WirdPlan.pagesPerDay(700))
    }

    @Test
    fun `the day of the plan counts from the day it started`() {
        assertEquals(1, WirdPlan.dayOf(20_000, 20_000))
        assertEquals(5, WirdPlan.dayOf(20_000, 20_004))
        assertEquals("a day before the plan is not day zero of it", 0, WirdPlan.dayOf(20_000, 19_999))
    }

    @Test
    fun `the reminder is later today when the time has not come, and tomorrow when it has`() {
        // 2026-12-11 10:00 in UTC, as milliseconds.
        val now = IsoDates.startOfDayMillis("2026-12-11", 0)!! + 10 * 60 * 60 * 1000L

        val later = WirdClock.nextFire(WirdClock.minuteOfDay(21, 0), now, 0)
        val tomorrow = WirdClock.nextFire(WirdClock.minuteOfDay(9, 0), now, 0)
        val exactly = WirdClock.nextFire(WirdClock.minuteOfDay(10, 0), now, 0)

        assertEquals("nine in the evening is still ahead", now + 11 * 60 * 60 * 1000L, later)
        assertEquals("nine in the morning has passed, so tomorrow", now + 23 * 60 * 60 * 1000L, tomorrow)
        assertEquals("the exact minute counts as passed, never a duplicate today", now + 24 * 60 * 60 * 1000L, exactly)
    }

    @Test
    fun `the clock time is written the way the app writes times`() {
        assertEquals("٩:٠٠ م", WirdClock.labelAr(WirdClock.minuteOfDay(21, 0)))
        assertEquals("٥:٣٠ ص", WirdClock.labelAr(WirdClock.minuteOfDay(5, 30)))
        assertEquals("١٢:٠٥ ص", WirdClock.labelAr(WirdClock.minuteOfDay(0, 5)))
        assertEquals("١٢:٠٥ م", WirdClock.labelAr(WirdClock.minuteOfDay(12, 5)))
    }

    @Test
    fun `today's share and what is left of it come from the plan, not from a counter`() {
        val state = WirdLogic.state(
            enabled = true,
            minuteOfDay = 21 * 60,
            days = 30,
            startDayNumber = 20_000,
            todayDayNumber = 20_002,
            pagesReadToday = 4,
        )

        assertEquals(3, state.dayNumber)
        assertEquals(43, state.portion?.fromPage)
        assertEquals(63, state.portion?.toPage)
        assertEquals(21, state.portion?.pages)
        assertEquals(17, state.pagesLeft)
        assertEquals("قرأت ٤ من ٢١ صفحة.", state.progressAr)
        assertFalse(state.finished)
    }

    @Test
    fun `reading stops at the end of today's share`() {
        val state = WirdLogic.state(
            enabled = true,
            minuteOfDay = 21 * 60,
            days = 30,
            startDayNumber = 20_000,
            todayDayNumber = 20_000,
            pagesReadToday = 0,
        )

        val afterFive = WirdLogic.read(state, 5)
        assertEquals(5, afterFive.pagesRead)
        val afterAll = WirdLogic.read(afterFive, 100)
        assertEquals("never more than the day asks for", 21, afterAll.pagesRead)
        assertTrue(afterAll.finished)
    }

    @Test
    fun `a plan that has run out says so instead of showing day zero`() {
        val state = WirdLogic.state(
            enabled = true,
            minuteOfDay = 21 * 60,
            days = 30,
            startDayNumber = 20_000,
            todayDayNumber = 20_040,
            pagesReadToday = 0,
        )

        assertNull(state.portion)
        assertTrue(state.planOver)
        assertEquals("انتهت الخطة", state.dayAr)
        assertNotNull(state.portionAr)
    }

    @Test
    fun `the notification names today's pages`() {
        val state = WirdLogic.state(
            enabled = true,
            minuteOfDay = 21 * 60,
            days = 30,
            startDayNumber = 20_000,
            todayDayNumber = 20_000,
            pagesReadToday = 0,
        )
        val body = WirdLogic.notificationBodyAr(state)
        assertTrue(body.contains("١"))
        assertTrue(body.contains("٢١"))
    }
}
