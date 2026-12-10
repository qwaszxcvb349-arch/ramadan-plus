package com.ramadanplus.core.quran

/**
 * The app's only way to reach Quran content. Bundled today; a download-on-demand or
 * server-backed implementation can replace it without touching a screen.
 */
interface QuranRepository {
    fun surahs(): List<Surah>
    fun ayahs(surah: Int): List<Ayah>
    fun ayah(surah: Int, ayah: Int): Ayah?
    fun search(query: String, limit: Int = 50): List<Ayah>
    val ayahCount: Int
}
