package com.ramadanplus.ui.home

/**
 * The four things the home screen reads, as interfaces. The home screen does not compute any of
 * them and does not store any of them: each one belongs to the part of the app that owns that data,
 * and that part implements the interface.
 *
 * Every getter returns null when no store is wired in. That is deliberate: null means "nothing is
 * connected yet" and the block says so, where a zero would be a number the user could believe.
 *
 * What implements each one today:
 *  - [PrayerTimesSource]: nothing yet. `:app` does not depend on `:core:prayer`, and there is no
 *    location/city store to compute a schedule for. Owner: the prayer-times and adhan streams.
 *  - [KhatmaProgressSource]: [DeviceKhatmaProgress], over the reading store the Quran screens
 *    already write (`com.ramadanplus.ui.quran.ReadingProgressStore`) and the bundled 604-page
 *    division.
 *  - [PointsSource]: nothing yet. `core:points` has the award rules and a pure ledger
 *    (`PointsEngine`) but nothing persists a ledger on the device. Owner: the worship loop.
 *  - [DeedSource]: nothing yet. `core:points` can pick a deed index per day
 *    (`RamadanDeedPlan`) but the deed texts and the Ramadan day calendar are not in the repo.
 *    Owner: the worship loop and whoever owns the Hijri/Ramadan calendar.
 */
sealed interface PrayerLookup {
    /** The next prayer still ahead today. */
    data class Upcoming(val prayer: UpcomingPrayer) : PrayerLookup

    /** Today's prayers are over; [fajrTomorrow] when the source can compute it. */
    data class DayComplete(val fajrTomorrow: UpcomingPrayer?) : PrayerLookup

    /** A schedule can be computed, but there are no coordinates yet. */
    data object NoLocation : PrayerLookup
}

fun interface PrayerTimesSource {
    /** The prayer situation at [nowMillis], or null when no prayer-times source is connected. */
    fun lookup(nowMillis: Long): PrayerLookup?
}

fun interface KhatmaProgressSource {
    /** How far the reader is through the mushaf, or null when no reading store is connected. */
    fun progress(): KhatmaProgress?
}

fun interface PointsSource {
    /** The ledger totals, or null when no points store is connected. */
    fun snapshot(): PointsSnapshot?
}

fun interface DeedSource {
    /** The deed chosen for the day [nowMillis] falls in, or null when no deed store is connected. */
    fun today(nowMillis: Long): DailyDeed?
}

/**
 * The supplications the home card may choose from, already narrowed to the season.
 *
 * The filtering rule lives in [HomeDuaChoice] and is pure; this interface only carries the result,
 * because reading the catalogue needs the APK's assets.
 */
fun interface DuaSource {
    /** The supplications that suit the day: [inRamadan], and whether it is one of [lastTenNights]. */
    fun pool(inRamadan: Boolean, lastTenNights: Boolean): List<DuaCard>
}

/**
 * Who the person is, as the server last confirmed it.
 *
 * Null means "nothing is known yet", never "no name": the home screen draws no profile block at all
 * in that case, rather than a placeholder that would read as a real account.
 */
/**
 * Today's remembrance, from the counters the adhkar screen already writes.
 *
 * Null means the store could not be read, never zero: the home tile is left out rather than showing
 * «٠ من ٧» to someone who has said four.
 */
fun interface AdhkarSource {
    fun today(): AdhkarCard?
}

/**
 * The day as the rule, with the next prayer's own line already resolved.
 *
 * Everything in it is arithmetic on the schedule the app computes for the alarm and the timetable -
 * the same five times - so the rule cannot disagree with the worship screen about when Dhuhr is.
 */
data class HomeDay(
    val rule: PrayerDayRule,
    /** The prayer still ahead, in the app's own Arabic, or null once the day's prayers are done. */
    val nextNameAr: String?,
    /** That prayer's printed time, `١١:٤٤`, or null when there is no next prayer today. */
    val nextTimeAr: String?,
    /** Its iqama line, drawn only when the iqama is known. */
    val nextIqamaAr: String?,
)

/** Today's rule at a moment, or null when no schedule can be computed (no coordinates yet). */
fun interface DayRuleSource {
    fun day(nowMillis: Long): HomeDay?
}

fun interface ProfileSource {
    fun profile(): ProfileCard?
}

/** Everything the home screen reads, in one place, so a test can swap any single one. */
data class HomeSources(
    val prayer: PrayerTimesSource,
    val khatma: KhatmaProgressSource,
    val points: PointsSource,
    val deed: DeedSource,
    val duas: DuaSource = DuaSource { _, _ -> emptyList() },
    val profile: ProfileSource = ProfileSource { null },
    val adhkar: AdhkarSource = AdhkarSource { null },
    /** The rule the home screen is built around. Null source means the hero card draws instead. */
    val dayRule: DayRuleSource = DayRuleSource { null },
) {
    companion object {
        /** Nothing connected: every block renders its "قيد التوصيل" line. */
        fun none(): HomeSources = HomeSources(
            prayer = PrayerTimesSource { null },
            khatma = KhatmaProgressSource { null },
            points = PointsSource { null },
            deed = DeedSource { null },
            duas = DuaSource { _, _ -> emptyList() },
            profile = ProfileSource { null },
            adhkar = AdhkarSource { null },
            dayRule = DayRuleSource { null },
        )
    }
}
