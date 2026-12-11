package com.ramadanplus.ui.extras.organiser

import com.ramadanplus.core.prayer.PrayerSchedule
import java.util.Calendar
import java.util.TimeZone

/**
 * One line of the organiser's daily plan.
 *
 * [id] is what the stored day state holds, so renaming [titleAr] never loses a tick.
 */
data class OrganiserItem(
    val id: String,
    val titleAr: String,
    /** The one line under the title that says what the item means, in his words where they exist. */
    val hintAr: String,
)

/** One day's ticks. [dateKey] is `yyyy-MM-dd` on the device's clock, never a UTC day number. */
data class OrganiserDay(
    val dateKey: String,
    val done: Set<String> = emptySet(),
)

/**
 * The Ramadan organiser's plan, its day arithmetic and its storage format.
 *
 * The plan is a checklist, not a schedule engine: it says what the day holds, and the two times it
 * can know - السحور and الإفطار - are handed in from the same prayer schedule the prayer screen and
 * the adhan alarm use, so the organiser cannot name a different Maghrib than the alarm rings at.
 *
 * Plain Kotlin (java.util only): no Android import, so the plan, the rollover and the streak are
 * covered by a JVM test.
 */
object RamadanOrganiser {

    /**
     * Seven items, the same seven every day of the month.
     *
     * Nothing here is a ruling and nothing is a promise about reward: they are the acts the day is
     * built around, and the screen says so. The two that depend on a time (السحور, الإفطار) are
     * marked so the screen can show the time beside them instead of the hint.
     */
    val items: List<OrganiserItem> = listOf(
        OrganiserItem(
            id = "suhoor",
            titleAr = "السحور",
            hintAr = "قبل الفجر، وينتهي بوقته",
        ),
        OrganiserItem(
            id = "fajr",
            titleAr = "الفجر في وقته",
            hintAr = "أول ما يبدأ به اليوم",
        ),
        OrganiserItem(
            id = "wird",
            titleAr = "ورد القرآن",
            hintAr = "صفحات اليوم من الختمة",
        ),
        OrganiserItem(
            id = "dhikr",
            titleAr = "أذكار الصباح والمساء",
            hintAr = "من الأذكار في تبويب العبادات",
        ),
        OrganiserItem(
            id = "sadaqah",
            titleAr = "صدقة",
            hintAr = "ولو قليلة",
        ),
        OrganiserItem(
            id = "iftar",
            titleAr = "الإفطار",
            hintAr = "عند المغرب",
        ),
        OrganiserItem(
            id = "qiyam",
            titleAr = "قيام الليل",
            hintAr = "ما تيسر بعده",
        ),
    )

    /** The two items that carry a time from the prayer schedule, and the item they belong to. */
    const val SUHOOR_ITEM = "suhoor"
    const val IFTAR_ITEM = "iftar"

    /**
     * How long before Fajr the suhoor time is placed.
     *
     * The sunnah is to delay the suhoor, so the time shown is the *end* of it, and the person sets
     * how early it starts by when they get up - the number is a lead for the reminder line, not a
     * claim about a religious boundary.
     */
    const val SUHOOR_LEAD_MINUTES = 30

    fun dayKey(nowMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): String {
        val calendar = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
        val year = calendar.get(Calendar.YEAR)
        val month = calendar.get(Calendar.MONTH) + 1
        val day = calendar.get(Calendar.DAY_OF_MONTH)
        return "%04d-%02d-%02d".format(year, month, day)
    }

    /** Today's day, emptied when the stored one belongs to an earlier day. */
    fun forDay(dateKey: String, stored: OrganiserDay?): OrganiserDay =
        if (stored != null && stored.dateKey == dateKey) {
            OrganiserDay(dateKey, stored.done.filter { id -> items.any { it.id == id } }.toSet())
        } else {
            OrganiserDay(dateKey)
        }

    fun toggle(day: OrganiserDay, itemId: String): OrganiserDay {
        if (items.none { it.id == itemId }) return day
        val done = if (itemId in day.done) day.done - itemId else day.done + itemId
        return day.copy(done = done)
    }

    fun doneCount(day: OrganiserDay): Int = day.done.count { id -> items.any { it.id == id } }

    fun total(): Int = items.size

    fun isComplete(day: OrganiserDay): Boolean = doneCount(day) == items.size

    /**
     * Consecutive complete days ending at [todayKey] or the day before it.
     *
     * A day that is not finished yet must not break the run: at noon today is incomplete, and
     * calling yesterday's streak zero until tonight would be telling the person they lost something
     * they still hold. The run is counted back from yesterday when today is not complete.
     */
    fun streakDays(completeDays: Set<String>, todayKey: String, timeZone: TimeZone = TimeZone.getDefault()): Int {
        val start = if (todayKey in completeDays) todayKey else previousDay(todayKey, timeZone)
        var count = 0
        var cursor = start
        while (cursor in completeDays) {
            count += 1
            cursor = previousDay(cursor, timeZone)
        }
        return count
    }

    /** The `yyyy-MM-dd` before [dateKey], on the calendar, so a DST day cannot skip or repeat one. */
    fun previousDay(dateKey: String, timeZone: TimeZone = TimeZone.getDefault()): String {
        val parts = dateKey.split('-')
        if (parts.size != 3) return dateKey
        val year = parts[0].toIntOrNull() ?: return dateKey
        val month = parts[1].toIntOrNull() ?: return dateKey
        val day = parts[2].toIntOrNull() ?: return dateKey
        val calendar = Calendar.getInstance(timeZone).apply {
            clear()
            set(year, month - 1, day)
            add(Calendar.DAY_OF_MONTH, -1)
        }
        return dayKey(calendar.timeInMillis, timeZone)
    }

    /**
     * السحور's time: Fajr minus [leadMinutes], and الإفطار's: Maghrib.
     *
     * Both come from the schedule the rest of the app uses, so the organiser and the adhan can
     * never disagree about the same evening.
     */
    fun suhoorMillis(schedule: PrayerSchedule, leadMinutes: Int = SUHOOR_LEAD_MINUTES): Long =
        schedule.fajr - leadMinutes.coerceAtLeast(0) * 60_000L

    fun iftarMillis(schedule: PrayerSchedule): Long = schedule.maghrib

    fun encode(day: OrganiserDay): String =
        day.dateKey + "|" + day.done.filter { id -> items.any { it.id == id } }.sorted().joinToString(",")

    fun decode(raw: String?): OrganiserDay? {
        if (raw.isNullOrBlank()) return null
        val key = raw.substringBefore('|')
        if (!isDateKey(key)) return null
        val done = raw.substringAfter('|', "")
            .split(',')
            .filter { id -> items.any { it.id == id } }
            .toSet()
        return OrganiserDay(key, done)
    }

    /** The days the person finished, as one stored string: `2026-03-01,2026-03-02`. */
    fun encodeCompleteDays(days: Set<String>): String = days.filter(::isDateKey).sorted().joinToString(",")

    fun decodeCompleteDays(raw: String?): Set<String> =
        raw.orEmpty().split(',').filter(::isDateKey).toSet()

    private fun isDateKey(value: String): Boolean =
        value.length == 10 && value[4] == '-' && value[7] == '-' &&
            value.replace("-", "").all { it in '0'..'9' }
}
