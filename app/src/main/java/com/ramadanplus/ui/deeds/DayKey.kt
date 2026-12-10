package com.ramadanplus.ui.deeds

/**
 * One local calendar day, counted in whole days since 1970-01-01.
 *
 * The day is a single number everywhere it is used: the deed of the day, the ledger entry, the
 * Fajr record and the stored snapshot all speak in this number. That is what makes a day rollover
 * a change of view rather than a migration: nothing has to be rewritten at midnight, and a record
 * written yesterday cannot silently land on today.
 *
 * java.time is deliberately not used. `app/build.gradle.kts` sets minSdk 24 and does not enable
 * core library desugaring, so `java.time.LocalDate` would throw on a 24 or 25 device. The
 * conversions below are the standard civil-from-days / days-from-civil pair, and are unit tested
 * against dates checked outside the app.
 *
 * The caller supplies the UTC offset in force at the instant being converted, from
 * `java.util.TimeZone.getDefault().getOffset(epochMillis)`. Because the offset is looked up per
 * instant, a daylight-saving change is handled by the caller and never cached here.
 */
data class DayKey(val ordinal: Long) : Comparable<DayKey> {

    override fun compareTo(other: DayKey): Int = ordinal.compareTo(other.ordinal)

    fun plusDays(days: Int): DayKey = DayKey(ordinal + days)

    fun next(): DayKey = plusDays(1)

    fun previous(): DayKey = plusDays(-1)

    /** The Arabic weekday name, for the header of the screen. */
    fun weekdayAr(): String =
        WEEKDAYS_AR[Math.floorMod(ordinal + 4L, 7L).toInt()]

    /**
     * yyyy-mm-dd. This is for people to read and for evidence in a report; storage uses
     * [ordinal], so nothing depends on parsing this back.
     */
    fun iso(): String {
        val year = year()
        val month = month()
        val day = dayOfMonth()
        return buildString {
            append(year.toString().padStart(4, '0'))
            append('-')
            append(month.toString().padStart(2, '0'))
            append('-')
            append(day.toString().padStart(2, '0'))
        }
    }

    fun year(): Int = civilOf(ordinal).first

    fun month(): Int = civilOf(ordinal).second

    fun dayOfMonth(): Int = civilOf(ordinal).third

    override fun toString(): String = iso()

    companion object {
        const val MILLIS_PER_DAY: Long = 86_400_000L

        private val WEEKDAYS_AR = listOf(
            "الأحد", "الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت",
        )

        /** The local day that contains [epochMillis], given the offset in force at that instant. */
        fun of(epochMillis: Long, zoneOffsetMillis: Int): DayKey =
            DayKey(Math.floorDiv(epochMillis + zoneOffsetMillis, MILLIS_PER_DAY))

        /** Milliseconds from [epochMillis] to the next local midnight. */
        fun millisUntilNextDay(epochMillis: Long, zoneOffsetMillis: Int): Long {
            val into = Math.floorMod(epochMillis + zoneOffsetMillis, MILLIS_PER_DAY)
            return MILLIS_PER_DAY - into
        }

        private fun civilOf(epochDay: Long): Triple<Int, Int, Int> {
            // Howard Hinnant's civil_from_days, shifted so the era starts on 0000-03-01.
            val z = epochDay + 719_468L
            val era = Math.floorDiv(z, 146_097L)
            val dayOfEra = z - era * 146_097L
            val yearOfEra = (dayOfEra - dayOfEra / 1_460L + dayOfEra / 36_524L - dayOfEra / 146_096L) / 365L
            val year = yearOfEra + era * 400L
            val dayOfYear = dayOfEra - (365L * yearOfEra + yearOfEra / 4L - yearOfEra / 100L)
            val monthPrime = (5L * dayOfYear + 2L) / 153L
            val day = dayOfYear - (153L * monthPrime + 2L) / 5L + 1L
            val month = if (monthPrime < 10L) monthPrime + 3L else monthPrime - 9L
            val civilYear = if (month <= 2L) year + 1L else year
            return Triple(civilYear.toInt(), month.toInt(), day.toInt())
        }
    }
}
