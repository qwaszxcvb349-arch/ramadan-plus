package com.ramadanplus.core.quran

/** One surah of the mushaf, as published in Tanzil's metadata. */
data class Surah(
    val number: Int,
    val nameAr: String,
    val nameTransliterated: String,
    val ayahCount: Int,
    val revelationType: String,
    val revelationOrder: Int,
)

/** One ayah. [text] is the Tanzil Uthmani text, never altered. */
data class Ayah(
    val surah: Int,
    val number: Int,
    val text: String,
)
