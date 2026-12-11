package com.ramadanplus.ui.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The nested quotation the backend warned about: a hadith that carries its own quoted saying, placed
 * inside the answer's quotation, arrives with two levels of the Arabic quotation marks and reads on
 * screen like a typo.
 *
 * The fixture is the deployed service's own row, byte for byte - `references/search`, id h:65479,
 * صحيح البخاري 627, HadeethEnc.com - so the diacritics in this test are the corpus's, not
 * something typed here. The rule the test holds: the display may change the quotation marks, and must
 * not change one character of the words.
 */
class AssistantQuoteTest {

    private val hadith = "عَنْ عَبْدِ اللهِ بْنِ مُغَفَّلٍ رضي الله عنه قَالَ: قَالَ النَّبِيُّ صلى الله عليه وسلم: «بَيْنَ كُلِّ أَذَانَيْنِ صَلَاةٌ، بَيْنَ كُلِّ أَذَانَيْنِ صَلَاةٌ» ثُمَّ قَالَ فِي الثَّالِثَةِ: «لِمَنْ شَاءَ»."

    private val answer = "قال النبي صلى الله عليه وسلم: «" + hadith + "» وهذه صلاة بين الأذانين."

    @Test
    fun `the inner quotation is drawn with the inner marks and the outer pair stays`() {
        val shown = tidyNestedQuotes(answer)
        assertTrue("the answer still opens with its own quotation", shown.startsWith("قال النبي صلى الله عليه وسلم: «"))
        assertTrue("the inner opening mark is the inner one", shown.contains('‹'))
        assertTrue("the inner closing mark is the inner one", shown.contains('›'))
        assertEquals("the answer's own opening mark survives once", 1, shown.count { it == '«' })
        assertEquals("the answer's own closing mark survives once", 1, shown.count { it == '»' })
        assertEquals(
            "every quotation the hadith itself carries is drawn as an inner one",
            hadith.count { it == '«' },
            shown.count { it == '‹' },
        )
        assertEquals(
            "and every inner closing mark too",
            hadith.count { it == '»' },
            shown.count { it == '›' },
        )
    }

    @Test
    fun `not one character of the hadith is lost or reordered`() {
        val shown = tidyNestedQuotes(answer)
        // The hadith's words and diacritics survive exactly; only its own quotation marks change,
        // because they are the inner pair.
        val inner = hadith.replace('«', '‹').replace('»', '›')
        assertTrue("the hadith appears in full, with its diacritics intact", shown.contains(inner))
        assertEquals("the display is the same length as the text it came from", answer.length, shown.length)
    }

    @Test
    fun `a single quotation is left exactly as it arrived`() {
        val plain = "قال الله تعالى: «إِنَّ مَعَ الْعُسْرِ يُسْرًا»."
        assertEquals(plain, tidyNestedQuotes(plain))
    }

    @Test
    fun `an unmatched quotation does not throw and does not invent a closing mark`() {
        val broken = "قال: «كلام بلا إغلاق"
        assertEquals(broken, tidyNestedQuotes(broken))
    }

    @Test
    fun `an answer with no quotation is returned untouched`() {
        val plain = "الصلاة عمود الدين."
        assertEquals(plain, tidyNestedQuotes(plain))
    }
}
