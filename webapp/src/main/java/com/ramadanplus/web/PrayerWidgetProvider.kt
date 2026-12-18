package com.ramadanplus.web

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.widget.RemoteViews
import java.util.Calendar
import java.util.Locale

/**
 * The prayer times on the home screen.
 *
 * The times are the app's own - [AdhanEngine.widgetToday] runs the same calculation the adhan rings
 * on, from the place and angles already on the phone - so the widget cannot show a time the adhan
 * disagrees with. Two sizes: the wide one carries the five times under the countdown, the small one
 * carries the next prayer and its countdown.
 *
 * It is redrawn every minute by a repeating alarm, which is what makes the countdown move while the
 * app is closed, and again at boot. No permission of its own: the alarm is the system's own clock and
 * the tap opens the app that is already there.
 */
class PrayerWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        for (id in ids) draw(context, manager, id)
        PrayerWidgetTicker.arm(context)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        manager: AppWidgetManager,
        id: Int,
        newOptions: Bundle,
    ) {
        draw(context, manager, id)
    }

    override fun onEnabled(context: Context) {
        PrayerWidgetTicker.arm(context)
    }

    override fun onDisabled(context: Context) {
        PrayerWidgetTicker.disarm(context)
    }

    companion object {
        private const val TAG = "RamadanPlusWidget"

        /** The green of the frames this was drawn from, and nothing else except the current prayer. */
        private const val GREEN = "#2E7D32"
        private const val BAND = "#276B2A"
        private const val YELLOW = "#FFD54F"
        private const val WHITE = "#FFFFFF"

        private val ARABIC_DIGITS = charArrayOf('٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩')

        /** The five rows of the wide widget, in order. */
        private val ROW_IDS = listOf(
            "widget_fajr", "widget_dhuhr", "widget_asr", "widget_maghrib", "widget_isha",
        )

        fun arabicDigits(text: String): String {
            val out = StringBuilder(text.length)
            for (character in text) {
                out.append(if (character in '0'..'9') ARABIC_DIGITS[character - '0'] else character)
            }
            return out.toString()
        }

        /** `hh:mm` left, in Arabic-Indic digits. */
        fun countdown(until: Long, now: Long): String {
            val total = ((until - now) / 1000L).coerceAtLeast(0L)
            return arabicDigits(String.format(Locale.US, "%02d:%02d", total / 3600, (total % 3600) / 60))
        }

        fun draw(context: Context, manager: AppWidgetManager, id: Int) {
            val options = runCatching { manager.getAppWidgetOptions(id) }.getOrNull()
            val minWidth = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH) ?: 0
            manager.updateAppWidget(id, views(context, minWidth >= 250))
        }

        /**
         * The widget as a [RemoteViews], so the same object can be shown by the widget host and by the
         * preview screen the emulator photographs. One builder, no second copy of the layout.
         */
        fun views(context: Context, wide: Boolean): RemoteViews {
            val day = runCatching { AdhanEngine.widgetToday(context) }.getOrNull()
            val layout = if (wide) R.layout.widget_prayer_wide else R.layout.widget_prayer_small
            val views = RemoteViews(context.packageName, layout)
            views.setInt(R.id.widget_root, "setBackgroundColor", android.graphics.Color.parseColor(GREEN))

            val open = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(MainActivity.EXTRA_OPEN_TIMES, true)
            }
            val tap = PendingIntent.getActivity(
                context,
                7100,
                open,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_root, tap)

            if (day == null) {
                // No city yet: say so, rather than showing five zeros that look like a real answer.
                views.setTextViewText(R.id.widget_countdown, "—")
                views.setTextViewText(R.id.widget_next, "اختار مدينتك")
                views.setTextViewText(R.id.widget_next_clock, "")
                if (wide) {
                    for (rowId in ROW_IDS) {
                        val row = context.resources.getIdentifier(rowId, "id", context.packageName)
                        if (row != 0) views.setTextViewText(row, "—")
                    }
                }
                Log.i(TAG, "widget has no city yet")
                return views
            }

            val now = System.currentTimeMillis()
            val next = day.next
            views.setTextViewText(R.id.widget_next, if (next != null) "باقي على " + next.name else "—")
            views.setTextViewText(R.id.widget_countdown, if (next != null) countdown(next.at, now) else "—")
            views.setTextViewText(R.id.widget_next_clock, next?.clock?.let { arabicDigits(it) } ?: "")
            if (wide) {
                for ((index, rowId) in ROW_IDS.withIndex()) {
                    val row = context.resources.getIdentifier(rowId, "id", context.packageName)
                    if (row == 0) continue
                    val prayer = day.prayers.getOrNull(index)
                    if (prayer == null) {
                        views.setTextViewText(row, "—")
                        continue
                    }
                    val current = prayer.name == day.current
                    views.setTextViewText(row, prayer.name + "  " + arabicDigits(prayer.clock))
                    views.setTextColor(row, android.graphics.Color.parseColor(if (current) YELLOW else WHITE))
                }
            }
            return views
        }

        /** Every widget on the screen, redrawn now. */
        fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(context, PrayerWidgetProvider::class.java))
            for (id in ids) draw(context, manager, id)
        }
    }
}

/**
 * The minute hand.
 *
 * One repeating alarm redraws the widgets; the countdown is computed from the clock each time, so a
 * minute that the system delays shows the right remaining time rather than drifting.
 */
class PrayerWidgetTicker : android.content.BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        PrayerWidgetProvider.refreshAll(context)
        // One minute at a time: the next tick is placed by the tick that just ran, so a missed
        // minute is a late redraw rather than a stopped clock.
        arm(context)
    }

    companion object {
        private const val TAG = "RamadanPlusWidget"

        private fun pending(context: Context): PendingIntent = PendingIntent.getBroadcast(
            context,
            7101,
            Intent(context, PrayerWidgetTicker::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        fun arm(context: Context) {
            val alarm = context.getSystemService(AlarmManager::class.java) ?: return
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(context, PrayerWidgetProvider::class.java))
            if (ids.isEmpty()) return
            val next = System.currentTimeMillis() + 60_000L
            try {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarm.canScheduleExactAlarms()) {
                    alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pending(context))
                } else {
                    alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pending(context))
                }
            } catch (refused: SecurityException) {
                Log.w(TAG, "the system refused the widget tick", refused)
            }
        }

        fun disarm(context: Context) {
            val alarm = context.getSystemService(AlarmManager::class.java) ?: return
            alarm.cancel(pending(context))
        }
    }
}
