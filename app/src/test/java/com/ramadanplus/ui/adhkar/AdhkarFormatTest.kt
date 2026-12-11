package com.ramadanplus.ui.adhkar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What the screen actually prints. An Arabic screen that counts in Latin digits is the kind of
 * detail that reads as unfinished, so the numerals are asserted rather than assumed.
 */
class AdhkarFormatTest {

    private val latinDigits = Regex("[0-9]")

    @Test
    fun `the counter shows the count so far in arabic-indic digits`() {
        val label = AdhkarFormat.counterLabel(count = 2, repeat = 3, done = false)

        // The two numbers are wrapped in a left-to-right isolate so bidi cannot swap them; the
        // characters are invisible, so the expectation carries them too rather than pretending they
        // are not there.
        assertEquals("عدّ " + com.ramadanplus.core.design.isolated("٢ / ٣"), label)
        assertFalse("latin digits on an arabic counter: $label", latinDigits.containsMatchIn(label))
    }

    @Test
    fun `a finished dhikr stops offering a count`() {
        assertEquals("تمّ", AdhkarFormat.counterLabel(count = 3, repeat = 3, done = true))
        assertEquals("تمّ", AdhkarFormat.counterLabel(count = 100, repeat = 100, done = true))
    }

    @Test
    fun `the hundred-count dhikr prints three digits, not a latin hundred`() {
        val label = AdhkarFormat.counterLabel(count = 47, repeat = 100, done = false)

        assertEquals("عدّ " + com.ramadanplus.core.design.isolated("٤٧ / ١٠٠"), label)
        assertFalse(latinDigits.containsMatchIn(label))
    }

    @Test
    fun `the session progress reads as arabic words and figures`() {
        assertEquals("٧ من ٢٣", AdhkarFormat.doneLabel(done = 7, total = 23))
        assertEquals("٤٥ من ٤٧٦ عدّة", AdhkarFormat.tapsLabel(taps = 45, totalTaps = 476))
        assertFalse(latinDigits.containsMatchIn(AdhkarFormat.doneLabel(7, 23)))
        assertFalse(latinDigits.containsMatchIn(AdhkarFormat.tapsLabel(45, 476)))
    }

    @Test
    fun `the source line names the book's own hadith reference`() {
        assertEquals("المصدر: أخرجه البخاري ٦٣٠٦", AdhkarFormat.referenceLabel("أخرجه البخاري ٦٣٠٦"))
    }

    @Test
    fun `a counter button says which dhikr it counts`() {
        val description = AdhkarFormat.counterDescription("آية الكرسي")

        assertEquals("عدّ آية الكرسي", description)
        assertTrue(
            "the description must carry the title, not just the verb",
            description.contains("آية الكرسي"),
        )
    }

    @Test
    fun `the finished card names the session it finished`() {
        assertEquals("تمّت أذكار الصباح", AdhkarFormat.sessionCompleteTitle(AdhkarTime.MORNING.titleAr))
        assertEquals("تمّت أذكار المساء", AdhkarFormat.sessionCompleteTitle(AdhkarTime.EVENING.titleAr))
    }
}
