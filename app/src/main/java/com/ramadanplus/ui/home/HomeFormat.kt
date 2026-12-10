package com.ramadanplus.ui.home

import java.util.Calendar
import java.util.TimeZone

/**
 * The home screen's text formatting: Arabic-Indic digits, a 12-hour clock with ص/م, a countdown,
 * and the date line.
 *
 * Everything here is pure Java + Kotlin, no Android types, so the formats are pinned by unit tests
 * instead of being eyeballed on a device. Times are rendered in the caller's [TimeZone], which is
 * the device's zone in the app.
 */
object HomeFormat {

    private const val ARABIC_DIGITS = "٠١٢٣٤٥٦٧٨٩"

    /** Indexed by [Calendar.DAY_OF_WEEK], so position 0 is unused. */
    private val WEEKDAYS_AR = arrayOf(
        "", "الأحد", "الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت",
    )

    /** Indexed by [Calendar.MONTH] (0 = January). */
    private val MONTHS_AR = arrayOf(
        "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
        "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر",
    )

    /** Every Latin digit in [text] becomes its Arabic-Indic counterpart; other characters are kept. */
    fun digits(text: String): String = buildString(text.length) {
        text.forEach { character ->
            val index = character - '0'
            if (index in 0..9) append(ARABIC_DIGITS[index]) else append(character)
        }
    }

    fun arabicDigits(value: Int): String = digits(value.toString())

    /** "٥:٠٤ ص" - 12-hour clock, the way Egyptian timetables print it. */
    fun clock(epochMillis: Long, zone: TimeZone): String {
        val calendar = calendarAt(epochMillis, zone)
        val hourOfDay = calendar.get(Calendar.HOUR_OF_DAY)
        val hour = if (hourOfDay % 12 == 0) 12 else hourOfDay % 12
        val minute = calendar.get(Calendar.MINUTE)
        val suffix = if (hourOfDay < 12) "ص" else "م"
        val minuteText = digits(if (minute < 10) "0$minute" else minute.toString())
        return arabicDigits(hour) + ":" + minuteText + " " + suffix
    }

    /**
     * "بعد ٢ س ١٤ د" while more than an hour is left, "بعد ١٤ د ٣ ث" inside the last hour, and
     * "الآن" once the moment has arrived (or passed).
     */
    fun countdown(remainingMillis: Long): String {
        if (remainingMillis <= 0L) return "الآن"
        val totalSeconds = remainingMillis / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return when {
            hours > 0L -> "بعد ${arabicDigits(hours.toInt())} س ${arabicDigits(minutes.toInt())} د"
            minutes > 0L -> "بعد ${arabicDigits(minutes.toInt())} د ${arabicDigits(seconds.toInt())} ث"
            else -> "بعد ${arabicDigits(seconds.toInt())} ث"
        }
    }

    /** "الخميس ١٠ ديسمبر". The Hijri date is not printed here: the app has no calendar for it yet. */
    fun dateLine(epochMillis: Long, zone: TimeZone): String {
        val calendar = calendarAt(epochMillis, zone)
        val weekday = WEEKDAYS_AR[calendar.get(Calendar.DAY_OF_WEEK)]
        val month = MONTHS_AR[calendar.get(Calendar.MONTH)]
        return "$weekday ${arabicDigits(calendar.get(Calendar.DAY_OF_MONTH))} $month"
    }

    private fun calendarAt(epochMillis: Long, zone: TimeZone): Calendar =
        Calendar.getInstance(zone).apply { timeInMillis = epochMillis }
}
