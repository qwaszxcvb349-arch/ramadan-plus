package com.ramadanplus.ui.calendar

import com.ramadanplus.ui.worship.HijriDate
import com.ramadanplus.ui.worship.HijriMonths

/**
 * The last ten nights of Ramadan, and the odd ones among them.
 *
 * This is arithmetic on the Hijri date the app already computes, not a religious ruling: which night
 * is Laylat al-Qadr is not something an app can know. The screen says that in words, and these
 * functions only answer "is this day in the last ten" and "is it an odd night", which the calendar
 * does answer.
 */
object RamadanNights {

    /** The first night of the last ten: 21 Ramadan. */
    const val FIRST_OF_LAST_TEN = 21

    fun isLastTenNights(date: HijriDate): Boolean =
        date.month == HijriMonths.RAMADAN && date.day >= FIRST_OF_LAST_TEN

    fun isOddNight(date: HijriDate): Boolean =
        isLastTenNights(date) && date.day % 2 == 1

    /** Every night of the last ten for [year], from 21 Ramadan to the end of the month. */
    fun lastTenNights(year: Int, ramadanLength: Int): List<HijriDate> =
        (FIRST_OF_LAST_TEN..ramadanLength).map { HijriDate(year, HijriMonths.RAMADAN, it) }

    /** The odd nights of the last ten: 21, 23, 25, 27 and 29 (and 30 when the month is 30 days). */
    fun oddNights(year: Int, ramadanLength: Int): List<HijriDate> =
        lastTenNights(year, ramadanLength).filter { isOddNight(it) }

    /** "ليلة ٢٧" - a night by its number, in the digits the rest of the app uses. */
    fun nightLabelAr(day: Int): String = "ليلة " + ArabicDigits.of(day.toLong())
}

/**
 * Arabic-Indic digits, the same ones the Hijri date and the points use.
 *
 * A local copy rather than a dependency on the design module's formatter, because this file is
 * plain Kotlin that a JVM test can run without Compose on the classpath.
 */
object ArabicDigits {
    private val EASTERN = charArrayOf('٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩')

    fun of(value: Long): String = of(value.toString())

    /**
     * Maps the digits of an already-formatted string, keeping its leading zeros.
     *
     * Money needs this: 5 piastres is "٠٫٠٥", and reading the "05" back through a Long would print
     * "٥" and turn five piastres into fifty.
     */
    fun of(text: String): String = buildString {
        for (character in text) {
            append(if (character in '0'..'9') EASTERN[character - '0'] else character)
        }
    }
}

/**
 * Zakat al-Fitr: the household count times the amount per person.
 *
 * The amount per person is the one thing this app must not invent. It is announced locally, it
 * changes every year, and a wrong number here is a wrong act of worship. So the person enters the
 * amount their own authority announced and the app multiplies - it never ships a default, and it
 * refuses to compute anything until a real amount is typed.
 */
object ZakatAlFitr {

    const val MAX_PEOPLE = 50

    /** The most a household can be, and the largest amount per person the field accepts, in minor units. */
    const val MAX_PER_PERSON_MINOR = 100_000_00L

    sealed interface Result {
        data class Total(val minor: Long) : Result
        data object NoAmount : Result
        data class Invalid(val reasonAr: String) : Result
    }

    /**
     * Parses what the person typed: digits, and the Arabic decimal separator, and nothing else.
     *
     * Arabic-Indic digits (٠-٩) and their Persian cousins (۰-۹) are digits, not letters. An Arabic
     * keyboard produces them by default, so refusing them meant a person typing the amount his own
     * authority announced saw nothing calculated at all - which is the defect this fixes.
     */
    fun parseAmountMinor(text: String): Long? {
        val cleaned = normalizeDigits(text.trim())
            .replace('٫', '.')
            .replace(",", "")
            .replace("\u066C", "")
        if (cleaned.isEmpty()) return null
        if (cleaned.any { it !in '0'..'9' && it != '.' }) return null
        val parts = cleaned.split('.')
        if (parts.size > 2) return null
        val whole = parts[0].ifEmpty { "0" }.toLongOrNull() ?: return null
        val fraction = if (parts.size == 2) parts[1].padEnd(2, '0').take(2) else "00"
        val cents = fraction.toLongOrNull() ?: return null
        return whole * 100 + cents
    }

    /** Arabic-Indic and Persian digits to ASCII, so one parser reads every keyboard. */
    fun normalizeDigits(text: String): String = buildString {
        for (character in text) {
            when (character) {
                in '\u0660'..'\u0669' -> append('0' + (character - '\u0660'))
                in '\u06F0'..'\u06F9' -> append('0' + (character - '\u06F0'))
                else -> append(character)
            }
        }
    }

    fun total(people: Int, perPersonMinor: Long?): Result = when {
        perPersonMinor == null || perPersonMinor <= 0 -> Result.NoAmount
        people < 1 -> Result.Invalid("حدد عدد الأفراد أولًا.")
        people > MAX_PEOPLE -> Result.Invalid("العدد أكبر من الحد اللي التطبيق بيحسبه.")
        perPersonMinor > MAX_PER_PERSON_MINOR -> Result.Invalid("المبلغ للفرد أكبر من أي مبلغ معروف. راجع الرقم.")
        else -> Result.Total(people * perPersonMinor)
    }

    /** "٤ × ٣٥٫٠٠ = ١٤٠٫٠٠" - the sum shown as the multiplication it is, so it can be checked. */
    fun breakdownAr(people: Int, perPersonMinor: Long, totalMinor: Long): String =
        ArabicDigits.of(people.toLong()) + " × " + moneyAr(perPersonMinor) + " = " + moneyAr(totalMinor)

    /** Minor units as a person writes money: two decimals, Arabic-Indic digits, Arabic separator. */
    fun moneyAr(minor: Long): String {
        val whole = minor / 100
        val cents = (minor % 100).toString().padStart(2, '0')
        return ArabicDigits.of(whole) + "٫" + ArabicDigits.of(cents)
    }
}
