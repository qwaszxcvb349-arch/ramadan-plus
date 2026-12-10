package com.ramadanplus.core.points

/**
 * "رجال الفجر" badges (Phase 8): 3, 7, 15 and 30 days of participation. A missed day never
 * removes a badge and never adds a penalty; the record is trust-based and the app says so.
 */
enum class FajrBadge(val days: Int, val titleAr: String) {
    Three(3, "وسام ٣ أيام"),
    Seven(7, "وسام ٧ أيام"),
    Fifteen(15, "وسام ١٥ يومًا"),
    Thirty(30, "وسام ٣٠ يومًا"),
}

object FajrBadges {

    /** Badges earned by a run of [consecutiveDays] recorded Fajr days. */
    fun forStreak(consecutiveDays: Int): List<FajrBadge> =
        FajrBadge.entries.filter { it.days <= consecutiveDays }

    /** The badge a run just crossed at [consecutiveDays], or null if this day crossed none. */
    fun newlyEarned(consecutiveDays: Int): FajrBadge? =
        FajrBadge.entries.firstOrNull { it.days == consecutiveDays }
}
