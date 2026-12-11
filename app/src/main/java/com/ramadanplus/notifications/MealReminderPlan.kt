package com.ramadanplus.notifications

import com.ramadanplus.core.prayer.PrayerSchedule

/**
 * The suhoor, imsak and iftar reminders: how far from which prayer each one sits.
 *
 * These three are the only reminders tied to a Ramadan meal, and the only ones a person tunes in
 * minutes rather than to a clock time: suhoor is some number of minutes before Fajr, imsak is the
 * last few minutes of it, iftar is at Maghrib. Keeping the numbers here - not in the screen and not
 * in the alarm - is what lets the same values drive the screen, the alarm and the test.
 *
 * The defaults are the ones that ship. None of them is a ruling: they are the times a household
 * would otherwise set by hand on the first night.
 */
data class MealTimes(
    val suhoorMinutesBeforeFajr: Int = DEFAULT_SUHOOR,
    val imsakMinutesBeforeFajr: Int = DEFAULT_IMSAK,
    val iftarMinutesAfterMaghrib: Int = DEFAULT_IFTAR,
) {

    /** The minutes for one of the three kinds, or null for a kind that is not a meal reminder. */
    fun minutesFor(kind: NotificationKind): Int? = when (kind) {
        NotificationKind.Suhoor -> suhoorMinutesBeforeFajr
        NotificationKind.Imsak -> imsakMinutesBeforeFajr
        NotificationKind.Iftar -> iftarMinutesAfterMaghrib
        else -> null
    }

    /** A copy with one kind's gap changed, kept inside the range that kind allows. */
    fun with(kind: NotificationKind, minutes: Int): MealTimes {
        val range = MealTimes.rangeFor(kind) ?: return this
        val safe = minutes.coerceIn(range)
        return when (kind) {
            NotificationKind.Suhoor -> copy(suhoorMinutesBeforeFajr = safe)
            NotificationKind.Imsak -> copy(imsakMinutesBeforeFajr = safe)
            NotificationKind.Iftar -> copy(iftarMinutesAfterMaghrib = safe)
            else -> this
        }
    }

    companion object {
        const val STEP_MINUTES = 5

        const val DEFAULT_SUHOOR = 60
        const val DEFAULT_IMSAK = 10
        const val DEFAULT_IFTAR = 0

        /** Suhoor is a meal, so it is not offered inside the last quarter of an hour before Fajr. */
        val SUHOOR_RANGE = 15..180

        /** Imsak is the last of the night, so it can only be a few minutes before Fajr. */
        val IMSAK_RANGE = 0..60

        /** Iftar is the Maghrib call itself, and a delay is allowed for a house that eats a little later. */
        val IFTAR_RANGE = 0..30

        fun rangeFor(kind: NotificationKind): IntRange? = when (kind) {
            NotificationKind.Suhoor -> SUHOOR_RANGE
            NotificationKind.Imsak -> IMSAK_RANGE
            NotificationKind.Iftar -> IFTAR_RANGE
            else -> null
        }

        val DEFAULT = MealTimes()
    }
}

/** The three meal reminders, in the order the screen shows them. */
object MealReminderPlan {

    val KINDS: List<NotificationKind> = listOf(
        NotificationKind.Suhoor,
        NotificationKind.Imsak,
        NotificationKind.Iftar,
    )

    /** What the reminder counts from: Fajr for suhoor and imsak, Maghrib for iftar. */
    fun scheduleFor(kind: NotificationKind, times: MealTimes): ReminderSchedule? {
        val minutes = times.minutesFor(kind) ?: return null
        return when (kind) {
            NotificationKind.Suhoor,
            NotificationKind.Imsak,
            -> ReminderSchedule(kind, ReminderAnchor.Fajr, offsetMinutes = -minutes)

            NotificationKind.Iftar -> ReminderSchedule(kind, ReminderAnchor.Maghrib, offsetMinutes = minutes)
            else -> null
        }
    }

    /** The prayer time a kind counts from, on the day it is given. */
    fun anchorMillis(kind: NotificationKind, day: PrayerSchedule): Long? = when (kind) {
        NotificationKind.Suhoor,
        NotificationKind.Imsak,
        -> day.fajr

        NotificationKind.Iftar -> day.maghrib
        else -> null
    }

    /**
     * When this reminder should next ring, or null when it cannot be placed.
     *
     * Today first. If today's moment has already gone - the app was opened at noon, after suhoor -
     * the answer is tomorrow's, not nothing: a reminder that is only ever scheduled in the morning
     * is a reminder that never rings for anyone who opens the app in the evening.
     */
    fun nextFire(
        kind: NotificationKind,
        times: MealTimes,
        today: PrayerSchedule,
        tomorrow: PrayerSchedule,
        nowMillis: Long,
        zoneOffsetMillis: Int,
    ): Long? {
        val schedule = scheduleFor(kind, times) ?: return null
        val todayResult = ReminderPlanner.next(schedule, anchorMillis(kind, today), nowMillis, zoneOffsetMillis)
        if (todayResult is ReminderPlanner.Result.At) return todayResult.epochMillis
        if (todayResult is ReminderPlanner.Result.NoAnchor) return null
        val tomorrowResult = ReminderPlanner.next(
            schedule,
            anchorMillis(kind, tomorrow),
            nowMillis,
            zoneOffsetMillis,
        )
        return (tomorrowResult as? ReminderPlanner.Result.At)?.epochMillis
    }
}

/** The two operations the meal times need, so their rules can be tested without Android. */
interface MealReminderPrefs {
    fun getInt(key: String, fallback: Int): Int
    fun setInt(key: String, value: Int)
}

/** The phone's own storage. One file, one key per kind. */
class AndroidMealReminderPrefs(context: android.content.Context) : MealReminderPrefs {

    private val prefs = context.applicationContext
        .getSharedPreferences("meal_reminders", android.content.Context.MODE_PRIVATE)

    override fun getInt(key: String, fallback: Int): Int = prefs.getInt(key, fallback)

    override fun setInt(key: String, value: Int) {
        prefs.edit().putInt(key, value).apply()
    }
}

/**
 * The three gaps, as the person set them.
 *
 * Absent means the default for that kind, so a kind added later arrives with a sensible value. A
 * stored number outside its range is clamped on the way out rather than trusted: the screen cannot
 * produce one, but a store that has been through an older build might hold one.
 */
class MealReminderSettingsStore(private val prefs: MealReminderPrefs) {

    fun load(): MealTimes = MealTimes(
        suhoorMinutesBeforeFajr = read(NotificationKind.Suhoor, MealTimes.DEFAULT_SUHOOR),
        imsakMinutesBeforeFajr = read(NotificationKind.Imsak, MealTimes.DEFAULT_IMSAK),
        iftarMinutesAfterMaghrib = read(NotificationKind.Iftar, MealTimes.DEFAULT_IFTAR),
    )

    fun save(times: MealTimes) {
        MealReminderPlan.KINDS.forEach { kind ->
            val minutes = times.minutesFor(kind) ?: return@forEach
            prefs.setInt(keyOf(kind), minutes)
        }
    }

    fun set(kind: NotificationKind, minutes: Int) {
        val range = MealTimes.rangeFor(kind) ?: return
        prefs.setInt(keyOf(kind), minutes.coerceIn(range))
    }

    private fun read(kind: NotificationKind, fallback: Int): Int {
        val range = MealTimes.rangeFor(kind) ?: return fallback
        return prefs.getInt(keyOf(kind), fallback).coerceIn(range)
    }

    private fun keyOf(kind: NotificationKind) = "minutes_" + kind.key
}
