package com.ramadanplus.prayer

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.ramadanplus.adhan.AdhanSettings
import com.ramadanplus.adhan.AdhanSettingsStore
import com.ramadanplus.core.prayer.PrayerCalculator
import com.ramadanplus.core.prayer.PrayerName
import com.ramadanplus.core.prayer.PrayerSchedule
import com.ramadanplus.core.prayer.PrayerSettings
import java.util.Calendar
import java.util.TimeZone

/**
 * Puts one alarm in the system for the next prayer, and the receiver puts the following one in when
 * it fires, so the chain keeps itself alive without a background service.
 *
 * Exact alarms need a permission the person grants on Android 12 and up. When it is missing the
 * alarm is still set, inexactly, and the log and the screen both say so: a prayer notification that
 * arrives ten minutes late is worse than one that admits it may.
 */
object AdhanScheduler {

    const val ACTION_ADHAN = "com.ramadanplus.action.ADHAN"
    const val EXTRA_NAME = "prayer_name"
    const val EXTRA_AT = "prayer_at"
    private const val REQUEST_CODE = 4401
    private const val TAG = "RamadanAdhan"

    fun scheduleNext(context: Context, nowMillis: Long = System.currentTimeMillis()) {
        val settings = AdhanSettingsStore(context).load()
        if (!settings.masterEnabled || !settings.notifiesAnyPrayer) {
            cancel(context)
            Log.i(TAG, "adhan is off; no alarm set")
            return
        }
        // No alarm until the person has said where they are. A timetable drawn for the wrong city
        // is a wrong screen; an alarm armed on it is a wrong adhan at Fajr, which is the thing this
        // app exists to get right.
        // One anchor, the same one the timetable and the home card compute from: a saved city and a
        // saved place read separately let the alarm ring at 04:58 while the card said 05:09.
        val anchor = com.ramadanplus.ui.worship.anchorFor(context)
        if (!anchor.settled) {
            cancel(context)
            Log.i(TAG, "no place chosen yet; nothing scheduled")
            return
        }
        val alarm = nextAlarm(context, nowMillis)
        if (alarm == null) {
            Log.w(TAG, "no next prayer could be computed; nothing scheduled")
            return
        }
        set(context, alarm.name, alarm.atMillis)
    }

    /** Used by the device check to exercise the same path with a nearer time. */
    fun scheduleAt(context: Context, name: PrayerName, atMillis: Long) = set(context, name, atMillis)

    fun nextAlarm(
        context: Context,
        nowMillis: Long = System.currentTimeMillis(),
        settings: AdhanSettings = AdhanSettingsStore(context).load(),
    ): AdhanPlanner.Alarm? {
        // The alarm must ring at the minute the screen showed, so it takes the same anchor the
        // screen takes: one city and one place, resolved once, instead of the two store reads that
        // could disagree.
        val anchor = com.ramadanplus.ui.worship.anchorFor(context)
        val city = anchor.city
        val place = anchor.place
        // The same choices the screen is using, or the alarm would ring at an Asr the timetable
        // does not show.
        val prayer = PrayerSettingsStore(context).load()
        val calendar = Calendar.getInstance(TimeZone.getDefault())
        val today = scheduleFor(city, place, calendar, prayer)
        calendar.add(Calendar.DAY_OF_MONTH, 1)
        val tomorrow = scheduleFor(city, place, calendar, prayer)
        return AdhanPlanner.next(today, tomorrow, nowMillis) { settings.notifies(it) }
    }

    fun cancel(context: Context) {
        val manager = context.getSystemService(AlarmManager::class.java)
        manager.cancel(pending(context, PrayerName.FAJR, 0L))
    }

    private fun scheduleFor(
        city: PrayerCity,
        place: PrayerPlace?,
        calendar: Calendar,
        settings: PrayerSettings,
    ): PrayerSchedule = PrayerCalculator.forDate(
        place?.latitude ?: city.latitude,
        place?.longitude ?: city.longitude,
        calendar.get(Calendar.YEAR),
        calendar.get(Calendar.MONTH) + 1,
        calendar.get(Calendar.DAY_OF_MONTH),
        settings,
    )

    private fun set(context: Context, name: PrayerName, atMillis: Long) {
        val manager = context.getSystemService(AlarmManager::class.java)
        val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || manager.canScheduleExactAlarms()
        val intent = pending(context, name, atMillis)
        if (exact) {
            // setAlarmClock, not setExactAndAllowWhileIdle: this is the API for a time the person is
            // waiting for. It survives Doze, it shows the next prayer in the system UI (which for a
            // prayer app is a feature), and an alarm-clock delivery is one of the documented cases
            // where a foreground service may be started from the background - which is what plays
            // the adhan itself. The permission is the same one, SCHEDULE_EXACT_ALARM.
            manager.setAlarmClock(AlarmManager.AlarmClockInfo(atMillis, showIntent(context)), intent)
        } else {
            // No exact-alarm permission: still set, still rings, and may be late. The screen says so.
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, intent)
        }
        Log.i(TAG, "adhan for ${name.name} at $atMillis exact=$exact now=${System.currentTimeMillis()}")
    }

    /** What the system's own alarm UI opens when the person taps the next prayer it shows. */
    private fun showIntent(context: Context): PendingIntent = PendingIntent.getActivity(
        context,
        0,
        Intent(context, com.ramadanplus.MainActivity::class.java)
            .putExtra(com.ramadanplus.MainActivity.EXTRA_OPEN_WORSHIP, true),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun pending(context: Context, name: PrayerName, atMillis: Long): PendingIntent {
        val intent = Intent(context, AdhanReceiver::class.java)
            .setAction(ACTION_ADHAN)
            .putExtra(EXTRA_NAME, name.name)
            .putExtra(EXTRA_AT, atMillis)
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
