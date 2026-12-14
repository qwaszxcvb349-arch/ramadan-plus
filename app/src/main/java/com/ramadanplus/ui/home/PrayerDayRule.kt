package com.ramadanplus.ui.home

/**
 * The 24-hour rule the home screen is built around: the five prayers as dots along a day, the
 * moment the person is in as a tick between them, and the stretch already lived in the accent.
 *
 * Everything here is arithmetic on times the app already computes; nothing is fetched, guessed or
 * rounded to a nicer number. The composable that draws it takes [PrayerDayRule] and does no maths of
 * its own, so the geometry can be tested without a screen.
 */
data class PrayerDayRule(
    /** The day's prayers in order, each with its minute of the day. Sunrise is not a prayer and is not here. */
    val slots: List<PrayerSlot>,
    /** Where the person is now, as a minute of the day, already clamped to the day. */
    val nowMinute: Int,
) {

    /** Where a minute of the day sits on the rule: 0 at midnight, 1 at the next midnight. */
    fun fractionOf(minute: Int): Float = (minute.coerceIn(0, MINUTES_IN_DAY) / MINUTES_IN_DAY.toFloat())

    /** Where the current moment sits. */
    val nowFraction: Float get() = fractionOf(nowMinute)

    /**
     * How many of the day's prayers have passed, which is how much of the rule is drawn in the
     * accent colour: the stretch from the first prayer to now, not from midnight.
     */
    val elapsedFraction: Float
        get() {
            val first = slots.firstOrNull() ?: return 0f
            if (nowMinute <= first.minuteOfDay) return 0f
            return fractionOf(nowMinute) - fractionOf(first.minuteOfDay)
        }

    /** The prayer the person is waiting for, or null once the day's prayers are done. */
    val next: PrayerSlot? get() = slots.firstOrNull { it.minuteOfDay > nowMinute }

    /** The prayer whose time has most recently passed, or null before the first one. */
    val lastPassed: PrayerSlot? get() = slots.lastOrNull { it.minuteOfDay <= nowMinute }

    companion object {
        const val MINUTES_IN_DAY = 24 * 60

        /**
         * A rule from the day's times.
         *
         * [times] is name and minute of the day in the order they occur; a time outside the day is
         * clamped rather than wrapped, because a wrapped time would draw a prayer at the wrong end
         * of the rule and a person would read it as a wrong time. Duplicates are kept: two prayers
         * at the same minute are a fact about that day, not an error to hide.
         */
        fun of(times: List<Pair<String, Int>>, nowMinute: Int): PrayerDayRule = PrayerDayRule(
            slots = times.map { (name, minute) ->
                PrayerSlot(name = name, minuteOfDay = minute.coerceIn(0, MINUTES_IN_DAY))
            }.sortedBy { it.minuteOfDay },
            nowMinute = nowMinute.coerceIn(0, MINUTES_IN_DAY),
        )
    }
}

/** One prayer on the rule: its name as the app writes it, and its minute of the day. */
data class PrayerSlot(val name: String, val minuteOfDay: Int) {

    /** Where this prayer sits on the rule. */
    val fraction: Float get() = minuteOfDay / PrayerDayRule.MINUTES_IN_DAY.toFloat()

    /** `١١:٤٥` from a minute of the day, in the app's Arabic-Indic digits. */
    val clockAr: String
        get() {
            val hour = minuteOfDay / 60
            val minute = minuteOfDay % 60
            // arabicDigits takes an Int; the padding is done on the number, not on a string, so a
            // leading zero survives the conversion.
            return HomeFormat.arabicDigits(hour).padStart(2, '٠') + ":" +
                HomeFormat.arabicDigits(minute).padStart(2, '٠')
        }
}
