package com.ramadanplus.ui.worship

import java.util.TimeZone

/** A Hijri (Islamic) date as the screen prints it: 1448-07-02. */
data class HijriDate(val year: Int, val month: Int, val day: Int)

/**
 * The Hijri date above the prayer times, computed on the device with no network.
 *
 * The month lengths below are the Umm al-Qura calendar's own table, not an arithmetic
 * approximation. An arithmetic Islamic calendar (the "tabular" one every tutorial shows) drifts by
 * a day or two from the dates people actually see, and on this screen that would put the wrong day
 * in front of someone working out whether Ramadan has started.
 *
 * Provenance: the table was generated on 2026-12-11 from the `islamic-umalqura` chronology in
 * OpenJDK 17 (`java.time.chrono.HijrahChronology`, whose calendar type is `islamic-umalqura`), one
 * character per month for 1430-1470 AH, '1' for a 30-day month and '0' for a 29-day month. The unit
 * tests walk every one of the 14,529 days in that range and compare this table against that same
 * chronology, so the table cannot quietly disagree with the source it came from.
 *
 * What this is not: a religious ruling. Umm al-Qura is the calendar Saudi Arabia publishes; Egypt's
 * Dar al-Ifta announces its own date by sighting, so a one-day difference against the announcement
 * is possible and is not a bug in the table. Outside 1430-1470 AH the screen shows no Hijri date at
 * all rather than a guessed one.
 */
object HijriCalendar {

    const val FIRST_YEAR = 1430
    const val LAST_YEAR = 1470

    /** Epoch day (days since 1970-01-01) of 1 Muharram 1430 AH. */
    private const val ANCHOR_EPOCH_DAY = 14_242L

    private const val MILLIS_PER_DAY = 86_400_000L
    private const val MONTHS_PER_YEAR = 12

    /** One character per month from 1430-01 to 1470-12: '1' is 30 days, '0' is 29. */
    private const val MONTH_LENGTHS =
        "011001010101011010101001011101010100101101101010010101101100101010101101010101010101101100101001" +
        "101110010010101110101001010111010100101011011010010101011010101010101011010110010101011101001001" +
        "011101100100101110101010010110110101001010110110101001010110111001001101101100100101101101010010" +
        "101101101010010110101101001010101110100100101111010010010111011001001011011010100101011010101100" +
        "101011010110010101011101010010011101101001001101110100010110110110010101010110101010010110110101" +
        "001011011010"

    /** Days covered by [MONTH_LENGTHS], so a date past the table is refused instead of clamped. */
    private val TOTAL_DAYS: Int =
        MONTH_LENGTHS.count { it == '1' } * 30 + MONTH_LENGTHS.count { it == '0' } * 29

    /**
     * The day a moment falls on, as an epoch day, in [timeZone].
     *
     * Not `millis / 86_400_000`: that answers in UTC and would roll the date over at the wrong
     * hour for anyone east or west of Greenwich, which includes every reader of this app.
     */
    fun epochDayOf(epochMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): Long =
        Math.floorDiv(epochMillis + timeZone.getOffset(epochMillis), MILLIS_PER_DAY)

    /** The Hijri date of an epoch day, or null when it falls outside the table's range. */
    fun fromEpochDay(epochDay: Long): HijriDate? {
        var remaining = epochDay - ANCHOR_EPOCH_DAY
        if (remaining < 0 || remaining >= TOTAL_DAYS) return null
        for (index in MONTH_LENGTHS.indices) {
            val length = if (MONTH_LENGTHS[index] == '1') 30 else 29
            if (remaining < length) {
                return HijriDate(
                    year = FIRST_YEAR + index / MONTHS_PER_YEAR,
                    month = index % MONTHS_PER_YEAR + 1,
                    day = remaining.toInt() + 1,
                )
            }
            remaining -= length
        }
        return null
    }

    /** The Hijri date of a moment in [timeZone], or null outside the table's range. */
    fun of(epochMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): HijriDate? =
        fromEpochDay(epochDayOf(epochMillis, timeZone))

    /**
     * How many days [month] of [year] has, or null when the month is outside the table.
     *
     * Read by walking the table rather than by a formula: a month is 29 or 30 days and which one is
     * exactly what the table is for.
     */
    fun monthLength(year: Int, month: Int): Int? {
        val limit = ANCHOR_EPOCH_DAY + TOTAL_DAYS
        var day = ANCHOR_EPOCH_DAY
        var start: Long? = null
        while (day < limit) {
            val date = fromEpochDay(day) ?: return null
            if (date.year == year && date.month == month && date.day == 1) {
                start = day
                break
            }
            day++
        }
        val first = start ?: return null
        var length = 0
        var cursor = first
        while (cursor < limit) {
            val date = fromEpochDay(cursor) ?: break
            if (date.year != year || date.month != month) break
            length++
            cursor++
        }
        return length.takeIf { it > 0 }
    }
}

/** The twelve month names as they are written in Egypt and the rest of the Arab world. */
object HijriMonths {

    fun arabic(month: Int): String = when (month) {
        1 -> "محرم"
        2 -> "صفر"
        3 -> "ربيع الأول"
        4 -> "ربيع الآخر"
        5 -> "جمادى الأولى"
        6 -> "جمادى الآخرة"
        7 -> "رجب"
        8 -> "شعبان"
        9 -> "رمضان"
        10 -> "شوال"
        11 -> "ذو القعدة"
        12 -> "ذو الحجة"
        else -> ""
    }

    /** Ramadan, so the screen can say how it is going without another calendar lookup. */
    const val RAMADAN = 9

    /** Shawwal, the month after Ramadan: the one the Laylat al-Qadr scan has to run past. */
    const val SHAWWAL = 10
}

/**
 * "٢ رجب ١٤٤٨ هـ" - the day and the year in Arabic-Indic digits, the month by its Arabic name.
 *
 * Arabic-Indic digits are their own bidi class and read left to right inside the Arabic run, so
 * nothing here needs isolating: the numbers cannot be reordered against the words around them.
 */
fun formatHijri(date: HijriDate): String {
    val month = HijriMonths.arabic(date.month)
    val day = arabicDigits(date.day)
    val year = arabicDigits(date.year)
    return if (month.isEmpty()) "$day $year هـ" else "$day $month $year هـ"
}
