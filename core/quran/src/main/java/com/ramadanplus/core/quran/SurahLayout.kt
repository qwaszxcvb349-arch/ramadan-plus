package com.ramadanplus.core.quran

/**
 * Where the Basmala belongs in the reader.
 *
 * In the Hafs count the Basmala is ayah 1 of Al-Fatiha, and it is not a numbered ayah anywhere
 * else. Tanzil nevertheless prints it at the head of the first ayah of every surah except
 * At-Tawbah. The reader shows it once, as a centred header line above the flowing text, so it has
 * to be taken out of the text that flows - otherwise it appears twice, and on Al-Fatiha it would
 * appear as a numbered ayah as well.
 */
object SurahLayout {

    /** At-Tawbah is the one surah with no Basmala at all. */
    const val SURAH_WITHOUT_BASMALA = 9

    /**
     * The Basmala to show as a header, or null when the surah has none.
     *
     * [canonicalBasmala] is the Basmala as the bundled text spells it, taken from Al-Fatiha 1:1,
     * so the header is byte-for-byte the same text and never a hand-typed copy.
     */
    fun headerBasmala(surah: Int, ayahs: List<Ayah>, canonicalBasmala: String): String? = when {
        surah == SURAH_WITHOUT_BASMALA -> null
        surah == 1 -> ayahs.firstOrNull()?.text
        else -> {
            val first = ayahs.firstOrNull()?.text ?: return null
            basmalaPrefix(first, canonicalBasmala)
        }
    }

    /**
     * The ayahs that flow as running text.
     *
     * Al-Fatiha loses ayah 1, because that ayah is the Basmala and is already the header; the rest
     * keep their own numbers (2 to 7). Other surahs keep every ayah, with the Basmala prefix
     * removed from the first one. At-Tawbah is returned untouched.
     */
    /**
     * The Basmala as this surah's first ayah actually spells it, or null if it does not start
     * with one.
     *
     * A plain prefix check is not enough: At-Tin and Al-Qadr print the Basmala with a shadda on
     * the ba (بِّسم), so the letters match while the marks do not. The comparison therefore ignores
     * diacritics, and the text that is returned keeps this surah's own spelling.
     */
    private fun basmalaPrefix(firstAyah: String, canonicalBasmala: String): String? {
        if (canonicalBasmala.isEmpty() || firstAyah.length < canonicalBasmala.length) return null
        if (firstAyah.startsWith(canonicalBasmala)) return canonicalBasmala
        val head = firstAyah.substring(0, canonicalBasmala.length)
        return if (fold(head) == fold(canonicalBasmala)) head else null
    }

    /** Drops the marks that vary between printings, so the letters can be compared. */
    private fun fold(text: String): String = text.filter { char ->
        char !in '\u064B'..'\u0652' && char != '\u0670' && char != '\u0640'
    }

    fun flowAyahs(surah: Int, ayahs: List<Ayah>, canonicalBasmala: String): List<Ayah> = when {
        surah == SURAH_WITHOUT_BASMALA -> ayahs
        surah == 1 -> ayahs.drop(1)
        else -> {
            val first = ayahs.firstOrNull() ?: return emptyList()
            val prefix = basmalaPrefix(first.text, canonicalBasmala) ?: return ayahs
            listOf(first.copy(text = first.text.substring(prefix.length).trimStart())) + ayahs.drop(1)
        }
    }
}
