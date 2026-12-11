package com.ramadanplus.ui.quran

import com.ramadanplus.data.DataError
import com.ramadanplus.data.model.GroupKhatma
import com.ramadanplus.data.model.GroupKhatmaAssignment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What the three new Quran screens say, and the numbers in it.
 *
 * The copy is Arabic and the numbers are Arabic-Indic, which is the part that is easy to get
 * subtly wrong: a search that lists "50" where the rest of the app writes ٥٠, or a khatma range
 * that says the wrong page. Every one of these is a claim about the world, so it is asserted.
 */
class QuranSectionTextTest {

    @Test
    fun `a one-letter query asks for more instead of listing the mushaf`() {
        assertEquals(QuranSearchText.HINT_SHORT, QuranSearchText.summary("ا", 0, false))
    }

    @Test
    fun `no hits says so in words, not as an empty list`() {
        assertEquals(QuranSearchText.NOTHING_FOUND, QuranSearchText.summary("زززز", 0, true))
    }

    @Test
    fun `the count is in Arabic-Indic digits`() {
        assertEquals("النتائج: ٧", QuranSearchText.summary("الله", 7, true))
    }

    @Test
    fun `a hit names its surah and its ayah`() {
        assertEquals("البقرة · آية ٢٥٥", QuranSearchText.place("البقرة", 2, 255))
    }

    @Test
    fun `a surah with no name still names something`() {
        assertTrue(QuranSearchText.place(null, 9, 3).contains("٩"))
    }

    @Test
    fun `a shared verse carries the verse, its place and where it came from`() {
        val message = QuranShareText.message("البقرة", 255, "اللَّهُ لَا إِلَٰهَ إِلَّا هُوَ", page = 42)

        assertTrue(message.startsWith("اللَّهُ لَا إِلَٰهَ إِلَّا هُوَ"))
        assertTrue(message.contains("سورة البقرة · آية ٢٥٥ · صفحة ٤٢"))
        assertTrue(message.contains("رمضان بلس"))
    }

    @Test
    fun `a share with no page still names the verse`() {
        val message = QuranShareText.message("يس", 1, "يس", page = null)

        assertTrue(message.contains("سورة يس · آية ١"))
        assertTrue(!message.contains("صفحة"))
    }

    @Test
    fun `a share to a friend who is no longer a friend explains itself`() {
        assertEquals("المشاركة للأصدقاء فقط.", QuranShareText.errorLabel(DataError.Forbidden("x")))
    }

    @Test
    fun `a share with no connection says it did not go`() {
        assertTrue(QuranShareText.errorLabel(DataError.Transport("x")).startsWith("لم تُرسل"))
    }

    private val plan = GroupKhatma(
        id = "k1",
        groupId = "g1",
        totalPages = 604,
        pagesRead = 151,
        assignments = listOf(
            GroupKhatmaAssignment("me", "أنا", fromPage = 1, toPage = 151, pagesRead = 151),
            GroupKhatmaAssignment("other", "صديق", fromPage = 152, toPage = 302, pagesRead = 0),
        ),
        createdAt = null,
    )

    @Test
    fun `the plan says how much of the mushaf the group has read`() {
        assertEquals("قُرئ ١٥١ من ٦٠٤ صفحة", GroupKhatmaText.total(plan))
        assertEquals(25, plan.percent)
    }

    @Test
    fun `my range is my pages, not the group's`() {
        val mine = requireNotNull(plan.mine("me"))

        assertEquals("صفحاتي: من ١ إلى ١٥١", GroupKhatmaText.myRange(mine))
        assertEquals("قرأت ١٥١ من ١٥١", GroupKhatmaText.myProgress(mine))
        assertTrue(mine.done)
    }

    @Test
    fun `the next page is where my reading actually stopped`() {
        val half = GroupKhatmaAssignment("me", "أنا", fromPage = 10, toPage = 20, pagesRead = 4)

        assertEquals(14, half.nextPage)
        assertEquals(7, half.remaining)
    }

    @Test
    fun `a finished range does not offer a page past its end`() {
        val done = GroupKhatmaAssignment("me", "أنا", fromPage = 10, toPage = 20, pagesRead = 11)

        assertEquals(20, done.nextPage)
        assertEquals(0, done.remaining)
    }

    @Test
    fun `starting a khatma you do not administer says whose job it is`() {
        assertTrue(GroupKhatmaText.errorLabel(DataError.Forbidden("x")).contains("مشرف"))
    }
}
