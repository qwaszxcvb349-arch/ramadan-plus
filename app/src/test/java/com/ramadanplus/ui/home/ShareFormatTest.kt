package com.ramadanplus.ui.home

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The words a share carries: Arabic digits, the real numbers, and no claim beyond the progress.
 */
class ShareFormatTest {

    @Test
    fun theKhatmaShareCarriesTheRealProgressInArabicDigits() {
        val text = ShareFormat.khatmaText(pagesRead = 120, pageCount = 604, lastPlaceAr = "البقرة ٥")

        assertTrue(text, text.contains("١٢٠"))
        assertTrue(text, text.contains("٦٠٤"))
        assertTrue(text, text.contains("البقرة ٥"))
        assertFalse("latin digits in an Arabic share: $text", Regex("[0-9]").containsMatchIn(text))
    }

    @Test
    fun aShareWithoutAPositionSaysSoWithoutAnEmptyLine() {
        val text = ShareFormat.khatmaText(pagesRead = 0, pageCount = 604, lastPlaceAr = null)

        assertFalse(text, text.contains("آخر موضع"))
        assertTrue(text, text.contains("٠"))
    }

    @Test
    fun theAchievementShareUsesTheCardsOwnWords() {
        val text = ShareFormat.achievementText(levelTextAr = "المستوى ٣", pointsTextAr = "٢٤٠ نقطة")

        assertTrue(text, text.contains("المستوى ٣"))
        assertTrue(text, text.contains("٢٤٠ نقطة"))
        assertFalse("latin digits in an Arabic share: $text", Regex("[0-9]").containsMatchIn(text))
    }
}
