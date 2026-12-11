package com.ramadanplus.ui.extrasb

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.ramadanplus.MainActivity
import java.util.TimeZone

/**
 * The wird on the phone: where the plan is kept, the alarm that reminds of it, and the
 * notification that arrives.
 *
 * Three things are deliberate here.
 *
 * - The alarm is the system's alarm clock (`setAlarmClock`), the same call the adhan and the other
 *   reminders use, so the reminder is not held back by Doze and shows in the phone's own clock app.
 * - One request code, so changing the time replaces the alarm instead of adding a second one.
 * - The receiver re-arms the next day before it posts. A one-shot alarm that forgets to schedule
 *   tomorrow is a reminder that works once, which is worse than none because it is silent about
 *   having stopped.
 *
 * What it cannot do is survive a reboot by itself: `WirdBootReceiver` re-arms the alarm when the
 * phone starts, and the manifest declares it.
 */
class WirdStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("wird_plan", Context.MODE_PRIVATE)

    fun enabled(): Boolean = prefs.getBoolean(KEY_ENABLED, false)

    fun minuteOfDay(): Int = prefs.getInt(KEY_MINUTE, DEFAULT_MINUTE)

    fun days(): Int = prefs.getInt(KEY_DAYS, WirdPlan.DEFAULT_DAYS)

    fun startDay(): Int = prefs.getInt(KEY_START_DAY, 0)

    fun todayKey(): String = prefs.getString(KEY_DAY, "").orEmpty()

    fun pagesRead(): Int = prefs.getInt(KEY_PAGES, 0)

    fun setEnabled(on: Boolean) = prefs.edit().putBoolean(KEY_ENABLED, on).apply()

    fun setMinuteOfDay(minute: Int) = prefs.edit().putInt(KEY_MINUTE, minute).apply()

    /**
     * Starts a plan today if there is none, or when the person asks for a new one.
     *
     * A new plan resets today's reading too: the pages of the old plan say nothing about the new
     * one, and carrying them over would mark part of the first day as already read.
     */
    fun startPlan(todayDayNumber: Int, todayKey: String) {
        prefs.edit()
            .putInt(KEY_START_DAY, todayDayNumber)
            .putString(KEY_DAY, todayKey)
            .putInt(KEY_PAGES, 0)
            .apply()
    }

    /** Today's reading, kept per day so yesterday's pages are not counted as today's. */
    fun readToday(todayDayNumber: Int, todayKey: String): Int {
        if (startDay() == 0) startPlan(todayDayNumber, todayKey)
        return if (todayKey() == todayKey) pagesRead() else 0
    }

    fun savePages(pages: Int, todayKey: String) = prefs.edit()
        .putString(KEY_DAY, todayKey)
        .putInt(KEY_PAGES, pages)
        .apply()

    /** The state the screen draws, read from the phone and today's date. */
    fun state(nowMillis: Long = System.currentTimeMillis(), zone: TimeZone = TimeZone.getDefault()): WirdState {
        val offset = zone.getOffset(nowMillis)
        val today = IsoDates.isoDay(nowMillis, offset)
        val todayDayNumber = IsoDates.dayNumber(today) ?: 0
        val start = startDay().takeIf { it != 0 } ?: todayDayNumber
        val state = WirdLogic.state(
            enabled = enabled(),
            minuteOfDay = minuteOfDay(),
            days = days(),
            startDayNumber = start,
            todayDayNumber = todayDayNumber,
            pagesReadToday = readToday(todayDayNumber, today),
            nextFireMillis = WirdAlarms.nextFireMillis(minuteOfDay(), nowMillis, offset),
        )
        return state.copy(todayIso = today)
    }

    private companion object {
        const val KEY_ENABLED = "enabled"
        const val KEY_MINUTE = "minute_of_day"
        const val KEY_DAYS = "days"
        const val KEY_START_DAY = "start_day"
        const val KEY_DAY = "day"
        const val KEY_PAGES = "pages"

        /** Nine in the evening: the app's own default for the wird reminder. */
        const val DEFAULT_MINUTE = 21 * 60
    }
}

/** Puts the wird alarm in the system's alarm clock, and takes it out again. */
object WirdAlarms {

    const val REQUEST_CODE = 7301

    private const val TAG = "RamadanWird"

    /** The next moment the alarm is due, or null when it is switched off. */
    fun nextFireMillis(minuteOfDay: Int, nowMillis: Long, zoneOffsetMillis: Int): Long =
        WirdClock.nextFire(minuteOfDay, nowMillis, zoneOffsetMillis)

    fun schedule(context: Context, minuteOfDay: Int, nowMillis: Long = System.currentTimeMillis()) {
        val manager = context.getSystemService(AlarmManager::class.java) ?: return
        val fireAt = nextFireMillis(minuteOfDay, nowMillis, TimeZone.getDefault().getOffset(nowMillis))
        val fire = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            Intent(context, WirdAlarmReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val show = PendingIntent.getActivity(
            context,
            REQUEST_CODE,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        try {
            manager.setAlarmClock(AlarmManager.AlarmClockInfo(fireAt, show), fire)
            Log.i(TAG, "wird alarm set for $fireAt")
        } catch (denied: SecurityException) {
            // Without the exact-alarm permission the minute cannot be promised, and the screen says so.
            Log.w(TAG, "could not set the wird alarm: ${denied.message}")
        }
    }

    fun cancel(context: Context) {
        val manager = context.getSystemService(AlarmManager::class.java) ?: return
        val fire = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            Intent(context, WirdAlarmReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        manager.cancel(fire)
        fire.cancel()
        Log.i(TAG, "wird alarm cancelled")
    }
}

/** The wird notification: silent, short, and it names the pages. */
object WirdNotifier {

    const val CHANNEL_ID = "wird"

    private const val NOTIFICATION_ID = 7714

    fun show(context: Context, state: WirdState) {
        ensureChannel(context)
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("منبه الورد")
            .setContentText(WirdLogic.notificationBodyAr(state))
            .setStyle(NotificationCompat.BigTextStyle().bigText(WirdLogic.notificationBodyAr(state)))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setSilent(true)
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) {
            Log.w("RamadanWird", "wird notification not shown: notifications are disabled")
            return
        }
        manager.notify(NOTIFICATION_ID, notification)
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = NotificationManagerCompat.from(context)
        val channel = NotificationChannel(
            CHANNEL_ID,
            "منبه الورد",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "تذكير يومي بورد القرآن"
            setSound(null, null)
        }
        manager.createNotificationChannel(channel)
    }
}

/**
 * The alarm arriving: re-arm tomorrow, then remind.
 *
 * The order matters. If the notification throws, tomorrow's alarm is already set; a reminder that
 * skipped a day because a notification failed once would be a silent failure, and the whole point
 * of this feature is that it is not silent.
 */
class WirdAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val store = WirdStore(context)
        if (!store.enabled()) {
            Log.i("RamadanWird", "wird alarm fired but the reminder is off; nothing shown")
            return
        }
        WirdAlarms.schedule(context, store.minuteOfDay())
        WirdNotifier.show(context, store.state())
    }
}

/** Re-arms the wird alarm after a reboot or an app update, when the phone forgets its alarms. */
class WirdBootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val store = WirdStore(context)
        if (!store.enabled()) return
        WirdAlarms.schedule(context, store.minuteOfDay())
    }
}
