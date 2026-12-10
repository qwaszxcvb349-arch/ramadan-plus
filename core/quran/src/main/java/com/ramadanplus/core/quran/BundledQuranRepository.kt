package com.ramadanplus.core.quran

import android.content.Context

/**
 * Reads the Tanzil text and index that ship inside the APK. Loading is lazy and cached:
 * the reader screen asks for one surah, not for the whole mushaf.
 */
class BundledQuranRepository(context: Context) : QuranRepository {

    private val appContext = context.applicationContext

    private val quran: TanzilQuranText by lazy {
        val text = readAsset("quran/quran_uthmani.txt")
        val index = readAsset("quran/quran_index.tsv")
        TanzilQuranText.parse(text, index)
    }

    override fun surahs(): List<Surah> = quran.surahs

    override fun ayahs(surah: Int): List<Ayah> = quran.ayahs(surah)

    override fun ayah(surah: Int, ayah: Int): Ayah? = quran.ayah(surah, ayah)

    override fun search(query: String, limit: Int): List<Ayah> = quran.search(query, limit)

    override val ayahCount: Int get() = quran.ayahCount

    private fun readAsset(path: String): String =
        appContext.assets.open(path).bufferedReader(Charsets.UTF_8).use { it.readText() }
}
