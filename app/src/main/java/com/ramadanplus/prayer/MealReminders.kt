package com.ramadanplus.prayer

import android.content.Context
import android.util.Log
import com.ramadanplus.core.prayer.PrayerSchedule
import com.ramadanplus.notifications.AndroidMealReminderPrefs
import com.ramadanplus.notifications.AndroidNotificationPrefs
import com.ramadanplus.notifications.MealReminderPlan
import com.ramadanplus.notifications.MealReminderSettingsStore
import com.ramadanplus.notifications.ReminderAnchor
import com.ramadanplus.notifications.ReminderScheduling
import com.ramadanplus.notifications.MealTimes
import com.ramadanplus.notifications.NotificationSettingsStore
import com.ramadanplus.notifications.ReminderScheduler
import java.util.TimeZone

/**
 * Puts the suhoor, imsak and iftar alarms in the system, from the switches and the times on the
 * prayer screen.
 *
 * This is the piece that was missing: the plan, the alarm and the receiver all existed and were
 * tested, but nothing ever called them, so a switch for suhoor turned nothing on. It is called from
 * four places and no more - the app starting, the phone restarting, a change on the screen, and a
 * reminder arriving (which puts tomorrow's in place) - because those are the only four moments when
 * the answer can have changed.
 *
 * A reminder that is switched off has its alarm taken away rather than left behind: an alarm set
 * before the switch was flipped would still ring, and a notification for something the person turned
 * off is worse than a missing one.
 */
object MealReminders {

    private const val TAG = "RamadanReminders"

    fun scheduleAll(context: Context, nowMillis: Long = System.currentTimeMillis()) {
        val switches = NotificationSettingsStore(AndroidNotificationPrefs(context))
        val times: MealTimes = MealReminderSettingsStore(AndroidMealReminderPrefs(context)).load()
        val city = PrayerCityStore(context).city()
        val prayer = PrayerSettingsStore(context).load()
        val today: PrayerSchedule = PrayerDay.scheduleFor(city, nowMillis, 0, prayer, PrayerCityStore(context).place())
        val tomorrow: PrayerSchedule = PrayerDay.scheduleFor(city, nowMillis, 1, prayer, PrayerCityStore(context).place())
        val zoneOffset = TimeZone.getDefault().getOffset(nowMillis)

        // One planner for every reminder in the app: it decides, this only carries the answer to
        // the alarm manager. The three meal kinds are the ones it rolls to tomorrow.
        val schedules = MealReminderPlan.KINDS.mapNotNull { MealReminderPlan.scheduleFor(it, times) }
        val settings = MealReminderPlan.KINDS.associateWith { switches.isOn(it) }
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
            zoneOffsetMillis = zoneOffset,
            tomorrowAnchors = tomorrowAnchors,
        )
        ReminderScheduling.apply(
            plan = plan,
            schedule = { kind, at -> ReminderScheduler.scheduleAt(context, kind, at) },
            cancel = { kind ->
                ReminderScheduler.cancel(context, kind)
                Log.i(TAG, "${kind.key} is off or cannot be placed; no alarm")
            },
        )
    }
}
