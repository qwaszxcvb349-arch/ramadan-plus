package com.ramadanplus.prayer

import android.content.Context
import android.util.Log
import com.ramadanplus.core.prayer.PrayerSchedule
import com.ramadanplus.notifications.AndroidNotificationPrefs
import com.ramadanplus.notifications.MealReminderPlan
import com.ramadanplus.notifications.NotificationKind
import com.ramadanplus.notifications.NotificationSettingsStore
import com.ramadanplus.notifications.ReminderAnchor
import com.ramadanplus.notifications.ReminderDefaults
import com.ramadanplus.notifications.ReminderSchedule
import com.ramadanplus.notifications.ReminderScheduling
import com.ramadanplus.notifications.ReminderScheduler
import java.util.TimeZone

/**
 * The reminders that are not meals: the adhkar, the wird, the fajr reminder and the daily deed.
 *
 * These four had defaults, a planner and a receiver, and nothing ever set their alarms, so a switch
 * turned on for any of them turned nothing on. [MealReminders] owns the three meal kinds because
 * their times are the person's own and they roll to tomorrow; this owns the rest, and the two never
 * touch the same kind.
 *
 * Called from the same four places [MealReminders] is: the app starting, the phone restarting, a
 * switch or a time changing on the screen, and a reminder arriving.
 */
object Reminders {

    private const val TAG = "RamadanReminders"

    /** The kinds this schedules: everything with a default except the meals and the adhan itself. */
    val KINDS: List<NotificationKind> = ReminderDefaults.all
        .map { it.kind }
        .filter { it !in MealReminderPlan.KINDS && it != NotificationKind.Prayer }

    fun scheduleAll(context: Context, nowMillis: Long = System.currentTimeMillis()) {
        val switches = NotificationSettingsStore(AndroidNotificationPrefs(context))
        val cityStore = PrayerCityStore(context)
        val city = cityStore.city()
        val place = cityStore.place()
        val prayer = PrayerSettingsStore(context).load()
        val today: PrayerSchedule = PrayerDay.scheduleFor(city, nowMillis, 0, prayer, place)
        val tomorrow: PrayerSchedule = PrayerDay.scheduleFor(city, nowMillis, 1, prayer, place)

        val schedules: List<ReminderSchedule> = KINDS.mapNotNull { ReminderDefaults.of(it) }
        val settings = KINDS.associateWith { switches.isOn(it) }
        val anchors = mapOf(
            ReminderAnchor.Fajr to today.fajr,
            ReminderAnchor.Maghrib to today.maghrib,
        )
        val tomorrowAnchors = mapOf(
            ReminderAnchor.Fajr to tomorrow.fajr,
            ReminderAnchor.Maghrib to tomorrow.maghrib,
        )
        val plan = ReminderScheduling.plan(
            settings = settings,
            schedules = schedules,
            anchors = anchors,
            nowMillis = nowMillis,
            zoneOffsetMillis = TimeZone.getDefault().getOffset(nowMillis),
            // Every one of these is a daily reminder, so a time that has already passed today means
            // tomorrow's, not "never again": a person who opens the app at noon must still be
            // reminded at Fajr tomorrow, and one who sets the wird at 21:00 must get it tonight.
            rollForward = KINDS.toSet(),
            tomorrowAnchors = tomorrowAnchors,
        )
        plan.forEach { planned ->
            val at = planned.fireAtMillis
            if (at == null) {
                ReminderScheduler.cancel(context, planned.kind)
            } else {
                ReminderScheduler.scheduleAt(context, planned.kind, at)
            }
        }
        Log.i(TAG, "reminders: " + plan.joinToString { "${it.kind.key}@${it.fireAtMillis}" })
    }
}
