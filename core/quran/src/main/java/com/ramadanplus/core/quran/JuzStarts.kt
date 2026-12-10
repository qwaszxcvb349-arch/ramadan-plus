package com.ramadanplus.core.quran

/**
 * The 30 juz of the Madani mushaf: which ayah each one starts at.
 *
 * The division comes from Tanzil's Quran Metadata (v1.0, CC BY 3.0), the same source and licence as
 * the page division and the text this app already bundles, so it needs no account and works offline.
 */
class JuzStarts(private val starts: List<Pair<Int, Int>>) {

    val count: Int get() = starts.size

    /** Global ayah number (1..6236) each juz starts at. */
    private val startAyah: List<Int> = starts.map { (surah, ayah) -> SurahStarts.global(surah, ayah) }

    /** The first ayah of [juz], 1-based. */
    fun startOf(juz: Int): Pair<Int, Int> = starts[(juz - 1).coerceIn(0, starts.lastIndex)]

    /** The juz a surah:ayah sits in, 1-based. */
    fun juzOf(surah: Int, ayah: Int): Int {
        val global = SurahStarts.global(surah, ayah)
        val index = startAyah.indexOfLast { it <= global }
        return if (index < 0) 1 else index + 1
    }

    companion object {
        /** Reads the bundled division: one `sura aya` pair per line, `#` starts a comment. */
        fun parse(lines: List<String>): JuzStarts = JuzStarts(
            lines.map { it.trim() }
                .filter { it.isNotEmpty() && !it.startsWith("#") }
                .map { line ->
                    val parts = line.split(" ").filter { it.isNotBlank() }
                    require(parts.size >= 2) { "each line is a sura and an aya: $line" }
                    parts[0].toInt() to parts[1].toInt()
                },
        )
    }
}
