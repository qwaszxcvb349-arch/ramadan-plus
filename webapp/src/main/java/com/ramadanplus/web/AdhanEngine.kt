package com.ramadanplus.web

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import com.ramadanplus.core.prayer.AsrMadhab
import com.ramadanplus.core.prayer.CustomAngles
import com.ramadanplus.core.prayer.PrayerCalculator
import com.ramadanplus.core.prayer.PrayerSchedule
import com.ramadanplus.core.prayer.PrayerSettings
import java.util.Calendar
import java.util.TimeZone

/**
 * The adhan, computed and scheduled on the phone.
 *
 * The first version of this read the five times the page had worked out, which tied the adhan to
 * the app having been opened: the page only knows today and tomorrow's Fajr, so a week away from
 * the app meant a week without an adhan. That is not an adhan, it is a reminder to open the app.
 *
 * So the times are computed here, with the same calculator the product already trusts
 * (`:core:prayer`), from the place and the angles the page itself uses. [DAYS_AHEAD] days are kept
 * registered at all times: every alarm that fires re-arms the window, and a reboot re-arms it too,
 * so the chain never depends on someone opening the app.
 */
object AdhanEngine {

    private const val TAG = "RamadanPlusAdhan"
    private const val PREFS = "adhan_settings"

    /** How far ahead alarms are registered. Every fire re-arms the whole window. */
    private const val DAYS_AHEAD = 7

    private val PRAYER_ORDER = listOf("Fajr", "Dhuhr", "Asr", "Maghrib", "Isha")

    /**
     * Everything needed to compute, kept across restarts.
     *
     * [fajrAngle] and [ishaAngle] are the page's own two angles for the convention the person chose,
     * read from the page's own table rather than copied into the app: fourteen conventions, five
     * named presets, and one table is enough. An [ishaAngle] above 24 is minutes after Maghrib, the
     * same rule the page applies.
     */
    data class Place(
        val latitude: Double,
        val longitude: Double,
        val fajrAngle: Double,
        val ishaAngle: Double,
        val hanafi: Boolean,
        val adhanOn: Boolean,
        val prayers: Set<String>,
        val cityName: String? = null,
        /** The city's own zone, which is the clock the person reads, wherever the phone is. */
        val timeZoneId: String? = null,
    )

    /** Forgets the city, so the "no city yet" states can be seen and tested. */
    fun forgetPlace(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    }

