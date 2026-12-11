package com.ramadanplus.ui.extras.surprise

import java.util.Calendar
import java.util.TimeZone

/** One ayah the surprise can land on: the reference only. The text is never written here. */
data class SurpriseAyah(val surah: Int, val ayah: Int) {
    val key: String get() = "$surah:$ayah"
}

/**
 * مفاجأة اليوم: which ayah today's card opens on, and when the card has already been opened.
 *
 * Two rules, both of them testable without a device:
 *
 * 1. **The text is never stored in this file.** The card holds references only and asks the
 *    bundled mushaf for the words, so a surprise can never print a verse that is not Tanzil's own
 *    text, and the reference on the card is checkable against the page it came from.
 * 2. **The draw is by day, not by call.** The same day gives the same ayah however many times the
 *    screen is rebuilt, and the next day gives a different one; a random draw would change under a
 *    recomposition and would let a person reroll the surprise by rotating the phone.
 *
 * Plain Kotlin (java.util only): no Android import.
 */
object DailySurprise {

    /**
     * The verses the card can open on.
     *
     * Chosen for Ramadan's own themes - mercy, patience, the Quran, spending, turning back - and
     * each one checked to exist in the shipped Tanzil text by `DailySurpriseTest`, which reads the
     * asset file rather than a copy of it. Adding a reference here is enough; no text is copied.
     */
    val references: List<SurpriseAyah> = listOf(
        SurpriseAyah(2, 185), // شهر رمضان الذي أنزل فيه القرآن
        SurpriseAyah(2, 186), // وإذا سألك عبادي عني فإني قريب
        SurpriseAyah(2, 152), // فاذكروني أذكركم
        SurpriseAyah(2, 153), // استعينوا بالصبر والصلاة
        SurpriseAyah(2, 201), // ربنا آتنا في الدنيا حسنة
        SurpriseAyah(2, 286), // لا يكلف الله نفسا إلا وسعها
        SurpriseAyah(3, 8),   // ربنا لا تزغ قلوبنا
        SurpriseAyah(3, 133), // وسارعوا إلى مغفرة من ربكم
        SurpriseAyah(3, 134), // الذين ينفقون في السراء والضراء
        SurpriseAyah(3, 200), // اصبروا وصابروا
        SurpriseAyah(4, 110), // ومن يعمل سوءا أو يظلم نفسه
        SurpriseAyah(7, 204), // وإذا قرئ القرآن فاستمعوا له
        SurpriseAyah(13, 28), // ألا بذكر الله تطمئن القلوب
        SurpriseAyah(16, 97), // من عمل صالحا من ذكر أو أنثى
        SurpriseAyah(17, 9),  // إن هذا القرآن يهدي للتي هي أقوم
        SurpriseAyah(20, 14), // أقم الصلاة لذكري
        SurpriseAyah(25, 70), // إلا من تاب وآمن وعمل عملا صالحا
        SurpriseAyah(29, 69), // والذين جاهدوا فينا لنهدينهم
        SurpriseAyah(33, 41), // اذكروا الله ذكرا كثيرا
        SurpriseAyah(36, 58), // سلام قولا من رب رحيم
        SurpriseAyah(39, 53), // لا تقنطوا من رحمة الله
        SurpriseAyah(40, 60), // ادعوني أستجب لكم
        SurpriseAyah(42, 25), // وهو الذي يقبل التوبة عن عباده
        SurpriseAyah(50, 16), // ونحن أقرب إليه من حبل الوريد
        SurpriseAyah(57, 16), // ألم يأن للذين آمنوا
        SurpriseAyah(66, 8),  // توبوا إلى الله توبة نصوحا
        SurpriseAyah(73, 20), // إن ربك يعلم أنك تقوم
        SurpriseAyah(76, 8),  // ويطعمون الطعام على حبه
        SurpriseAyah(94, 5),  // فإن مع العسر يسرا
        SurpriseAyah(103, 2), // إن الإنسان لفي خسر
    )

    /** The local calendar day of [nowMillis], as a `yyyy-MM-dd` key on the device's own clock. */
    fun dayKey(nowMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): String {
        val calendar = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
        return "%04d-%02d-%02d".format(
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH) + 1,
            calendar.get(Calendar.DAY_OF_MONTH),
        )
    }

    /**
     * The day's position, counted from the epoch so it advances by exactly one per calendar day.
     *
     * A negative value (a clock set before 1970) still lands inside the list: `floorMod` is used
     * rather than `%`, which in Kotlin keeps the sign of the left-hand side.
     */
    fun dayIndex(nowMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): Long {
        val calendar = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return Math.floorDiv(calendar.timeInMillis, 86_400_000L)
    }

    /** Today's ayah. Deterministic: the same day always draws the same one. */
    fun forDay(nowMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): SurpriseAyah {
        val index = Math.floorMod(dayIndex(nowMillis, timeZone), references.size.toLong()).toInt()
        return references[index]
    }

    /**
     * Whether the card has already been opened today.
     *
     * The surprise is one a day, so the reveal is not a thing to re-roll; the card stays readable
     * after it is opened, it just stops calling itself unopened.
     */
    fun isOpenedToday(lastOpenedKey: String?, todayKey: String): Boolean = lastOpenedKey == todayKey

    /** How many days in a row the card was opened, counting back from today. */
    fun openedStreak(openedDays: Set<String>, todayKey: String): Int {
        var count = 0
        var cursor = todayKey
        while (cursor in openedDays) {
            count += 1
            cursor = previousDay(cursor)
        }
        return count
    }

    fun previousDay(dateKey: String): String {
        val parts = dateKey.split('-')
        if (parts.size != 3) return dateKey
        val year = parts[0].toIntOrNull() ?: return dateKey
        val month = parts[1].toIntOrNull() ?: return dateKey
        val day = parts[2].toIntOrNull() ?: return dateKey
        val calendar = Calendar.getInstance().apply {
            clear()
            set(year, month - 1, day)
            add(Calendar.DAY_OF_MONTH, -1)
        }
        return dayKey(calendar.timeInMillis)
    }

    fun encodeOpenedDays(days: Set<String>): String = days.filter(::isDateKey).sorted().joinToString(",")

    fun decodeOpenedDays(raw: String?): Set<String> =
        raw.orEmpty().split(',').filter(::isDateKey).toSet()

    private fun isDateKey(value: String): Boolean =
        value.length == 10 && value[4] == '-' && value[7] == '-' &&
            value.replace("-", "").all { it in '0'..'9' }
}
