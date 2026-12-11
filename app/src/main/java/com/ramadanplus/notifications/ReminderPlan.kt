package com.ramadanplus.notifications

/**
 * What a reminder counts from, and how far from it.
 *
 * Every reminder the prompt asks for is either a distance from a prayer or a clock time. Keeping
 * that as data rather than as seven pieces of code is what makes the times editable: changing the
 * suhoor reminder is changing one number, not editing a scheduler.
 */
enum class ReminderAnchor {
    /** Before Fajr, by a negative offset. */
    Fajr,

    /** At Maghrib, for iftar. */
    Maghrib,

    /** After Asr, for the evening adhkar. */
    Asr,

    /** A clock time the person picks, for the wird and the daily deed. */
    Clock,
}

data class ReminderSchedule(
    val kind: NotificationKind,
    val anchor: ReminderAnchor,
    /** Minutes from the anchor: negative is before it, positive after. Ignored for [ReminderAnchor.Clock]. */
    val offsetMinutes: Int = 0,
    /** Minutes after midnight, for [ReminderAnchor.Clock]. */
    val clockMinuteOfDay: Int = 0,
)

/**
 * The defaults that ship, every one of them editable on screen.
 *
 * None of these is a religious ruling. They are the times a person would otherwise set by hand on
 * the first day, chosen so the app is useful before anyone opens the settings, and changeable
 * because the right answer differs by household.
 */
object ReminderDefaults {

    val all: List<ReminderSchedule> = listOf(
        ReminderSchedule(NotificationKind.Suhoor, ReminderAnchor.Fajr, offsetMinutes = -60),
        ReminderSchedule(NotificationKind.Imsak, ReminderAnchor.Fajr, offsetMinutes = -10),
        ReminderSchedule(NotificationKind.Iftar, ReminderAnchor.Maghrib, offsetMinutes = 0),
        ReminderSchedule(NotificationKind.Adhkar, ReminderAnchor.Fajr, offsetMinutes = 30),
        ReminderSchedule(NotificationKind.Wird, ReminderAnchor.Clock, clockMinuteOfDay = 21 * 60),
        ReminderSchedule(NotificationKind.Fajr, ReminderAnchor.Fajr, offsetMinutes = -20),
        ReminderSchedule(NotificationKind.DailyDeed, ReminderAnchor.Clock, clockMinuteOfDay = 19 * 60),
    )

    fun of(kind: NotificationKind): ReminderSchedule? = all.firstOrNull { it.kind == kind }
}

/**
 * When a reminder should fire, and whether it should fire today at all.
 *
 * The rule that matters, and the one that annoys people when it is wrong: a reminder never fires
 * for a time that has already passed today. Turning on the iftar reminder at nine at night must not
 * produce an iftar notification for a meal that already happened.
 */
object ReminderPlanner {

    sealed interface Result {
        /** Fire at this moment. */
        data class At(val epochMillis: Long) : Result

        /** The time already passed today, so nothing is scheduled and nothing is shown. */
        data object AlreadyPassed : Result

        /** The anchor prayer time is not known (no location yet), so the reminder cannot be placed. */
        data object NoAnchor : Result
    }

    /**
     * [anchorMillis] is today's time for the anchor prayer, or null when it is not known. [nowMillis]
     * and [zone] are passed in rather than read, so a test can place itself at any moment.
     */
    fun next(
        schedule: ReminderSchedule,
        anchorMillis: Long?,
        nowMillis: Long,
        zoneOffsetMillis: Int,
        rollForward: Boolean = false,
    ): Result {
        val fireAt = when (schedule.anchor) {
            ReminderAnchor.Clock -> {
                val dayStart = Math.floorDiv(nowMillis + zoneOffsetMillis, DAY_MILLIS) * DAY_MILLIS -
                    zoneOffsetMillis
                dayStart + schedule.clockMinuteOfDay * MINUTE_MILLIS
            }
            else -> {
                val anchor = anchorMillis ?: return Result.NoAnchor
                anchor + schedule.offsetMinutes * MINUTE_MILLIS
            }
        }
        if (fireAt > nowMillis) return Result.At(fireAt)
        // A meal reminder is the one kind that must still exist after its moment has gone: a phone
        // opened at noon has to be holding tomorrow's suhoor, not nothing. Everything else stays
        // silent rather than ringing for a time that has passed.
        if (rollForward) return Result.At(fireAt + DAY_MILLIS)
        return Result.AlreadyPassed
    }

    private const val MINUTE_MILLIS = 60_000L
    private const val DAY_MILLIS = 86_400_000L
}
