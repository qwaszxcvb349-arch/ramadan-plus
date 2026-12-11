package com.ramadanplus.ui.adhkar

import com.ramadanplus.core.design.ArabicText

/**
 * The words and figures the adhkar screen puts on screen.
 *
 * Here rather than inline in the composable so the counting and the numerals can be checked on the
 * JVM: a counter that reads "3 / 3" in Latin digits is wrong in an Arabic screen, and so is a
 * completed dhikr that still says "عدّ".
 */
object AdhkarFormat {

    /** The counter button's own text: the count so far, or that the dhikr is finished. */
    fun counterLabel(count: Int, repeat: Int, done: Boolean): String =
        if (done) "تمّ" else "عدّ " + com.ramadanplus.core.design.isolated(
            "${ArabicText.digits(count)} / ${ArabicText.digits(repeat)}",
        )

    /** How many of the session's adhkar are finished, in Arabic-Indic digits. */
    fun doneLabel(done: Int, total: Int): String =
        "${ArabicText.digits(done)} من ${ArabicText.digits(total)}"

    /** Taps taken against the session's whole count, under the progress bar. */
    fun tapsLabel(taps: Int, totalTaps: Int): String =
        "${ArabicText.digits(taps)} من ${ArabicText.digits(totalTaps)} عدّة"

    /** The line under the wording: whose hadith the words come from. */
    fun referenceLabel(reference: String): String = "المصدر: $reference"

    /**
     * What a screen reader and the on-device checks hear for a counter button. The title is in it
     * because "عدّ" alone appears twenty-odd times on the screen and says nothing about which dhikr
     * it counts.
     */
    fun counterDescription(title: String): String = "عدّ $title"

    /** The heading of the finished-session card. */
    fun sessionCompleteTitle(sessionTitle: String): String = "تمّت $sessionTitle"
}
