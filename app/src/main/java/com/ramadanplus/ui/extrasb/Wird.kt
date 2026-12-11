package com.ramadanplus.ui.extrasb

/**
 * منبه الورد القرآني - the Quran wird alarm (Phase 13 rows 11 and 14 are the same feature).
 *
 * The wird is a daily share of the mushaf. The plan below splits the 604 pages of the Madani
 * mushaf across a chosen number of days without a leftover: 30 days is 20 pages a day plus one
 * extra page on each of the first four days, so the total is exactly 604 and the last day is not
 * short-changed. The day is counted from the day the person started, so the plan does not drift
 * when a day is missed: the share of day N is still the share of day N.
 *
 * The alarm itself is a clock time, which is what the prompt asks for: a reminder at a time the
 * person picks, every day, that names today's pages. [WirdClock] answers when the next one is due
 * without reading the clock, so the arithmetic is testable and the phone's own clock is read in
 * one place.
 */
object WirdPlan {

    /** The Madani mushaf's page count, the same 604 the reader and the group khatma use. */
    const val TOTAL_PAGES = 604

    const val DEFAULT_DAYS = 30

    /** One day's share: the pages, inclusive at both ends. */
    data class Portion(val day: Int, val fromPage: Int, val toPage: Int) {
        val pages: Int get() = if (toPage >= fromPage) toPage - fromPage + 1 else 0
    }

    /**
     * The share of [day] in a plan of [days], or null once the plan has run out.
     *
     * A plan longer than the mushaf has pages would ask people to read nothing on most days, so it
     * is refused rather than drawn as empty.
     */
    fun portion(day: Int, days: Int = DEFAULT_DAYS): Portion? {
        if (days < 1 || days > TOTAL_PAGES) return null
        if (day < 1 || day > days) return null
        val base = TOTAL_PAGES / days
        val extra = TOTAL_PAGES % days
        val from = (day - 1) * base + minOf(day - 1, extra) + 1
        val length = base + if (day <= extra) 1 else 0
        return Portion(day = day, fromPage = from, toPage = from + length - 1)
    }

    /** How many pages a day the plan asks for, at its longest day. */
    fun pagesPerDay(days: Int = DEFAULT_DAYS): Int = portion(1, days)?.pages ?: 0

    /** The day of the plan [todayDayNumber] is, counting from [startDayNumber] as day one. */
    fun dayOf(startDayNumber: Int, todayDayNumber: Int): Int = todayDayNumber - startDayNumber + 1
}

/** When the next alarm is due, from a clock time and the current moment. */
object WirdClock {

    /** The minute of the day the reminder sits at, kept inside a real day. */
    fun minuteOfDay(hour: Int, minute: Int): Int = (hour.coerceIn(0, 23) * 60 + minute.coerceIn(0, 59))

    /**
     * The next moment this clock time comes round: later today if it is still ahead, otherwise
     * tomorrow. A reminder that has already passed today must not fire for today, which is the
     * same rule the app's other reminders follow.
     */
    fun nextFire(minuteOfDay: Int, nowMillis: Long, zoneOffsetMillis: Int): Long {
        val minute = minuteOfDay.coerceIn(0, 24 * 60 - 1)
        val dayStart = Math.floorDiv(nowMillis + zoneOffsetMillis, DAY_MILLIS) * DAY_MILLIS -
            zoneOffsetMillis
        val today = dayStart + minute * MINUTE_MILLIS
        return if (today > nowMillis) today else today + DAY_MILLIS
    }

    /** "٩:٠٠ م" - the clock time the way the prayer screen writes times. */
    fun labelAr(minuteOfDay: Int): String {
        val minute = minuteOfDay.coerceIn(0, 24 * 60 - 1)
        val hour24 = minute / 60
        val minutes = minute % 60
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        val period = if (hour24 < 12) "ص" else "م"
        return ExtrasBNumbers.digits(hour12) + ":" + ExtrasBNumbers.digits(minutes.toString().padStart(2, '0')) + " " + period
    }

    private const val MINUTE_MILLIS = 60_000L
    private const val DAY_MILLIS = 86_400_000L
}

/** Everything the wird screen draws. */
data class WirdState(
    val enabled: Boolean = false,
    val minuteOfDay: Int = 21 * 60,
    val days: Int = WirdPlan.DEFAULT_DAYS,
    val todayIso: String = "",
    val dayNumber: Int = 0,
    val portion: WirdPlan.Portion? = null,
    val pagesRead: Int = 0,
    val nextFireMillis: Long? = null,
    val planOver: Boolean = false,
) {
    val pagesLeft: Int get() = ((portion?.pages ?: 0) - pagesRead).coerceAtLeast(0)

    val finished: Boolean get() = portion != null && pagesLeft == 0

    val alarmTimeAr: String get() = WirdClock.labelAr(minuteOfDay)

    /** The share, said the way a person would say it. */
    val portionAr: String
        get() {
            val current = portion ?: return "انتهت خطة الورد."
            return "وردك اليوم: الصفحات " + ExtrasBNumbers.digits(current.fromPage) + " إلى " +
                ExtrasBNumbers.digits(current.toPage) + " (" +
                ExtrasBNumbers.digits(current.pages) + " صفحة)."
        }

    val progressAr: String
        get() = "قرأت " + ExtrasBNumbers.digits(pagesRead) + " من " +
            ExtrasBNumbers.digits(portion?.pages ?: 0) + " صفحة."

    val dayAr: String
        get() = if (planOver) "انتهت الخطة" else "اليوم " + ExtrasBNumbers.digits(dayNumber) +
            " من " + ExtrasBNumbers.digits(days)
}

/**
 * The rules the wird screen applies, kept out of the screen so they can be asserted.
 *
 * The day number comes from the start day, not from a counter that advances when the app opens:
 * a person who skips a day still has the same plan, and the plan does not silently lose a day's
 * pages because the phone was off.
 */
object WirdLogic {

    /** The state for [todayDayNumber], given the stored plan and today's reading. */
    fun state(
        enabled: Boolean,
        minuteOfDay: Int,
        days: Int,
        startDayNumber: Int,
        todayDayNumber: Int,
        pagesReadToday: Int,
        nextFireMillis: Long? = null,
    ): WirdState {
        val day = WirdPlan.dayOf(startDayNumber, todayDayNumber)
        val portion = WirdPlan.portion(day, days)
        val read = pagesReadToday.coerceIn(0, portion?.pages ?: 0)
        return WirdState(
            enabled = enabled,
            minuteOfDay = minuteOfDay,
            days = days,
            dayNumber = day.coerceAtLeast(1),
            portion = portion,
            pagesRead = read,
            nextFireMillis = nextFireMillis,
            planOver = portion == null,
        )
    }

    /** Marks [pages] more pages read today, never past the end of today's share. */
    fun read(state: WirdState, pages: Int): WirdState {
        val limit = state.portion?.pages ?: 0
        val next = (state.pagesRead + pages).coerceIn(0, limit)
        return state.copy(pagesRead = next)
    }

    /** The reminder's body: the pages, and what is left of them. */
    fun notificationBodyAr(state: WirdState): String {
        val portion = state.portion ?: return "أتممت خطة الورد."
        return "وردك اليوم الصفحات " + ExtrasBNumbers.digits(portion.fromPage) + " إلى " +
            ExtrasBNumbers.digits(portion.toPage) + "."
    }
}
