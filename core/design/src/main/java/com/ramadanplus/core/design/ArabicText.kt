package com.ramadanplus.core.design

/**
 * The ornaments the Quran screens already draw, as text.
 *
 * These are strings rather than composables because two of the three live inside a running
 * paragraph, where a separate composable cannot sit. Keeping them here means the whole app marks an
 * ayah the same way, and that the hard-won detail below is not rediscovered per screen.
 *
 * No Compose type is touched here, so every rule below is asserted in a plain JVM test.
 */
object ArabicText {

    private const val ARABIC_INDIC_ZERO = '\u0660'

    /**
     * A number in Arabic-Indic digits, so it reads as a number in the mushaf rather than a Latin
     * one. Negative values keep a plain minus sign in front.
     */
    fun digits(number: Int): String {
        val magnitude = if (number < 0) -number.toLong() else number.toLong()
        val sign = if (number < 0) "-" else ""
        return sign + magnitude.toString().map { digit -> ARABIC_INDIC_ZERO + (digit - '0') }.joinToString("")
    }

    /**
     * The ayah-end mark: one U+06DD ARABIC END OF AYAH, then the number in Arabic-Indic digits.
     *
     * Exactly one medallion character, and the number as plain digits. The printed page drew a
     * double circle once because the marker was put in front of digits that a font already frames;
     * when the font draws the ring itself, pass the digits alone. [Medallion] is the same rule the
     * other way round: it draws the ring, so its text must not carry U+06DD.
     */
    fun ayahMarker(number: Int): String = "\u06DD" + digits(number)

    /**
     * The basmala's ornate brackets, U+FD3F ORNATE LEFT PARENTHESIS and U+FD3E ORNATE RIGHT
     * PARENTHESIS, with the text between them and one space each side.
     */
    fun inOrnateBrackets(text: String): String = "\uFD3F $text \uFD3E"
}

/**
 * [text] wrapped in a left-to-right isolate.
 *
 * Inside an Arabic paragraph the bidi algorithm is free to reorder a run like "0 / 1" into "1 / 0",
 * which turns a tap counter into a wrong number rather than a cosmetic glitch. Anything that is a
 * number with a separator in it goes through here.
 */
fun isolated(text: String): String = "\u2066$text\u2069"
