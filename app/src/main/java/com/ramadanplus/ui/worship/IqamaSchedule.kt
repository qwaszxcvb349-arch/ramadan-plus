package com.ramadanplus.ui.worship

import android.content.Context
import com.ramadanplus.core.prayer.PrayerName
import com.ramadanplus.core.prayer.PrayerSchedule

/**
 * How long after the adhan each prayer's iqama stands up.
 *
 * The adhan time is astronomy and the app computes it. The iqama is a decision each mosque makes,
 * so these are starting values that the person can change per prayer, not a claim about what any
 * particular mosque does. They follow the gaps Egyptian mosques commonly use; the screen says so
 * and lets every one of them be edited.
 *
 * Sunrise has no iqama: it is a time, not a prayer, so [minutesFor] answers null for it and the
 * screen shows nothing rather than a number that means nothing.
 */
data class IqamaOffsets(
    val fajr: Int = DEFAULT_FAJR,
    val dhuhr: Int = DEFAULT_DHUHR,
    val asr: Int = DEFAULT_ASR,
    val maghrib: Int = DEFAULT_MAGHRIB,
    val isha: Int = DEFAULT_ISHA,
) {

    fun minutesFor(name: PrayerName): Int? = when (name) {
        PrayerName.FAJR -> fajr
        PrayerName.DHUHR -> dhuhr
        PrayerName.ASR -> asr
        PrayerName.MAGHRIB -> maghrib
        PrayerName.ISHA -> isha
        PrayerName.SUNRISE -> null
    }

    /** A copy with one prayer's gap changed, kept inside [MIN_MINUTES]..[MAX_MINUTES]. */
    fun with(name: PrayerName, minutes: Int): IqamaOffsets {
        val safe = minutes.coerceIn(MIN_MINUTES, MAX_MINUTES)
        return when (name) {
            PrayerName.FAJR -> copy(fajr = safe)
            PrayerName.DHUHR -> copy(dhuhr = safe)
            PrayerName.ASR -> copy(asr = safe)
            PrayerName.MAGHRIB -> copy(maghrib = safe)
            PrayerName.ISHA -> copy(isha = safe)
            PrayerName.SUNRISE -> this
        }
    }

    companion object {
        const val MIN_MINUTES = 0
        const val MAX_MINUTES = 60
        const val STEP_MINUTES = 5

        const val DEFAULT_FAJR = 20
        const val DEFAULT_DHUHR = 10
        const val DEFAULT_ASR = 10
        const val DEFAULT_MAGHRIB = 5
        const val DEFAULT_ISHA = 10

        val DEFAULT = IqamaOffsets()
    }
}

/** The moment the iqama stands for a prayer that was called at [prayerMillis]. */
fun iqamaMillis(prayerMillis: Long, offsetMinutes: Int): Long =
    // From the printed prayer time, not the raw instant: the row shows "الظهر ١١:٤٤ · الإقامة ١١:٥٤",
    // and an iqama computed from 11:43:05 would print 11:53 beside a prayer printed 11:44. The iqama
    // therefore moves with the minute the person actually reads.
    roundUpToMinute(prayerMillis) +
        offsetMinutes.coerceIn(IqamaOffsets.MIN_MINUTES, IqamaOffsets.MAX_MINUTES) * 60_000L

data class IqamaMoment(val name: PrayerName, val atMillis: Long)

/**
 * The next iqama still ahead of [nowMillis], or null when there is none.
 *
 * Same shape as the next adhan: the first prayer whose iqama has not passed yet, sunrise skipped,
 * and after Isha the answer comes from tomorrow's Fajr. Keeping the two on the same rule means the
 * card cannot say "next: Isha" while the countdown points at Fajr.
 */
fun nextIqama(
    today: PrayerSchedule,
    tomorrow: PrayerSchedule,
    offsets: IqamaOffsets,
    nowMillis: Long,
): IqamaMoment? {
    for (prayer in today.all()) {
        if (prayer.name == PrayerName.SUNRISE) continue
        val offset = offsets.minutesFor(prayer.name) ?: continue
        val at = iqamaMillis(prayer.epochMillis, offset)
        if (at > nowMillis) return IqamaMoment(prayer.name, at)
    }
    val fajr = tomorrow.all().firstOrNull { it.name == PrayerName.FAJR } ?: return null
    val offset = offsets.minutesFor(PrayerName.FAJR) ?: return null
    return IqamaMoment(PrayerName.FAJR, iqamaMillis(fajr.epochMillis, offset))
}

/** The person's iqama gaps, kept on the device beside the rest of their choices. */
class IqamaStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("worship_iqama", Context.MODE_PRIVATE)

    fun offsets(): IqamaOffsets = IqamaOffsets(
        fajr = prefs.getInt(KEY_FAJR, IqamaOffsets.DEFAULT_FAJR),
        dhuhr = prefs.getInt(KEY_DHUHR, IqamaOffsets.DEFAULT_DHUHR),
        asr = prefs.getInt(KEY_ASR, IqamaOffsets.DEFAULT_ASR),
        maghrib = prefs.getInt(KEY_MAGHRIB, IqamaOffsets.DEFAULT_MAGHRIB),
        isha = prefs.getInt(KEY_ISHA, IqamaOffsets.DEFAULT_ISHA),
    )

    fun save(offsets: IqamaOffsets) {
        prefs.edit()
            .putInt(KEY_FAJR, offsets.fajr.coerceIn(IqamaOffsets.MIN_MINUTES, IqamaOffsets.MAX_MINUTES))
            .putInt(KEY_DHUHR, offsets.dhuhr.coerceIn(IqamaOffsets.MIN_MINUTES, IqamaOffsets.MAX_MINUTES))
            .putInt(KEY_ASR, offsets.asr.coerceIn(IqamaOffsets.MIN_MINUTES, IqamaOffsets.MAX_MINUTES))
            .putInt(KEY_MAGHRIB, offsets.maghrib.coerceIn(IqamaOffsets.MIN_MINUTES, IqamaOffsets.MAX_MINUTES))
            .putInt(KEY_ISHA, offsets.isha.coerceIn(IqamaOffsets.MIN_MINUTES, IqamaOffsets.MAX_MINUTES))
            .apply()
    }

    private companion object {
        const val KEY_FAJR = "iqama_fajr"
        const val KEY_DHUHR = "iqama_dhuhr"
        const val KEY_ASR = "iqama_asr"
        const val KEY_MAGHRIB = "iqama_maghrib"
        const val KEY_ISHA = "iqama_isha"
    }
}
