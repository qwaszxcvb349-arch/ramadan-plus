package com.ramadanplus.core.quran

/**
 * The 604-page Madani division of the mushaf: which ayah each page starts at.
 *
 * The division comes from Tanzil's Quran Metadata (v1.0, CC BY 3.0), the same licence as the text
 * this app already bundles, so it needs no account and works offline. It gives exact page
 * boundaries - every page starts on a real ayah - but not the printed mushaf's line breaks inside a
 * page: those exist only in Quran Foundation's per-word layout data, which their terms do not allow
 * us to bundle. The page view lays its own lines and says so; the division is the real one.
 */
class MushafPages(private val pageStarts: List<Pair<Int, Int>>) {

    val pageCount: Int get() = pageStarts.size

    /** Global ayah number (1..6236) each page starts at. */
    private val startAyah: List<Int> = pageStarts.map { (surah, ayah) -> SurahStarts.global(surah, ayah) }

    /** The 1-based page a surah:ayah sits on. */
    fun pageOf(surah: Int, ayah: Int): Int {
        val global = SurahStarts.global(surah, ayah)
        val index = startAyah.indexOfLast { it <= global }
        return if (index < 0) 1 else index + 1
    }

    /** The first and last ayah on a page, as surah:ayah pairs. */
    fun rangeOf(page: Int): Pair<Pair<Int, Int>, Pair<Int, Int>> {
        val index = (page - 1).coerceIn(0, pageStarts.lastIndex)
        val start = pageStarts[index]
        val nextStart = if (index + 1 < pageStarts.size) startAyah[index + 1] else TOTAL_AYAHS + 1
        return start to globalToSurahAyah(nextStart - 1)
    }

    companion object {
        const val TOTAL_AYAHS: Int = SurahStarts.TOTAL_AYAHS

        /** Reads the bundled division: one `sura aya` pair per line, `#` starts a comment. */
        fun parse(lines: List<String>): MushafPages {
            val starts = lines.map { it.trim() }
                .filter { it.isNotEmpty() && !it.startsWith("#") }
                .map { line ->
                    val parts = line.split(' ')
                    require(parts.size == 2) { "expected 'sura aya', got: $line" }
                    parts[0].toInt() to parts[1].toInt()
                }
            require(starts.size == 604) { "expected 604 pages, got ${starts.size}" }
            return MushafPages(starts)
        }
    }
}

/** The surah:ayah a global ayah number (1..6236) belongs to. */
fun globalToSurahAyah(global: Int): Pair<Int, Int> = SurahStarts.surahAyah(global)