    fun savePlace(context: Context, place: Place) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putFloat("lat", place.latitude.toFloat())
            .putFloat("lng", place.longitude.toFloat())
            .putFloat("fajr", place.fajrAngle.toFloat())
            .putFloat("isha", place.ishaAngle.toFloat())
            .putBoolean("hanafi", place.hanafi)
            .putBoolean("adhan", place.adhanOn)
            .putString("prayers", place.prayers.joinToString(","))
            .putString("city", place.cityName)
            .putString("tz", place.timeZoneId)
            .apply()
    }

    fun place(context: Context): Place? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!prefs.contains("lat")) return null
        val prayers = prefs.getString("prayers", null)?.split(",")?.filter { it.isNotEmpty() }
        return Place(
            latitude = prefs.getFloat("lat", 0f).toDouble(),
            longitude = prefs.getFloat("lng", 0f).toDouble(),
            fajrAngle = prefs.getFloat("fajr", 19.5f).toDouble(),
            ishaAngle = prefs.getFloat("isha", 17.5f).toDouble(),
            hanafi = prefs.getBoolean("hanafi", false),
            adhanOn = prefs.getBoolean("adhan", true),
            prayers = (prayers ?: PRAYER_ORDER).toSet(),
            cityName = prefs.getString("city", null),
            timeZoneId = prefs.getString("tz", null),
        )
    }

    /**
     * One day's five times for the stored place, or null on a day the sun never sets.
     *
     * The calculation is the shared one; the only thing added here is the page's "Isha in minutes"
     * convention, which the library expresses differently and would otherwise be a ninth of the
     * angle it looks like.
     */
    fun timesFor(place: Place, year: Int, month: Int, day: Int): PrayerSchedule? {
        val settings = PrayerSettings(
            madhab = if (place.hanafi) AsrMadhab.HANAFI else AsrMadhab.SHAFI,
            custom = CustomAngles(
                fajrAngle = place.fajrAngle,
                // Above 24 the number is minutes after Maghrib, not an angle; the placeholder angle
                // below is replaced with the real Isha a few lines down.
                ishaAngle = if (place.ishaAngle > 24) 17.5 else place.ishaAngle,
            ),
        )
        val schedule = PrayerCalculator.forDateOrNull(
            place.latitude,
            place.longitude,
            year,
            month,
            day,
            settings,
        ) ?: return null
        return if (place.ishaAngle > 24) {
            schedule.copy(isha = schedule.maghrib + (place.ishaAngle * 60_000L).toLong())
        } else {
            schedule
        }
    }

    /**
     * Registers every prayer in the window that is still to come, and answers how many.
     *
     * Nothing is registered when the person turned the adhan off: a silent phone they chose is
     * different from a phone that failed.
     */
    fun rearm(context: Context): Int {
        val place = place(context) ?: run {
            Log.i(TAG, "rearm: no place yet, nothing to compute")
            return 0
        }
        if (!place.adhanOn) {
            cancelAll(context)
            Log.i(TAG, "rearm: the adhan is off in the app's own settings")
            return 0
        }
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return 0
        AdhanScheduler.ensureChannel(context)
        val now = System.currentTimeMillis()
        val calendar = Calendar.getInstance()
        var scheduled = 0
        for (offset in 0 until DAYS_AHEAD) {
            val year = calendar.get(Calendar.YEAR)
            val month = calendar.get(Calendar.MONTH) + 1
            val day = calendar.get(Calendar.DAY_OF_MONTH)
            val schedule = timesFor(place, year, month, day)
            if (schedule == null) {
                Log.w(TAG, "rearm: no times for " + year + "-" + month + "-" + day)
            } else {
                for ((index, name) in PRAYER_ORDER.withIndex()) {
                    if (!place.prayers.contains(name)) continue
                    val at = instantOf(schedule, name) ?: continue
                    if (at <= now) continue
                    val pending = pendingIntent(context, name, offset * 10 + index)
                    if (set(alarm, at, pending, name)) scheduled++
                    // The two rings that sit around this one: the warning before it and the iqama
                    // after it. Same pass, same times, so a place or a reboot puts all three back.
                    Reminders.arm(context, alarm, name, at, offset * 10 + index)
                }
            }
            calendar.add(Calendar.DAY_OF_MONTH, 1)
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putInt("scheduled", scheduled)
            .apply()
        // The city, not the coordinates: a log line is readable by anything the phone shares logs
        // with, and the person's exact position is not something the adhan needs to say.
        Log.i(TAG, "rearm: " + scheduled + " adhan alarms over " + DAYS_AHEAD + " days for " + (place.cityName ?: "the chosen place"))
        return scheduled
    }

    fun scheduledCount(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt("scheduled", 0)

    /**
     * Today's five times, as the page's own `state.times` shape.
     *
     * `at` is the instants (what the page turns into a clock), `clocks` is the same times as HH:MM in
     * the phone's zone, and `tomorrowFajr*` is what the page's countdown reads after Isha. It is the
     * app's calculation in the page's clothes, so the screen can show the times that ring.
     */
    fun todayAsJson(context: Context): String {
        val place = place(context) ?: return "{}"
        val calendar = Calendar.getInstance()
        val year = calendar.get(Calendar.YEAR)
        val month = calendar.get(Calendar.MONTH) + 1
        val day = calendar.get(Calendar.DAY_OF_MONTH)
        val schedule = timesFor(place, year, month, day) ?: return "{}"
        val tomorrow = Calendar.getInstance().apply { add(Calendar.DAY_OF_MONTH, 1) }
        val tomorrowSchedule = timesFor(
            place,
            tomorrow.get(Calendar.YEAR),
            tomorrow.get(Calendar.MONTH) + 1,
            tomorrow.get(Calendar.DAY_OF_MONTH),
        )
        return runCatching {
            org.json.JSONObject().apply {
                put("source", "app")
                put("dayKey", String.format("%02d-%02d-%d", day, month, year))
                place.cityName?.let { put("city", it) }
                put("method", 5)
                put("school", if (place.hanafi) 1 else 0)
                put(
                    "at",
                    org.json.JSONObject().apply {
                        for (name in PRAYER_ORDER) instantOf(schedule, name)?.let { put(name, it) }
                        // Sunrise is on the timetable the page draws but it is not a prayer, so it
                        // never gets an alarm - and leaving it out of this object left the home
                        // screen's الشروق row reading --:-- inside the app while the site showed it.
                        put("Sunrise", schedule.sunrise)
                    },
                )
                put(
                    "clocks",
                    org.json.JSONObject().apply {
                        for (name in PRAYER_ORDER) {
                            val at = instantOf(schedule, name) ?: continue
                            put(name, clockOf(at, place.timeZoneId))
                        }
                        put("Sunrise", clockOf(schedule.sunrise, place.timeZoneId))
                    },
                )
                tomorrowSchedule?.let { schedule ->
                    put("tomorrowFajrAt", schedule.fajr)
                    put("tomorrowFajr", clockOf(schedule.fajr, place.timeZoneId))
                }
            }.toString()
        }.getOrDefault("{}")
    }

    /**
     * HH:MM in the city's own zone.
     *
     * Not the phone's: a person in Cairo reading a phone set to UTC still needs 05:12 next to Fajr,
     * because that is the time the mosque rings at. The page works this way too, from `place.tz`.
     */
    /** One prayer on the widget's list: its Arabic name, its clock, and when it is. */
    data class WidgetPrayer(val name: String, val clock: String, val at: Long)

    /**
     * Today, for the home-screen widget.
     *
     * The same call the adhan is built on - [timesFor] with the place and the angles on the phone -
     * so the time on the widget and the time that rings can never disagree. Null when no city has
     * been chosen yet, which the widget shows as «اختار مدينتك» instead of a row of zeros.
     */
    data class WidgetDay(
        val city: String?,
        val prayers: List<WidgetPrayer>,
        val next: WidgetPrayer?,
        val current: String?,
    )

    fun widgetToday(context: Context): WidgetDay? {
        val place = place(context) ?: return null
        val now = System.currentTimeMillis()
        val calendar = Calendar.getInstance()
        val today = timesFor(
            place,
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH) + 1,
            calendar.get(Calendar.DAY_OF_MONTH),
        ) ?: return null
        val zone = place.timeZoneId
        val todayTimes = PRAYER_ORDER.mapNotNull { name ->
            instantOf(today, name)?.let { WidgetPrayer(arabicName(name), clockOf(it, zone), it) }
        }
        if (todayTimes.isEmpty()) return null
        val tomorrowCalendar = (calendar.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, 1) }
        val tomorrow = timesFor(
            place,
            tomorrowCalendar.get(Calendar.YEAR),
            tomorrowCalendar.get(Calendar.MONTH) + 1,
            tomorrowCalendar.get(Calendar.DAY_OF_MONTH),
        )
        // After Isha the countdown is to tomorrow's Fajr: the widget never sits on zero.
        val next = todayTimes.firstOrNull { it.at > now }
            ?: tomorrow?.let { schedule ->
                instantOf(schedule, PRAYER_ORDER.first())?.let {
                    WidgetPrayer(arabicName(PRAYER_ORDER.first()), clockOf(it, zone), it)
                }
            }
        val current = todayTimes.lastOrNull { it.at <= now }?.name
        return WidgetDay(place.cityName, todayTimes, next, current)
    }

    fun arabicName(name: String): String = when (name) {
        "Fajr" -> "الفجر"
        "Dhuhr" -> "الظهر"
        "Asr" -> "العصر"
        "Maghrib" -> "المغرب"
        "Isha" -> "العشاء"
        else -> name
    }

    fun clockOf(instant: Long, zoneId: String?): String {
        val calendar = Calendar.getInstance(
            if (zoneId.isNullOrBlank()) TimeZone.getDefault() else TimeZone.getTimeZone(zoneId),
        )
        calendar.timeInMillis = instant
        return String.format(
            "%02d:%02d",
            calendar.get(Calendar.HOUR_OF_DAY),
            calendar.get(Calendar.MINUTE),
        )
    }

    private fun instantOf(schedule: PrayerSchedule, name: String): Long? = when (name) {
        "Fajr" -> schedule.fajr
        "Sunrise" -> schedule.sunrise
        "Dhuhr" -> schedule.dhuhr
        "Asr" -> schedule.asr
        "Maghrib" -> schedule.maghrib
        "Isha" -> schedule.isha
        else -> null
    }

    private fun set(alarm: AlarmManager, at: Long, pending: PendingIntent, prayer: String): Boolean = try {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.S || alarm.canScheduleExactAlarms()) {
            alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
        } else {
            // Without the exact-alarm permission Android may move this. A late adhan beats none, and
            // the log says which of the two happened so it is never a mystery.
            alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
            Log.w(TAG, "no exact-alarm permission; " + prayer + " may be delayed")
        }
        true
    } catch (refused: SecurityException) {
        Log.w(TAG, "the system refused the alarm for " + prayer, refused)
        false
    }

    private fun cancelAll(context: Context) {
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return
        for (offset in 0 until DAYS_AHEAD) {
            for (index in PRAYER_ORDER.indices) {
                alarm.cancel(pendingIntent(context, PRAYER_ORDER[index], offset * 10 + index))
                Reminders.cancelFor(context, PRAYER_ORDER[index], offset * 10 + index)
            }
        }
    }

    private fun pendingIntent(context: Context, prayer: String, code: Int): PendingIntent {
        val intent = Intent(context, AdhanReceiver::class.java).apply {
            putExtra(AdhanScheduler.EXTRA_PRAYER, prayer)
        }
        return PendingIntent.getBroadcast(
            context,
            2000 + code,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
