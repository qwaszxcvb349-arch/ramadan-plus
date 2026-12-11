package com.ramadanplus.notifications

import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The two rules main named, plus the defaults.
 *
 * A reminder never fires for a time that has already passed today, and a reminder is one schedule
 * per kind - changing a time moves it rather than adding a second one.
 */
class ReminderPlannerTest {

    private val cairo: TimeZone = TimeZone.getTimeZone("Africa/Cairo")
    private val offset = cairo.getOffset(1_800_000_000_000L)

    /** 2026-12-11 12:00 in Cairo, as an epoch millis a test can reason about. */
    private val noon: Long = run {
        val calendar = java.util.Calendar.getInstance(cairo)
        calendar.clear()
        calendar.set(2026, java.util.Calendar.DECEMBER, 11, 12, 0, 0)
        calendar.timeInMillis
    }

    /** Two in the morning: before suhoor, so a reminder for today is still ahead of us. */
    private val earlyMorning: Long = at(2, 0)

    private fun at(hour: Int, minute: Int): Long {
        val calendar = java.util.Calendar.getInstance(cairo)
        calendar.clear()
        calendar.set(2026, java.util.Calendar.DECEMBER, 11, hour, minute, 0)
        return calendar.timeInMillis
    }

    @Test
    fun `the defaults are the ones that ship, and every reminder kind has one`() {
        val suhoor = ReminderDefaults.of(NotificationKind.Suhoor)!!
        assertEquals(ReminderAnchor.Fajr, suhoor.anchor)
        assertEquals(-60, suhoor.offsetMinutes)

        val imsak = ReminderDefaults.of(NotificationKind.Imsak)!!
        assertEquals(-10, imsak.offsetMinutes)

        val iftar = ReminderDefaults.of(NotificationKind.Iftar)!!
        assertEquals(ReminderAnchor.Maghrib, iftar.anchor)
        assertEquals(0, iftar.offsetMinutes)

        val wird = ReminderDefaults.of(NotificationKind.Wird)!!
        assertEquals(ReminderAnchor.Clock, wird.anchor)
        assertEquals(21 * 60, wird.clockMinuteOfDay)

        val fajr = ReminderDefaults.of(NotificationKind.Fajr)!!
        assertEquals(-20, fajr.offsetMinutes)

        listOf(
            NotificationKind.Suhoor,
            NotificationKind.Imsak,
            NotificationKind.Iftar,
            NotificationKind.Adhkar,
            NotificationKind.Wird,
            NotificationKind.Fajr,
            NotificationKind.DailyDeed,
        ).forEach { assertTrue("$it has a schedule", ReminderDefaults.of(it) != null) }
    }

    @Test
    fun `suhoor is an hour before Fajr`() {
        val fajr = at(5, 10)
        val result = ReminderPlanner.next(
            ReminderDefaults.of(NotificationKind.Suhoor)!!,
            anchorMillis = fajr,
            nowMillis = earlyMorning,
            zoneOffsetMillis = offset,
        )

        assertEquals(ReminderPlanner.Result.At(fajr - 60 * 60_000L), result)
    }

    @Test
    fun `a time that has already passed today is not scheduled`() {
        // It is noon; suhoor was at 04:10 this morning.
        val fajr = at(5, 10)
        val result = ReminderPlanner.next(
            ReminderDefaults.of(NotificationKind.Suhoor)!!,
            anchorMillis = fajr,
            nowMillis = noon,
            zoneOffsetMillis = offset,
        )

        assertEquals(ReminderPlanner.Result.AlreadyPassed, result)
    }

    @Test
    fun `the wird fires at its clock time today when that is still ahead`() {
        val result = ReminderPlanner.next(
            ReminderDefaults.of(NotificationKind.Wird)!!,
            anchorMillis = null,
            nowMillis = noon,
            zoneOffsetMillis = offset,
        )

        assertEquals(ReminderPlanner.Result.At(at(21, 0)), result)
    }

    @Test
    fun `the wird at nine in the evening is already passed at ten`() {
        val result = ReminderPlanner.next(
            ReminderDefaults.of(NotificationKind.Wird)!!,
            anchorMillis = null,
            nowMillis = at(22, 0),
            zoneOffsetMillis = offset,
        )

        assertEquals(ReminderPlanner.Result.AlreadyPassed, result)
    }

    @Test
    fun `a changed offset moves the same reminder instead of adding a second one`() {
        val fajr = at(5, 10)
        val standard = ReminderDefaults.of(NotificationKind.Suhoor)!!
        val edited = standard.copy(offsetMinutes = -30)

        assertEquals(
            ReminderPlanner.Result.At(fajr - 60 * 60_000L),
            ReminderPlanner.next(standard, fajr, earlyMorning, offset),
        )
        assertEquals(
            "one kind, one schedule: the edited time replaces the default",
            ReminderPlanner.Result.At(fajr - 30 * 60_000L),
            ReminderPlanner.next(edited, fajr, earlyMorning, offset),
        )
    }

    @Test
    fun `without a prayer time there is no reminder rather than a guess`() {
        val result = ReminderPlanner.next(
            ReminderDefaults.of(NotificationKind.Iftar)!!,
            anchorMillis = null,
            nowMillis = noon,
            zoneOffsetMillis = offset,
        )

        assertEquals(ReminderPlanner.Result.NoAnchor, result)
    }

    @Test
    fun `the evening deed reminder is still ahead at noon and behind at midnight`() {
        val deed = ReminderDefaults.of(NotificationKind.DailyDeed)!!

        assertEquals(ReminderPlanner.Result.At(at(19, 0)), ReminderPlanner.next(deed, null, noon, offset))
        assertEquals(ReminderPlanner.Result.AlreadyPassed, ReminderPlanner.next(deed, null, at(23, 30), offset))
    }
}
