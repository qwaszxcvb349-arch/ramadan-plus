package com.ramadanplus.core.quran

/**
 * Where each surah starts in the continuous ayah numbering (1..6236).
 *
 * This is the one copy of the ayah counts in the app. The recitation module's `SURAH_START_AYAH`
 * and `globalAyahNumber` read from here rather than keeping their own table, because two tables
 * that must agree are one table and one bug waiting to happen.
 */
object SurahStarts {

    /** Ayah count of each surah, in order. */
    private val counts = intArrayOf(
        7, 286, 200, 176, 120, 165, 206, 75, 129, 109, 123, 111, 43, 52, 99, 128, 111, 110, 98, 135,
        112, 78, 118, 64, 77, 227, 93, 88, 69, 60, 34, 30, 73, 54, 45, 83, 182, 88, 75, 85, 54, 53,
        89, 59, 37, 35, 38, 29, 18, 45, 60, 49, 62, 55, 78, 96, 29, 22, 24, 13, 14, 11, 11, 18, 12,
        12, 30, 52, 52, 44, 28, 28, 20, 56, 40, 31, 50, 40, 46, 42, 29, 19, 36, 25, 22, 17, 19, 26,
        30, 20, 15, 21, 11, 8, 8, 19, 5, 8, 8, 11, 11, 8, 3, 9, 5, 4, 7, 3, 6, 3, 5, 4, 5, 6,
    )

    /** Total ayahs in the Quran. */
    const val TOTAL_AYAHS: Int = 6236

    /** First global ayah number of each surah: index 0 is Al-Fatiha's 1. */
    val firstAyah: IntArray = IntArray(counts.size) { i ->
        if (i == 0) 1 else 1 + counts.take(i).sum()
    }

    /** Global ayah number (1..6236) for a surah and an ayah inside it. */
    fun global(surah: Int, ayah: Int): Int = firstAyah[surah - 1] + ayah - 1

    /** The surah:ayah a global ayah number belongs to. */
    fun surahAyah(globalAyah: Int): Pair<Int, Int> {
        val clamped = globalAyah.coerceIn(1, TOTAL_AYAHS)
        val surahIndex = firstAyah.indexOfLast { it <= clamped }
        return (surahIndex + 1) to (clamped - firstAyah[surahIndex] + 1)
    }
}
