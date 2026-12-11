package com.ramadanplus.ui.extras.voice

/**
 * What the person said, turned into something the Quran search can act on.
 *
 * Three shapes only, because the screen draws three things: a verse they named, words to search
 * for, or nothing at all.
 */
sealed interface VoiceQuery {
    /** «سورة البقرة آية ٢٥٥» - or just «سورة يس», with no ayah. */
    data class Reference(val surah: Int, val ayah: Int?) : VoiceQuery

    /**
     * Anything else: the words are searched in the mushaf's own text.
     *
     * [query] is the normalised form the search matches against, and [spokenAr] is the phrase as it
     * was said. They are kept apart so the screen can show a person their own words back - «الصلاة»
     * and not the normaliser's «الصلاه» - while the search still ignores the diacritics.
     */
    data class Words(val query: String, val spokenAr: String) : VoiceQuery

    /** Nothing was said, or nothing survived normalisation. */
    data object Empty : VoiceQuery
}

/** The parts of a surah the parser needs. The screen passes the shipped index, not a copy. */
data class SurahName(val number: Int, val nameAr: String)

/**
 * The Arabic side of voice search: cleaning up what a speech recogniser returns, and reading a
 * spoken verse reference out of it.
 *
 * A recogniser returns unvocalised, sometimes hamza-less text, with the numbers spelled as digits
 * or as words. Two things follow, and both are rules here rather than in the screen:
 *
 * - matching ignores diacritics, tatweel, and the alef/ya/ta-marbuta variants, so «الفاتحه» finds
 *   «الفاتحة» and «ال عمران» finds «آل عمران»;
 * - the words that introduce a reference («سورة», «سوره», «آية», «ايه», «رقم», «الاية») are
 *   dropped before matching, so «سورة البقرة» and «البقرة» land on the same surah.
 *
 * Plain Kotlin: no Android import, no recogniser, no repository. The screen owns the recogniser;
 * this file owns what to do with its answer.
 */
object VoiceSearchLogic {

    /** The words that introduce a surah name in speech. */
    private val SURAH_MARKERS = listOf("سورة", "سوره", "سورت")

    /** The words that introduce an ayah number. */
    private val AYAH_MARKERS = listOf("ايه", "آيه", "اية", "آية", "الايه", "الآية", "رقم", "ايت", "آيت")

    /**
     * Command words a person says in front of the query: «ابحث لي عن ...». Only ever dropped from
     * the start, because «من» and «في» are words of the Quran itself and a query that begins with
     * one of them is a query, not a command.
     */
    private val LEADING_FILLER = listOf("ابحث", "ابحثي", "قل", "قولي", "لي", "عن", "please")

    /**
     * Drops diacritics and tatweel, unifies the letter variants, turns Arabic-Indic digits into
     * ASCII ones and collapses runs of space. Case is lowered for the Latin the recogniser may
     * return inside an Arabic sentence.
     */
    fun normalize(input: String): String {
        val out = StringBuilder(input.length)
        for (character in input) {
            when {
                character in '\u0610'..'\u061A' -> Unit
                character in '\u064B'..'\u065F' -> Unit
                character == '\u0670' || character == '\u0640' -> Unit
                character in '\u06D6'..'\u06ED' -> Unit
                character == 'أ' || character == 'إ' || character == 'آ' || character == 'ٱ' ||
                    character == 'ٲ' || character == 'ٳ' -> out.append('ا')
                character == 'ى' -> out.append('ي')
                character == 'ؤ' -> out.append('و')
                character == 'ئ' -> out.append('ي')
                character == 'ة' -> out.append('ه')
                character in '٠'..'٩' -> out.append('0' + (character - '٠'))
                character in '۰'..'۹' -> out.append('0' + (character - '۰'))
                character.isWhitespace() -> out.append(' ')
                else -> out.append(character.lowercaseChar())
            }
        }
        return out.toString().split(' ').filter { it.isNotEmpty() }.joinToString(" ")
    }

    /**
     * Reads a spoken phrase.
     *
     * The reference wins when it can be resolved against the shipped surah names: a person who says
     * «سورة البقرة» wants the surah, not a search for the word البقرة. When the name matches
     * nothing, the whole phrase becomes a search rather than an error - a recogniser mishearing a
     * surah name should still find the words that were heard.
     */
    fun parse(spoken: String, surahs: List<SurahName>): VoiceQuery {
        val normalized = normalize(spoken)
        if (normalized.isEmpty()) return VoiceQuery.Empty

        val tokens = normalized.split(' ').filter { it.isNotEmpty() }
        val saidSurah = tokens.any { token -> token in SURAH_MARKERS }
        val withoutMarkers = tokens.filterNot { token -> token in SURAH_MARKERS }
        val words = withoutMarkers.dropWhile { token -> token in LEADING_FILLER }
        if (words.isEmpty()) return VoiceQuery.Empty

        val joined = words.joinToString(" ")

        // The whole phrase is a surah name: «البقرة», «يس», «آل عمران». No marker needed.
        exactSurah(joined, surahs)?.let { return VoiceQuery.Reference(it.number, null) }

        // «سورة ...»: the marker is what makes a name inside a longer phrase a reference, so a
        // search for the basmala's words («الرحمن الرحيم») is not read as surah الرحمن.
        if (saidSurah) {
            matchSurah(joined, surahs)?.let { surah ->
                return VoiceQuery.Reference(surah.number, ayahAfter(words, surah.nameAr))
            }
        }

        return VoiceQuery.Words(query = joined, spokenAr = spoken.trim())
    }

    /** The surah whose name is exactly this phrase, if any. */
    private fun exactSurah(phrase: String, surahs: List<SurahName>): SurahName? =
        surahs.firstOrNull { normalize(it.nameAr) == phrase }

    /** The longest surah name that appears in the phrase, so «آل عمران» beats «عمران». */
    private fun matchSurah(phrase: String, surahs: List<SurahName>): SurahName? {
        val byLength = surahs.sortedByDescending { normalize(it.nameAr).length }
        for (surah in byLength) {
            val name = normalize(surah.nameAr)
            if (name.isEmpty()) continue
            if (phrase == name || phrase.startsWith("$name ") || phrase.endsWith(" $name")) return surah
        }
        return null
    }

    /**
     * The ayah number said after the surah name, if one was said.
     *
     * Read from the tokens that follow the name, because a number inside a name («آل عمران» has
     * none, but «سورة ٥» does) must not be taken from the name itself.
     */
    private fun ayahAfter(tokens: List<String>, nameAr: String): Int? {
        val name = normalize(nameAr).split(' ')
        val start = tokens.indexOfFirst { token -> token == name.first() }
        if (start < 0) return null
        val rest = tokens.drop(start + name.size)
        val withoutMarkers = rest.filterNot { token -> AYAH_MARKERS.any { marker -> token == marker } }
        for (token in withoutMarkers) {
            val digits = token.filter { it in '0'..'9' }
            if (digits.isNotEmpty()) return digits.toIntOrNull()?.takeIf { it > 0 }
        }
        return null
    }

    /** What the screen says when the search found nothing, in his words. */
    fun noResultsAr(query: String): String = "لم أجد «$query» في نص المصحف."

    /** What the screen says before anything was said. */
    const val HINT_AR = "قل: سورة البقرة آية ٢٥٥، أو قل كلمة من الآية."

    /** The prompt the recogniser is given, so it expects Arabic and returns one answer. */
    const val RECOGNIZER_PROMPT_AR = "قل اسم سورة أو كلمة من آية"
}
