package com.ramadanplus.core.quran

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The Basmala must appear exactly once per surah, as a header line, and never inside the flowing
 * text. These tests use the real bundled Tanzil text, so a change in the text or in the layout
 * cannot quietly duplicate or drop it.
 */
class SurahLayoutTest {

    private val quran: TanzilQuranText by lazy {
        val text = String(resource("quran_uthmani.txt"), Charsets.UTF_8)
        val index = String(resource("quran_index.tsv"), Charsets.UTF_8)
        TanzilQuranText.parse(text, index)
    }

    private val canonicalBasmala: String by lazy { quran.ayah(1, 1)!!.text }

    /** Same folding the layout uses: compare letters, ignore the marks that differ by printing. */
    private fun fold(text: String): String = text.filter { char ->
        char !in '\u064B'..'\u0652' && char != '\u0670' && char != '\u0640'
    }

    private fun resource(name: String): ByteArray =
        checkNotNull(javaClass.classLoader?.getResourceAsStream(name)) { "missing test resource $name" }
            .use { it.readBytes() }

    @Test
    fun `a normal surah shows the basmala once, as a header, not in the flow`() {
        val ayahs = quran.ayahs(2)
        val header = SurahLayout.headerBasmala(2, ayahs, canonicalBasmala)
        assertEquals(canonicalBasmala, header)
        assertTrue("the bundled first ayah must start with the basmala", ayahs.first().text.startsWith(canonicalBasmala))

        val flow = SurahLayout.flowAyahs(2, ayahs, canonicalBasmala)
        assertEquals("every ayah of Al-Baqarah stays in the flow", 286, flow.size)
        assertFalse("the basmala must not appear inside the flowing text", flow.first().text.startsWith(canonicalBasmala))
        assertEquals("ayah numbers must not change", 1, flow.first().number)
        assertTrue("the flow must not be empty text", flow.first().text.isNotBlank())
        assertEquals("no ayah may be lost", ayahs.map { it.number }, flow.map { it.number })
    }

    @Test
    fun `al-fatiha shows the basmala as the header and starts the flow at ayah 2`() {
        val ayahs = quran.ayahs(1)
        val header = SurahLayout.headerBasmala(1, ayahs, canonicalBasmala)
        assertEquals("Al-Fatiha's ayah 1 is the basmala itself", canonicalBasmala, header)

        val flow = SurahLayout.flowAyahs(1, ayahs, canonicalBasmala)
        assertEquals("six ayahs flow after the header", 6, flow.size)
        assertEquals("the flow starts at ayah 2", listOf(2, 3, 4, 5, 6, 7), flow.map { it.number })
        assertFalse("the basmala must not be repeated as a numbered ayah", flow.any { it.text == canonicalBasmala })
    }

    @Test
    fun `at-tawbah has no basmala at all`() {
        val ayahs = quran.ayahs(9)
        assertNull("At-Tawbah must not render a header", SurahLayout.headerBasmala(9, ayahs, canonicalBasmala))
        val flow = SurahLayout.flowAyahs(9, ayahs, canonicalBasmala)
        assertEquals("no ayah is dropped", ayahs.size, flow.size)
        assertEquals("the text is untouched", ayahs.first().text, flow.first().text)
        assertFalse(flow.first().text.startsWith(canonicalBasmala))
    }

    @Test
    fun `at-tin and al-qadr keep their own basmala spelling`() {
        // These two print the basmala with an extra shadda on the ba, so a plain prefix check
        // found no basmala there and it would have stayed inside the flowing text.
        listOf(95, 97).forEach { surah ->
            val ayahs = quran.ayahs(surah)
            val header = SurahLayout.headerBasmala(surah, ayahs, canonicalBasmala)
            assertNotNull("surah $surah must have a header", header)
            assertEquals(
                "surah $surah basmala letters must match the canonical one",
                fold(canonicalBasmala),
                fold(header!!),
            )
            val flow = SurahLayout.flowAyahs(surah, ayahs, canonicalBasmala)
            assertFalse("surah $surah must not repeat the basmala", flow.first().text.startsWith(header))
            assertTrue("surah $surah flow must not be empty", flow.first().text.isNotBlank())
        }
    }

    @Test
    fun `every surah except at-tawbah has exactly one basmala header`() {
        (1..114).forEach { surah ->
            val ayahs = quran.ayahs(surah)
            val header = SurahLayout.headerBasmala(surah, ayahs, canonicalBasmala)
            if (surah == SurahLayout.SURAH_WITHOUT_BASMALA) {
                assertNull("surah $surah must have no header", header)
            } else {
                assertNotNull("surah $surah must have a header", header)
                val flow = SurahLayout.flowAyahs(surah, ayahs, canonicalBasmala)
                assertTrue(
                    "surah $surah must not repeat the basmala in the flow",
                    flow.none { it.text.trim() == canonicalBasmala.trim() },
                )
            }
        }
    }
}
