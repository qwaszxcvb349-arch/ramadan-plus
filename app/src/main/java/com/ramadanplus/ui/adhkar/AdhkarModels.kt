package com.ramadanplus.ui.adhkar

/**
 * The two times of day the adhkar belong to.
 *
 * [MORNING] covers 04:00 to 11:59 local time and [EVENING] covers the rest, which is the split
 * the book itself uses («إذا أصبحَ» / «إذا أمسى»). The hour is only a default: the reader can
 * switch, because someone who wakes at noon still says the morning adhkar.
 */
enum class AdhkarTime(val key: String, val titleAr: String) {
    MORNING("morning", "أذكار الصباح"),
    EVENING("evening", "أذكار المساء"),

    /**
     * The remembrance said after every obligatory prayer. It is not a time of day - it belongs to
     * the prayer that has just finished - so [forHour] never returns it and the reader picks it.
     */
    POST_PRAYER("after_prayer", "أذكار بعد الصلاة"),
    ;

    companion object {
        fun forHour(hourOfDay: Int): AdhkarTime =
            if (hourOfDay in 4..11) MORNING else EVENING

        fun fromKey(key: String): AdhkarTime? = entries.firstOrNull { it.key == key }
    }
}

/**
 * One dhikr, as it is printed in حصن المسلم: the wording, how many times it is said, and the
 * hadith reference the book gives for it.
 *
 * [text] is the morning wording (or the only wording, for the items that do not change). When the
 * book gives a separate evening wording, [eveningText] holds it and [eveningQuote] holds the
 * footnote sentence the evening wording was taken from, so the substitution is checkable.
 */
data class Dhikr(
    val order: Int,
    val id: String,
    val times: Set<AdhkarTime>,
    val repeat: Int,
    val title: String,
    val reference: String,
    val note: String,
    val printedRepeat: String,
    val sourcePage: Int,
    val text: String,
    val eveningText: String?,
    val eveningQuote: String,
) {
    fun inTime(time: AdhkarTime): Boolean = time in times

    fun textFor(time: AdhkarTime): String =
        if (time == AdhkarTime.EVENING && eveningText != null) eveningText else text
}
