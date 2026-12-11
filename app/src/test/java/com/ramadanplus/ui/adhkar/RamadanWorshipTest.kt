package com.ramadanplus.ui.adhkar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RamadanWorshipTest {
    @Test
    fun `Ramadan dua catalog contains sourced Arabic texts`() {
        val duas = RamadanWorshipCatalog.duas
        assertTrue(duas.size >= 3)
        assertEquals(duas.size, duas.map { it.id }.toSet().size)
        assertTrue(duas.all { it.title.isNotBlank() && it.text.any { c -> c in '\u0600'..'\u06ff' } && it.source.isNotBlank() && it.url.startsWith("https://") })
        val qadr = duas.single { it.id == "dua_qadr" }
        assertTrue(qadr.text.contains("اللَّهُمَّ إِنَّكَ عَفُوٌّ"))
        assertTrue(qadr.source.contains("٣٥١٣"))
        assertEquals("https://sunnah.com/tirmidhi:3513", qadr.url)
    }

    @Test
    fun `hadith catalog records sources and explicit grades without weak report`() {
        val hadiths = RamadanWorshipCatalog.hadiths
        assertTrue(hadiths.size >= 3)
        assertEquals(hadiths.size, hadiths.map { it.id }.toSet().size)
        hadiths.forEach {
            assertTrue(it.title.isNotBlank())
            assertTrue(it.text.any { c -> c in '\u0600'..'\u06ff' })
            assertTrue(it.source.isNotBlank())
            assertTrue(it.grading.isNotBlank())
            assertTrue(it.url.startsWith("https://sunnah.com/"))
        }
        assertTrue(hadiths.any { it.source.contains("١٩٠١") && it.grading == "صحيح" })
        assertTrue(hadiths.any { it.source.contains("٥٩١") && it.url == "https://sunnah.com/muslim:591" })
        assertFalse("the weak iftar phrase is not presented as a hadith", hadiths.any { it.text.contains("اللَّهُمَّ لَكَ صُمْتُ") })
    }

    @Test
    fun `tasbih increments and resets without overflow`() {
        assertEquals(TasbihCount(1), TasbihCount().increment())
        assertEquals(TasbihCount(42), TasbihCount(41).increment())
        assertEquals(TasbihCount(), TasbihCount(42).reset())
        assertEquals(TasbihCount(Long.MAX_VALUE), TasbihCount(Long.MAX_VALUE).increment())
    }

    @Test
    fun `tasbih does not allow negative stored state`() {
        assertTrue(runCatching { TasbihCount(-1) }.exceptionOrNull() is IllegalArgumentException)
    }
}
