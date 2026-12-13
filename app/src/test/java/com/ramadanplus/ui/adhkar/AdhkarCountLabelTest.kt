package com.ramadanplus.ui.adhkar

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The number under a section card has to be right in Arabic, not just right in digits: the plural
 * form changes at three and again at eleven, and "٢٣ أذكار" is wrong to anyone who reads Arabic.
 */
class AdhkarCountLabelTest {

    @Test
    fun countsBelowThreeUseTheSingularAndDual() {
        assertEquals("ذكر واحد", adhkarCountLabel(1))
        assertEquals("ذكران", adhkarCountLabel(2))
    }

    @Test
    fun threeToTenTakesThePlural() {
        assertEquals("٣ أذكار", adhkarCountLabel(3))
        assertEquals("٦ أذكار", adhkarCountLabel(6))
        assertEquals("١٠ أذكار", adhkarCountLabel(10))
    }

    @Test
    fun elevenAndUpTakeTheAccusativeSingular() {
        assertEquals("١١ ذكرًا", adhkarCountLabel(11))
        assertEquals("٢١ ذكرًا", adhkarCountLabel(21))
        assertEquals("٢٣ ذكرًا", adhkarCountLabel(23))
    }

    @Test
    fun everyDigitIsArabicIndic() {
        val label = adhkarCountLabel(23)
        assertEquals(false, label.any { it in '0'..'9' })
    }
}
