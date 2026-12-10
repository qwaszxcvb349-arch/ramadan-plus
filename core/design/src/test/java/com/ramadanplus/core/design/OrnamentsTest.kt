package com.ramadanplus.core.design

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The ornaments as text: Arabic-Indic digits, the single ayah medallion, and the basmala's
 * brackets.
 *
 * The double-circle defect the printed page shipped once is the reason the marker is tested: the
 * mark carries exactly one U+06DD and the number carries no medallion at all.
 */
class OrnamentsTest {

    @Test
    fun `numbers read as Arabic-Indic digits`() {
        assertEquals("٠", ArabicText.digits(0))
        assertEquals("٧", ArabicText.digits(7))
        assertEquals("١٨", ArabicText.digits(18))
        assertEquals("٦٠٤", ArabicText.digits(604))
    }

    @Test
    fun `a negative number keeps its minus sign and no Latin digit`() {
        assertEquals("-٧", ArabicText.digits(-7))
        assertTrue(ArabicText.digits(-7).none { it in '0'..'9' })
    }

    @Test
    fun `the ayah mark is one medallion character and then digits`() {
        val mark = ArabicText.ayahMarker(255)
        assertEquals("\u06DD٢٥٥", mark)
        assertEquals("exactly one U+06DD", 1, mark.count { it == '\u06DD' })
        assertTrue("no Latin digits", mark.none { it in '0'..'9' })
    }

    @Test
    fun `the basmala keeps its ornate brackets and one space each side`() {
        val line = ArabicText.inOrnateBrackets("بسم الله الرحمن الرحيم")
        assertEquals("\uFD3F بسم الله الرحمن الرحيم \uFD3E", line)
        assertTrue(line.startsWith("\uFD3F "))
        assertTrue(line.endsWith(" \uFD3E"))
    }
}
