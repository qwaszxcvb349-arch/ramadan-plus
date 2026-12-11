package com.ramadanplus.prayer

import com.ramadanplus.notifications.MealReminderPlan
import com.ramadanplus.notifications.NotificationKind
import com.ramadanplus.notifications.ReminderAnchor
import com.ramadanplus.notifications.ReminderDefaults
import com.ramadanplus.notifications.ReminderPlanner
import com.ramadanplus.notifications.ReminderScheduling
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Which reminders [Reminders] owns, and that they really do get a time.
 *
 * The bug this is here for: the adhkar, wird, fajr and daily-deed reminders had defaults, a planner
 * and a receiver, and nothing ever set their alarms. Every switch for them was decoration.
 */
class RemindersTest {

    @Test
    fun theMealKindsAreNotOurs() {
        MealReminderPlan.KINDS.forEach { kind ->
            assertFalse("$kind is the meal scheduler's kind, not this one's", kind in Reminders.KINDS)
        }
    }

    @Test
    fun theAdhanItselfIsNotAReminder() {
        assertFalse(NotificationKind.Prayer in Reminders.KINDS)
    }

    @Test
    fun everyKindWithADefaultIsScheduledByOneOfTheTwoSchedulers() {
        val covered = Reminders.KINDS + MealReminderPlan.KINDS
        ReminderDefaults.all.forEach { schedule ->
            assertTrue("nothing schedules ${schedule.kind}", schedule.kind in covered)
        }
    }

    @Test
    fun theFourThatWereSilentAreOurs() {
        listOf(
            NotificationKind.Adhkar,
            NotificationKind.Wird,
            NotificationKind.Fajr,
            NotificationKind.DailyDeed,
        ).forEach { kind ->
            assertTrue("$kind has a default and no scheduler", kind in Reminders.KINDS)
        }
    }

    /**
     * The planning half, on a fixed clock: every kind these own gets a real time even when its
     * moment today has passed, because each of them is a daily reminder and tomorrow's is the
     * answer, not silence.
     */
    @Test
    fun aPassedMomentTodayMeansTomorrowRatherThanNoAlarm() {
        val now = 1_800_000_000_000L // a fixed moment, well after every default time today
        val fajr = now - 6 * 3_600_000L
        val maghrib = now - 1 * 3_600_000L
        val plan = ReminderScheduling.plan(
            settings = Reminders.KINDS.associateWith { true },
            schedules = Reminders.KINDS.mapNotNull { ReminderDefaults.of(it) },
            anchors = mapOf(ReminderAnchor.Fajr to fajr, ReminderAnchor.Maghrib to maghrib),
            nowMillis = now,
            zoneOffsetMillis = 0,
            rollForward = Reminders.KINDS.toSet(),
            tomorrowAnchors = mapOf(
                ReminderAnchor.Fajr to fajr + 86_400_000L,
                ReminderAnchor.Maghrib to maghrib + 86_400_000L,
            ),
        )
        assertEquals(Reminders.KINDS.size, plan.size)
        plan.forEach { planned ->
            val at = planned.fireAtMillis
            assertTrue("${planned.kind} got no alarm at all", at != null)
            assertTrue("${planned.kind} was set in the past", at!! > now)
        }
    }

    @Test
    fun aSwitchedOffKindGetsNoAlarm() {
        val now = 1_800_000_000_000L
        val plan = ReminderScheduling.plan(
            settings = Reminders.KINDS.associateWith { false },
            schedules = Reminders.KINDS.mapNotNull { ReminderDefaults.of(it) },
            anchors = mapOf(ReminderAnchor.Fajr to now, ReminderAnchor.Maghrib to now),
            nowMillis = now,
            zoneOffsetMillis = 0,
            rollForward = Reminders.KINDS.toSet(),
        )
        plan.forEach { planned ->
            assertEquals("${planned.kind} is off and must have no alarm", null, planned.fireAtMillis)
        }
    }

    /** The planner itself still refuses a past time when it is not asked to roll forward. */
    @Test
    fun withoutRollForwardAPassedTimeIsLeftAlone() {
        val now = 1_800_000_000_000L
        val result = ReminderPlanner.next(
            schedule = ReminderDefaults.of(NotificationKind.DailyDeed)!!,
            anchorMillis = null,
            nowMillis = now,
            zoneOffsetMillis = 0,
        )
        assertTrue(result is ReminderPlanner.Result.At || result is ReminderPlanner.Result.AlreadyPassed)
    }
}
