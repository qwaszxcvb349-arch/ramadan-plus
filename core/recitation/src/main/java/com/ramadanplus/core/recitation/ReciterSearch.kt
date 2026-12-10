package com.ramadanplus.core.recitation

/**
 * Search over the reciter list for people who know these names in Arabic, not in Latin script.
 *
 * Both the query and the name are folded first, so أ/إ/آ match ا, ى matches ي, ة matches ه,
 * and diacritics are ignored. That is what makes "ايمن سويد" find "أيمن سويد".
 */
object ReciterSearch {

    fun matches(reciter: Reciter, query: String): Boolean {
        val needle = fold(query)
        if (needle.isBlank()) return true
        return fold(reciter.nameArabic).contains(needle) ||
            (reciter.countryArabic?.let { fold(it).contains(needle) } ?: false)
    }

    fun filter(reciters: List<Reciter>, query: String): List<Reciter> =
        reciters.filter { matches(it, query) }

    fun fold(text: String): String = buildString {
        for (char in text) {
            when (char) {
                in '\u064B'..'\u0652', '\u0670', in '\u06D6'..'\u06ED', '\u0640' -> Unit
                'أ', 'إ', 'آ', 'ٱ' -> append('ا')
                'ى' -> append('ي')
                'ة' -> append('ه')
                'ؤ' -> append('و')
                'ئ' -> append('ي')
                else -> append(char)
            }
        }
    }.trim()
}
