package com.ramadanplus.web

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.widget.RemoteViews

/**
 * The prayer times on the home screen: one widget, four shapes.
 *
 * Android picks the shape from the size the person gives it - 2x2 is the hero, 4x1 the strip, 4x2 the
 * full day, 4x4 the big one with the hijri date - so there is one provider and one list of times, not
 * four widgets to keep in step. The colours follow the phone's own night mode: the same shapes in navy
 * and cream, with gold on what is next.
 *
 * The times are the app's own: [AdhanEngine.widgetToday] runs the same calculation the adhan rings on,
 * from the place and angles already on the phone. The countdown is recomputed from the clock every
 * minute by a repeating alarm, re-armed at boot, so it moves while the app is closed. With no city
 * chosen it says «اختار مدينتك» rather than five zeros.
 */
class PrayerWidgetProvider : AppWidgetProvider() {

    /**
     * Only the launcher's own actions.
     *
     * The widget receiver is exported because the home screen has to reach it, and an exported
     * receiver answers anything sent to it by name. Every action this widget needs comes from
     * AppWidgetManager; anything else is logged and dropped instead of redrawing and re-arming the
     * minute hand on a stranger's say-so.
     */
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val fromLauncher = action == AppWidgetManager.ACTION_APPWIDGET_UPDATE ||
            action == AppWidgetManager.ACTION_APPWIDGET_OPTIONS_CHANGED ||
            action == AppWidgetManager.ACTION_APPWIDGET_ENABLED ||
            action == AppWidgetManager.ACTION_APPWIDGET_DISABLED ||
            action == AppWidgetManager.ACTION_APPWIDGET_DELETED ||
            action == AppWidgetManager.ACTION_APPWIDGET_RESTORED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED
        if (!fromLauncher) {
            Log.w(TAG, "widget: ignored " + action)
            return
        }
        super.onReceive(context, intent)
    }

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

    /** The four shapes, in the order a person grows the widget. */
    enum class Shape { HERO, STRIP, FULL, BIG }

    companion object {
        private const val TAG = "RamadanPlusWidget"

        private const val NIGHT_BG = "#1C2733"
        private const val NIGHT_BAND = "#16202B"
        private const val NIGHT_TEXT = "#F5EFE1"
        private const val NIGHT_MUTED = "#9FB0C4"
        private const val DAY_BG = "#FBF6EC"
        private const val DAY_BAND = "#F2E9D8"
        private const val DAY_TEXT = "#24303C"
        private const val DAY_MUTED = "#6B7280"
        private const val GOLD = "#E0A93B"

        private val ARABIC_DIGITS = charArrayOf('٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩')

        private val ROW_IDS = listOf(
            "widget_fajr", "widget_dhuhr", "widget_asr", "widget_maghrib", "widget_isha",
        )
        private val ICON_IDS = listOf(
            "widget_icon_fajr", "widget_icon_dhuhr", "widget_icon_asr", "widget_icon_maghrib", "widget_icon_isha",
        )

        fun arabicDigits(text: String): String {
            val out = StringBuilder(text.length)
            for (character in text) {
                out.append(if (character in '0'..'9') ARABIC_DIGITS[character - '0'] else character)
            }
            return out.toString()
        }

        /**
         * What is left, in words rather than `hh:mm`.
         *
         * The Arabic-Indic zero is a dot, and two of them at the size of the countdown read as two
         * empty squares. `٢ س ١٣ د` says the same thing and never needs one.
         */
        fun countdown(until: Long, now: Long): String {
            val total = ((until - now) / 1000L).coerceAtLeast(0L)
            val hours = total / 3600
            val minutes = (total % 3600) / 60
            return when {
                hours > 0 && minutes > 0 -> arabicDigits("$hours س $minutes د")
                hours > 0 -> arabicDigits("$hours س")
                minutes > 0 -> arabicDigits("$minutes د")
                else -> "الآن"
            }
        }

        fun isNight(context: Context): Boolean =
            (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES

        /** The shape for the size the widget host gave it. */
        fun shapeFor(widthDp: Int, heightDp: Int): Shape = when {
            heightDp in 1..70 -> Shape.STRIP
            widthDp >= 250 && heightDp >= 220 -> Shape.BIG
            widthDp >= 250 -> Shape.FULL
            else -> Shape.HERO
        }

        /** Which Islamic calendar the formatter actually got, for the log line above. */
        fun hijriCalendarName(): String = runCatching {
            val locale = android.icu.util.ULocale.forLanguageTag("ar-SA-u-ca-islamic-umalqura")
            val calendar = android.icu.util.Calendar.getInstance(android.icu.util.TimeZone.getDefault(), locale)
            calendar.type
        }.getOrDefault("?")

        /** `٧ رجب ١٤٤٨` — the phone's own hijri calendar, the one the rest of the app counts in. */
        fun hijriToday(): String = runCatching {
            // The calendar goes in the locale, not only in the formatter's calendar field.
            //
            // The first version set the calendar to umalqura and the locale to plain `ar`, and the
            // month name came from the Gregorian list while the month number came from the Islamic
            // calendar: on 24 Dec 2026 the widget read "١٠ يوليو ١٤٤٨" - month seven of the Islamic
            // year printed with July's name. The `-u-ca-` keyword on the locale is what makes the
            // month names Islamic too, and the run of the widget preview is what showed it.
            val locale = android.icu.util.ULocale.forLanguageTag("ar-SA-u-ca-islamic-umalqura")
            val format = android.icu.text.SimpleDateFormat("d MMMM y", locale)
            format.timeZone = android.icu.util.TimeZone.getDefault()
            format.format(java.util.Date())
        }.getOrDefault("")

        fun draw(context: Context, manager: AppWidgetManager, id: Int) {
            val options = runCatching { manager.getAppWidgetOptions(id) }.getOrNull()
            val width = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH) ?: 0
            val height = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT) ?: 0
            manager.updateAppWidget(id, views(context, shapeFor(width, height), isNight(context)))
        }

        /**
         * The widget as a [RemoteViews], so the same object can be shown by the widget host and by the
         * preview screen the emulator photographs. One builder, no second copy of the layout.
         */
        fun views(context: Context, shape: Shape, night: Boolean): RemoteViews {
            val day = runCatching { AdhanEngine.widgetToday(context) }.getOrNull()
            // The five numbers, in one line, so "the widget matches the app" can be a comparison
            // between two logs from the same run instead of two glances at two screens.
            android.util.Log.i(
                "RamadanPlusWidget",
                "times " + (day?.prayers?.joinToString(" ") { it.name + "=" + it.clock } ?: "no-day") +
                    " city=" + (day?.city ?: "-"),
            )
            val layout = when (shape) {
                Shape.HERO -> R.layout.widget_prayer_hero
                Shape.STRIP -> R.layout.widget_prayer_strip
                Shape.FULL -> R.layout.widget_prayer_full
                Shape.BIG -> R.layout.widget_prayer_big
            }
            val background = if (night) NIGHT_BG else DAY_BG
            val band = if (night) NIGHT_BAND else DAY_BAND
            val ink = if (night) NIGHT_TEXT else DAY_TEXT
            val muted = if (night) NIGHT_MUTED else DAY_MUTED
            val iconTint = if (night) NIGHT_TEXT else DAY_TEXT

            val views = RemoteViews(context.packageName, layout)
            views.setInt(R.id.widget_root, "setBackgroundColor", Color.parseColor(background))
            val bandId = context.resources.getIdentifier("widget_band", "id", context.packageName)
            if (bandId != 0) views.setInt(bandId, "setBackgroundColor", Color.parseColor(band))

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

            views.setTextColor(R.id.widget_next, Color.parseColor(ink))
            views.setTextColor(R.id.widget_countdown, Color.parseColor(ink))
            val clockId = context.resources.getIdentifier("widget_next_clock", "id", context.packageName)
            if (clockId != 0) views.setTextColor(clockId, Color.parseColor(GOLD))
            // The prayer names are static text in the layout, so their colour is set here: on the
            // day shape they were light on cream and could not be read.
            for (name in listOf("fajr", "dhuhr", "asr", "maghrib", "isha")) {
                val labelId = context.resources.getIdentifier("widget_name_" + name, "id", context.packageName)
                if (labelId != 0) views.setTextColor(labelId, Color.parseColor(muted))
            }
            val dateId = context.resources.getIdentifier("widget_date", "id", context.packageName)
            if (dateId != 0) {
                views.setTextColor(dateId, Color.parseColor(muted))
                val hijri = hijriToday()
                views.setTextViewText(dateId, arabicDigits(hijri))
                // Said out loud because a date is a claim and this one has been wrong twice: the
                // month was Gregorian, and the day is five behind the calendar the rest of the app
                // counts in. The line names the calendar it came from so the next fix is aimed.
                android.util.Log.i(
                    "RamadanPlusWidget",
                    "date " + hijri + " calc=" + hijriCalendarName() + " now=" + java.util.Date(),
                )
            }

            if (day == null) {
                // No city yet: say so, rather than showing five zeros that look like a real answer.
                views.setTextViewText(R.id.widget_countdown, "—")
                views.setTextViewText(R.id.widget_next, "اختار مدينتك")
                if (clockId != 0) views.setTextViewText(clockId, "")
                if (shape == Shape.FULL || shape == Shape.BIG) {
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
            if (clockId != 0) {
                views.setTextViewText(clockId, next?.clock?.let { arabicDigits(it) } ?: "")
            }
            if (shape == Shape.FULL || shape == Shape.BIG) {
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
                    views.setTextColor(row, Color.parseColor(if (current) GOLD else ink))
                    val icon = context.resources.getIdentifier(ICON_IDS[index], "id", context.packageName)
                    if (icon != 0) views.setInt(icon, "setColorFilter", Color.parseColor(iconTint))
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
 * minute the system delays shows the right remaining time rather than drifting.
 */
class PrayerWidgetTicker : android.content.BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        PrayerWidgetProvider.refreshAll(context)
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
