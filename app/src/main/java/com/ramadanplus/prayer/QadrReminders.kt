package com.ramadanplus.prayer

import android.content.Context
import android.util.Log
import com.ramadanplus.notifications.AndroidNotificationPrefs
import com.ramadanplus.notifications.NotificationKind
import com.ramadanplus.notifications.NotificationSettingsStore
import com.ramadanplus.notifications.ReminderScheduler
import com.ramadanplus.ui.calendar.RamadanNights
import com.ramadanplus.ui.worship.HijriCalendar
import com.ramadanplus.ui.worship.HijriDate
import java.util.Calendar
import java.util.TimeZone

/**
 * The reminder for the odd nights of the last ten.
 *
 * It cannot use the daily planner: the planner answers "when is this reminder today or tomorrow",
 * and these nights are five (or six) specific dates a year, not a daily habit. So this walks the
 * calendar forward to the next odd night, and puts one alarm on it, half an hour after that night's
 * Maghrib, which is when the night has begun and the person is awake for it.
 *
 * When there is no odd night ahead - the last ten are over, or it is not Ramadan - the alarm is
 * taken away rather than left on an old date.
 */
object QadrReminders {

    private const val TAG = "RamadanReminders"

    /** How far ahead to look: a full Hijri year is about 354 days, but the next Ramadan is nearer. */
    const val LOOKAHEAD_DAYS = 400

    /** Half an hour after Maghrib: the night has begun and the person is awake for it. */
    const val AFTER_MAGHRIB_MINUTES = 30

    fun scheduleAll(context: Context, nowMillis: Long = System.currentTimeMillis()) {
        val switches = NotificationSettingsStore(AndroidNotificationPrefs(context))
        if (!switches.isOn(NotificationKind.Qadr)) {
            ReminderScheduler.cancel(context, NotificationKind.Qadr)
            Log.i(TAG, "qadr reminder is off; no alarm")
            return
        }
        val zone = TimeZone.getDefault()
        val cityStore = PrayerCityStore(context)
        val city = cityStore.city()
        val place = cityStore.place()
        val prayer = PrayerSettingsStore(context).load()

        val offset = QadrNights.nextOddNightOffset(
            today = HijriCalendar.of(nowMillis, zone) ?: return,
            dayOffsetToDate = { days -> HijriCalendar.of(nowMillis + days * 86_400_000L, zone) },
        )
        if (offset == null) {
            ReminderScheduler.cancel(context, NotificationKind.Qadr)
            Log.i(TAG, "no odd night ahead; no qadr alarm")
            return
        }
        val maghrib = PrayerDay.scheduleFor(city, nowMillis, offset, prayer, place).maghrib
        var at = maghrib + AFTER_MAGHRIB_MINUTES * 60_000L
        // A reminder for a moment that has already gone today would fire at once: take the next odd
        // night after it instead. This only matters on the night itself, late in the evening.
        if (at <= nowMillis) {
            val later = QadrNights.nextOddNightOffset(
                today = HijriCalendar.of(nowMillis + 86_400_000L, zone) ?: return,
                dayOffsetToDate = { days -> HijriCalendar.of(nowMillis + (days + 1) * 86_400_000L, zone) },
            ) ?: run {
                ReminderScheduler.cancel(context, NotificationKind.Qadr)
                return
            }
            at = PrayerDay.scheduleFor(city, nowMillis, later + 1, prayer, place).maghrib +
                AFTER_MAGHRIB_MINUTES * 60_000L
        }
        ReminderScheduler.scheduleAt(context, NotificationKind.Qadr, at)
        Log.i(TAG, "qadr reminder at $at (in ${(at - nowMillis) / 86_400_000.0} days)")
    }
}

/** Which day ahead is the next odd night, decided without Android so it can be tested. */
object QadrNights {

    /**
     * The number of days from [today] to the next odd night of the last ten, or null when there is
     * none within [QadrReminders.LOOKAHEAD_DAYS]. Zero means tonight is one.
     *
     * [dayOffsetToDate] answers null for a date outside the calendar's own table, which is why the
     * scan stops instead of guessing.
     */
    fun nextOddNightOffset(
        today: HijriDate,
        dayOffsetToDate: (Int) -> HijriDate?,
        lookaheadDays: Int = QadrReminders.LOOKAHEAD_DAYS,
    ): Int? {
        if (RamadanNights.isOddNight(today)) return 0
        for (days in 1..lookaheadDays) {
            val date = dayOffsetToDate(days) ?: return null
            if (RamadanNights.isOddNight(date)) return days
        }
        return null
    }
}
