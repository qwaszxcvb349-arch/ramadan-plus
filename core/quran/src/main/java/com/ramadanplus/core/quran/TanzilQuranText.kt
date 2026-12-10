package com.ramadanplus.core.quran

/**
 * Parses the Tanzil Quran text (Uthmani, version 1.1) and the Tanzil surah index.
 *
 * The text is used verbatim: Tanzil's licence allows copying and distributing the text
 * but forbids changing it, so this class never rewrites, trims inside, or re-orders an ayah.
 * Comment lines (`#`, which carry the copyright block at the end of the file) are skipped.
 */
class TanzilQuranText private constructor(
    val surahs: List<Surah>,
    private val ayahsBySurah: Map<Int, List<Ayah>>,
) {
    val ayahCount: Int = ayahsBySurah.values.sumOf { it.size }

    fun ayahs(surah: Int): List<Ayah> = ayahsBySurah[surah].orEmpty()

    fun ayah(surah: Int, ayah: Int): Ayah? =
        ayahsBySurah[surah]?.firstOrNull { it.number == ayah }

    fun surah(number: Int): Surah? = surahs.firstOrNull { it.number == number }

    /**
     * Search that ignores Arabic diacritics and common letter variants, so a reader can
     * type "الرحمن" and find "ٱلرَّحْمَٰنِ". Results keep the original Uthmani text.
     */
    fun search(query: String, limit: Int = 50): List<Ayah> {
        val needle = normalizeArabic(query).trim()
        if (needle.isEmpty()) return emptyList()
        val results = mutableListOf<Ayah>()
        for ((ayah, haystack) in searchIndex) {
            if (haystack.contains(needle)) {
                results += ayah
                if (results.size >= limit) return results
            }
        }
        return results
    }

    /**
     * Matching index. Tanzil publishes the basmala at the start of the first ayah of every
     * surah except At-Tawbah (and as ayah 1 of Al-Fatiha), so a search for the basmala would
     * otherwise match a hundred ayahs. The basmala prefix is dropped from the *search copy*
     * only; [Ayah.text] is never altered.
     */
    private val searchIndex: List<Pair<Ayah, String>> by lazy {
        buildList {
            for (surah in surahs) {
                for (ayah in ayahsBySurah[surah.number].orEmpty()) {
                    val normalized = normalizeArabic(ayah.text)
                    val stripped = stripLeadingBasmala(normalized)
                    // Al-Fatiha's first ayah *is* the basmala; keep it searchable.
                    add(ayah to stripped.ifEmpty { normalized })
                }
            }
        }
    }

    private fun stripLeadingBasmala(normalized: String): String =
        if (normalized.startsWith(BASMALA_NORMALIZED)) {
            normalized.removePrefix(BASMALA_NORMALIZED).trimStart()
        } else {
            normalized
        }

    companion object {
        /** The basmala with diacritics and letter variants folded, i.e. what [normalizeArabic] returns for it. */
        internal const val BASMALA_NORMALIZED = "بسم الله الرحمن الرحيم"

        private const val AYAH_SEPARATOR = '|'

        fun parse(text: String, index: String): TanzilQuranText {
            val surahs = parseIndex(index)
            val bySurah = LinkedHashMap<Int, MutableList<Ayah>>()
            for (rawLine in text.lineSequence()) {
                val line = rawLine.trimEnd('\r')
                if (line.isEmpty() || line.startsWith("#")) continue
                val firstSep = line.indexOf(AYAH_SEPARATOR)
                if (firstSep <= 0) continue
                val secondSep = line.indexOf(AYAH_SEPARATOR, firstSep + 1)
                if (secondSep <= firstSep) continue
                val surah = line.substring(0, firstSep).toIntOrNull() ?: continue
                val ayah = line.substring(firstSep + 1, secondSep).toIntOrNull() ?: continue
                val ayahText = line.substring(secondSep + 1)
                if (ayahText.isEmpty()) continue
                bySurah.getOrPut(surah) { mutableListOf() } += Ayah(surah, ayah, ayahText)
            }
            return TanzilQuranText(surahs, bySurah)
        }

        private fun parseIndex(index: String): List<Surah> =
            index.lineSequence()
                .map { it.trimEnd('\r') }
                .filter { it.isNotBlank() && !it.startsWith("#") }
                .mapNotNull { line ->
                    val parts = line.split('\t')
                    if (parts.size < 6) return@mapNotNull null
                    val number = parts[0].toIntOrNull() ?: return@mapNotNull null
                    val ayahCount = parts[3].toIntOrNull() ?: return@mapNotNull null
                    val order = parts[5].toIntOrNull() ?: return@mapNotNull null
                    Surah(
                        number = number,
                        nameAr = parts[1],
                        nameTransliterated = parts[2],
                        ayahCount = ayahCount,
                        revelationType = parts[4],
                        revelationOrder = order,
                    )
                }
                .sortedBy { it.number }
                .toList()
    }
}

/**
 * Folds the text down to what a reader would type: no harakat, no tatweel, and the
 * common letter variants unified. Only used for matching; displayed text is untouched.
 */
internal fun normalizeArabic(input: String): String {
    val out = StringBuilder(input.length)
    for (ch in input) {
        when {
            ch in '\u0610'..'\u061A' -> Unit
            ch in '\u064B'..'\u065F' -> Unit
            ch == '\u0670' || ch == '\u0640' -> Unit
            ch in '\u06D6'..'\u06ED' -> Unit
            ch == 'أ' || ch == 'إ' || ch == 'آ' || ch == 'ٱ' || ch == 'ٲ' || ch == 'ٳ' -> out.append('ا')
            ch == 'ى' -> out.append('ي')
            ch == 'ؤ' -> out.append('و')
            ch == 'ئ' -> out.append('ي')
            ch == 'ة' -> out.append('ه')
            else -> out.append(ch)
        }
    }
    return out.toString()
}
