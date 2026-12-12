package com.ramadanplus.ui.adhkar

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The adhkar are somebody else's book, so the credit is part of shipping them. If a refactor drops
 * the author, the source or the rights note, this fails.
 */
class AdhkarCreditsTest {

    private val text = AdhkarCredits.lines.joinToString(" ")

    @Test
    fun `the credit names the book, its author and the section`() {
        listOf(
            "حصن المسلم",
            "سعيد بن علي بن وهف القحطاني",
            "أذكار الصباح والمساء",
            "المكتبة الشاملة",
            "shamela.ws",
            "٣١٣٠٧",
            "ديسمبر ٢٠٢٦",
            "صحيح مسلم ٥٩١",
            "sunnah.com",
        ).forEach { expected ->
            assertTrue("the credit no longer mentions $expected", text.contains(expected))
        }
    }

    @Test
    fun `the credit says where the hadith references come from`() {
        assertTrue(text.contains("تخريج"))
        assertTrue(text.contains("المؤلف"))
    }

    @Test
    fun `the credit does not claim a licence the source never granted`() {
        assertTrue("the rights note must say the source grants no reuse licence", text.contains("لا تمنح رخصة"))
        assertTrue(text.contains("الحقوق لأصحابها"))
        assertTrue(
            "the credit must not describe the text as licensed",
            !text.contains("رخصة مفتوحة") && !text.contains("CC BY"),
        )
    }

    @Test
    fun `the provenance file ships beside the data`() {
        val candidates = listOf(
            File("src/main/assets/adhkar/PROVENANCE.md"),
            File("app/src/main/assets/adhkar/PROVENANCE.md"),
        )
        val file = candidates.firstOrNull { it.exists() }
            ?: error("PROVENANCE.md is missing; tried ${candidates.map { it.absolutePath }}")
        val provenance = file.readText(Charsets.UTF_8)
        listOf("shamela.ws", "31307", "2026-12-10", "Tanzil", "no licence", "owner's to decide").forEach { expected ->
            assertTrue("PROVENANCE.md no longer mentions $expected", provenance.contains(expected))
        }
    }
}
