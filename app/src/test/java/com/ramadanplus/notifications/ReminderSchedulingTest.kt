package com.ramadanplus.notifications

import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The decision behind the alarms: what gets set, what gets taken away.
 *
 * The three cases that would annoy a person are here: a switch that is off leaving an alarm behind,
 * a reminder for a time that already passed, and a reminder placed against a prayer time the phone
 * does not have yet.
 */
class ReminderSchedulingTest {

    private val cairo: TimeZone = TimeZone.getTimeZone("Africa/Cairo")

    private fun at(hour: Int, minute: Int): Long {
        val calendar = java.util.Calendar.getInstance(cairo)
        calendar.clear()
        calendar.set(2026, java.util.Calendar.DECEMBER, 11, hour, minute, 0)
        return calendar.timeInMillis
    }

    private val offset = cairo.getOffset(at(12, 0))
    private val DAY = 86_400_000L
    private val allOn = NotificationKind.entries.associateWith { true }
    private val earlyMorning = at(2, 0)

    private val anchors = mapOf(
        ReminderAnchor.Fajr to at(5, 10),
        ReminderAnchor.Maghrib to at(17, 5),
        ReminderAnchor.Asr to at(14, 30),
        ReminderAnchor.Clock to null,
    )

    @Test
    fun `a switch that is off means no alarm for that kind, and only that kind`() {
        val settings = allOn + (NotificationKind.Suhoor to false)

        val plan = ReminderScheduling.plan(
            settings = settings,
            schedules = ReminderDefaults.all,
            anchors = anchors,
            nowMillis = earlyMorning,
            zoneOffsetMillis = offset,
        )

        val suhoor = plan.first { it.kind == NotificationKind.Suhoor }
        assertNull("off means no alarm", suhoor.fireAtMillis)
        assertEquals(
            "the iftar reminder is untouched",
            at(17, 5),
            plan.first { it.kind == NotificationKind.Iftar }.fireAtMillis,
        )
    }

    @Test
    fun `a reminder whose time passed today is not set at all`() {
        val plan = ReminderScheduling.plan(
            settings = allOn,
            schedules = ReminderDefaults.all,
            anchors = anchors,
            nowMillis = at(12, 0),
            zoneOffsetMillis = offset,
        )

        // The adhkar reminder sits half an hour after Fajr, and the Fajr reminder twenty minutes
        // before it: at midday both have gone, and neither may ring for a moment that has passed.
        assertNull("the adhkar reminder was at 05:40", plan.first { it.kind == NotificationKind.Adhkar }.fireAtMillis)
        assertNull("the Fajr reminder was at 04:50", plan.first { it.kind == NotificationKind.Fajr }.fireAtMillis)
        assertEquals(
            "iftar is still ahead at midday",
            at(17, 5),
            plan.first { it.kind == NotificationKind.Iftar }.fireAtMillis,
        )
    }

    @Test
    fun `the three meal reminders come back tomorrow instead of disappearing`() {
        val plan = ReminderScheduling.plan(
            settings = allOn,
            schedules = ReminderDefaults.all,
            anchors = anchors,
            nowMillis = at(12, 0),
            zoneOffsetMillis = offset,
            // Tomorrow's own times, a minute later than today's: the answer must be tomorrow's, not
            // today's plus twenty-four hours.
            tomorrowAnchors = mapOf(
                ReminderAnchor.Fajr to at(5, 10) + DAY,
                ReminderAnchor.Maghrib to at(17, 5) + DAY,
            ),
        )

        assertEquals(
            "tomorrow's suhoor, not nothing",
            at(4, 10) + DAY,
            plan.first { it.kind == NotificationKind.Suhoor }.fireAtMillis,
        )
        assertEquals(
            at(5, 0) + DAY,
            plan.first { it.kind == NotificationKind.Imsak }.fireAtMillis,
        )
    }

    @Test
    fun `without tomorrow's times a meal reminder still lands a day later`() {
        val plan = ReminderScheduling.plan(
            settings = allOn,
            schedules = ReminderDefaults.all,
            anchors = anchors,
            nowMillis = at(21, 0),
            zoneOffsetMillis = offset,
        )

        assertEquals(
            "today's iftar plus a day",
            at(17, 5) + DAY,
            plan.first { it.kind == NotificationKind.Iftar }.fireAtMillis,
        )
    }

    @Test
    fun `a kind outside the meal three keeps the strict rule`() {
        val plan = ReminderScheduling.plan(
            settings = allOn,
            schedules = listOf(ReminderSchedule(NotificationKind.Wird, ReminderAnchor.Clock, clockMinuteOfDay = 21 * 60)),
            anchors = anchors,
            nowMillis = at(22, 0),
            zoneOffsetMillis = offset,
        )

        assertNull("the wird does not roll to tomorrow", plan.single().fireAtMillis)
    }

    @Test
    fun `without a prayer time the prayer-relative reminders are not placed at a guess`() {
        val plan = ReminderScheduling.plan(
            settings = allOn,
            schedules = ReminderDefaults.all,
            anchors = mapOf(ReminderAnchor.Fajr to null, ReminderAnchor.Maghrib to null),
            nowMillis = earlyMorning,
            zoneOffsetMillis = offset,
        )

        assertNull(plan.first { it.kind == NotificationKind.Suhoor }.fireAtMillis)
        assertNull(plan.first { it.kind == NotificationKind.Iftar }.fireAtMillis)
        assertEquals(
            "the clock-based wird does not need a prayer time",
            at(21, 0),
            plan.first { it.kind == NotificationKind.Wird }.fireAtMillis,
        )
    }

    @Test
    fun `a kind this app cannot deliver never gets an alarm`() {
        val plan = ReminderScheduling.plan(
            settings = allOn,
            schedules = listOf(
                ReminderSchedule(NotificationKind.Gifts, ReminderAnchor.Clock, clockMinuteOfDay = 20 * 60),
            ),
            anchors = anchors,
            nowMillis = earlyMorning,
            zoneOffsetMillis = offset,
        )

        assertNull(plan.single().fireAtMillis)
    }

    @Test
    fun `applying a plan schedules the ones with a time and cancels the ones without`() {
        val scheduled = mutableMapOf<NotificationKind, Long>()
        val cancelled = mutableListOf<NotificationKind>()

        ReminderScheduling.apply(
            plan = listOf(
                PlannedReminder(NotificationKind.Iftar, at(17, 5)),
                PlannedReminder(NotificationKind.Suhoor, null),
            ),
            schedule = { kind, at -> scheduled[kind] = at },
            cancel = { kind -> cancelled += kind },
        )

        assertEquals(mapOf(NotificationKind.Iftar to at(17, 5)), scheduled)
        assertEquals(listOf(NotificationKind.Suhoor), cancelled)
    }

    @Test
    fun `every default kind gets exactly one decision`() {
        val plan = ReminderScheduling.plan(
            settings = allOn,
            schedules = ReminderDefaults.all,
            anchors = anchors,
            nowMillis = earlyMorning,
            zoneOffsetMillis = offset,
        )

        assertEquals(ReminderDefaults.all.size, plan.size)
        assertEquals(ReminderDefaults.all.map { it.kind }.toSet(), plan.map { it.kind }.toSet())
        assertTrue("nothing is scheduled twice", plan.groupBy { it.kind }.all { it.value.size == 1 })
    }
}
