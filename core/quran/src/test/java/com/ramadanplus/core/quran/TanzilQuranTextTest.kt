package com.ramadanplus.core.quran

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.MessageDigest

/**
 * Integrity tests for the bundled Quran text. These run against the real Tanzil files
 * that ship in the APK (copied into src/test/resources), not against fixtures.
 */
class TanzilQuranTextTest {

    private val textBytes: ByteArray by lazy { resource("quran_uthmani.txt") }
    private val text: String by lazy { String(textBytes, Charsets.UTF_8) }
    private val index: String by lazy { String(resource("quran_index.tsv"), Charsets.UTF_8) }
    private val quran: TanzilQuranText by lazy { TanzilQuranText.parse(text, index) }

    private fun resource(name: String): ByteArray =
        checkNotNull(javaClass.classLoader?.getResourceAsStream(name)) { "missing test resource $name" }
            .use { it.readBytes() }

    @Test
    fun `bundle is 114 surahs and 6236 ayahs`() {
        assertEquals(114, quran.surahs.size)
        assertEquals(6236, quran.ayahCount)
        assertEquals(6236, quran.surahs.sumOf { it.ayahCount })
    }

    @Test
    fun `surah numbering is complete and in order`() {
        assertEquals((1..114).toList(), quran.surahs.map { it.number })
        assertTrue(quran.surahs.all { it.nameAr.isNotBlank() })
    }

    @Test
    fun `index ayah counts match the text for every surah`() {
        quran.surahs.forEach { surah ->
            assertEquals(
                "surah ${surah.number} (${surah.nameAr})",
                surah.ayahCount,
                quran.ayahs(surah.number).size,
            )
        }
    }

    @Test
    fun `known ayahs are exactly the Tanzil text`() {
        // These two constants were copied byte-for-byte out of the Tanzil file, never typed:
        // Arabic diacritics can be ordered differently by hand and that would be a silent change.
        assertEquals(
            "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ",
            quran.ayah(1, 1)?.text,
        )
        assertEquals(
            "مِنَ ٱلْجِنَّةِ وَٱلنَّاسِ",
            quran.ayah(114, 6)?.text,
        )
        assertEquals(7, quran.ayahs(1).size)
        assertEquals(286, quran.ayahs(2).size)
        assertNotNull(quran.ayah(2, 255))
        assertNull(quran.ayah(1, 8))
        assertNull(quran.ayah(115, 1))
    }

    @Test
    fun `no ayah is empty and every surah starts at ayah 1`() {
        quran.surahs.forEach { surah ->
            val ayahs = quran.ayahs(surah.number)
            assertTrue("surah ${surah.number} is empty", ayahs.isNotEmpty())
            assertEquals(1, ayahs.first().number)
            assertEquals(surah.ayahCount, ayahs.last().number)
            assertTrue("empty ayah in surah ${surah.number}", ayahs.none { it.text.isBlank() })
        }
    }

    @Test
    fun `bundled text is byte identical to Tanzil version 1_1`() {
        val digest = MessageDigest.getInstance("SHA-256").digest(textBytes)
        val hex = digest.joinToString("") { "%02x".format(it) }
        assertEquals(
            "text was modified: the Tanzil licence forbids changing the text",
            TANZIL_UTHMANI_V11_SHA256,
            hex,
        )
    }

    @Test
    fun `copyright block is preserved in the bundled file`() {
        assertTrue(text.contains("Tanzil Quran Text (Uthmani, Version 1.1)"))
        assertTrue(text.contains("License: Creative Commons Attribution 3.0"))
        assertTrue(text.contains("CHANGING IT IS NOT ALLOWED"))
    }

    @Test
    fun `search ignores diacritics and letter variants`() {
        val plain = quran.search("الرحمن", limit = 5)
        assertTrue("plain search found nothing", plain.isNotEmpty())
        assertTrue(plain.all { normalizeArabic(it.text).contains("الرحمن") })

        // Tanzil prints the basmala inside the first ayah of every surah except At-Tawbah,
        // so the search index drops that prefix and only the real basmala ayahs match.
        val phrase = quran.search("بسم الله الرحمن الرحيم", limit = 10)
        assertEquals(listOf(1 to 1, 27 to 30), phrase.map { it.surah to it.number })
    }

    @Test
    fun `source keeps the basmala inside the first ayah except At-Tawbah`() {
        assertTrue(
            normalizeArabic(quran.ayah(2, 1)!!.text)
                .startsWith(TanzilQuranText.BASMALA_NORMALIZED),
        )
        assertTrue(
            !normalizeArabic(quran.ayah(9, 1)!!.text)
                .startsWith(TanzilQuranText.BASMALA_NORMALIZED),
        )
        assertEquals(
            TanzilQuranText.BASMALA_NORMALIZED,
            normalizeArabic(quran.ayah(1, 1)!!.text).trim(),
        )
    }

    @Test
    fun `asset shipped in the APK is the same file the tests verify`() {
        val asset = java.io.File("src/main/assets/quran/quran_uthmani.txt")
        assertTrue("asset missing at " + asset.absolutePath, asset.exists())
        val hex = MessageDigest.getInstance("SHA-256").digest(asset.readBytes())
            .joinToString("") { "%02x".format(it) }
        assertEquals(TANZIL_UTHMANI_V11_SHA256, hex)
    }

    @Test
    fun `search on a rare word returns the right ayah`() {
        val results = quran.search("الوسواس", limit = 10)
        assertTrue(results.isNotEmpty())
        assertTrue(results.any { it.surah == 114 && it.number == 4 })
    }

    @Test
    fun `blank query returns nothing`() {
        assertTrue(quran.search("   ").isEmpty())
    }

    private companion object {
        /** SHA-256 of the Tanzil Uthmani v1.1 file as downloaded on 2026-12-10. */
        const val TANZIL_UTHMANI_V11_SHA256 =
            "bf4f57b968d03f4131c070b1e285da9be0e0a108a21c910e872801ca273312c8"
    }
}
