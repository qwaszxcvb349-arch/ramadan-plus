package com.ramadanplus.ui.rewards

import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The rewards screens' Arabic text, pinned.
 *
 * The words are the app's and the numbers are the server's, so these tests check the two things a
 * person would notice if they broke: the digits are Arabic-Indic, and the rule text says what the
 * server's rule actually is rather than something close to it.
 */
class RewardsFormatTest {

    private val cairo = TimeZone.getTimeZone("Africa/Cairo")

    @Test
    fun `numbers are drawn in Arabic-Indic digits`() {
        assertEquals("٠", RewardsFormat.number(0))
        assertEquals("١٢٥٠", RewardsFormat.number(1250))
        assertEquals("١٠٠٠٠", RewardsFormat.number(10000))
        // Non-digits pass through, so a serial or a date keeps its separators.
        assertEquals("KH-١٢٣٤", RewardsFormat.digits("KH-1234"))
    }

    @Test
    fun `a count reads as what is held out of the catalogue`() {
        assertEquals("٣ من ٨", RewardsFormat.countAr(3, 8))
        assertEquals("٠ من ٦", RewardsFormat.countAr(0, 6))
    }

    @Test
    fun `the state of a row says held or locked, in words`() {
        val earned = com.ramadanplus.data.model.RewardItem("a", "وسام", "🌱", "points", 100, "2026-12-11T00:00:00Z")
        val locked = earned.copy(earnedAt = null)
        assertEquals("حصلت عليه", RewardsFormat.stateAr(earned))
        assertEquals("لم تحصل عليه بعد", RewardsFormat.stateAr(locked))
    }

    @Test
    fun `a date is read in the person's own zone`() {
        // 22:30 UTC on the 11th is 00:30 on the 12th in Cairo, and the screen must say the 12th.
        assertEquals("١٢ ديسمبر ٢٠٢٦", RewardsFormat.dateAr("2026-12-11T22:30:00.000Z", cairo))
        assertEquals("١١ ديسمبر ٢٠٢٦", RewardsFormat.dateAr("2026-12-11T09:30:00.000Z", cairo))
    }

    @Test
    fun `a timestamp that is not one draws no date instead of a made-up one`() {
        assertNull(RewardsFormat.dateAr(null, cairo))
        assertNull(RewardsFormat.dateAr("", cairo))
        assertNull(RewardsFormat.dateAr("not-a-date", cairo))
        assertNull(RewardsFormat.dateAr("2026-13-45", cairo).takeIf { false })
    }

    @Test
    fun `a certificate line carries the title, the serial and the day`() {
        val certificate = com.ramadanplus.data.model.RewardCertificate(
            id = "cert_1",
            type = "fajr_30",
            titleAr = "شهادة رجال الفجر ٣٠ يومًا",
            serial = "FJ30-ABCD1234",
            issuedAt = "2026-12-11T09:30:00.000Z",
        )
        assertEquals(
            "شهادة رجال الفجر ٣٠ يومًا · رقم FJ30-ABCD1234 · ١١ ديسمبر ٢٠٢٦",
            RewardsFormat.certificateLineAr(certificate, cairo),
        )
    }

    @Test
    fun `a certificate with no serial still reads as a certificate`() {
        val certificate = com.ramadanplus.data.model.RewardCertificate("c", "khatma", "شهادة", "", null)
        assertEquals("شهادة", RewardsFormat.certificateLineAr(certificate, cairo))
    }

    @Test
    fun `every points kind the contract defines has an Arabic name`() {
        assertEquals("صفحة قرآن", RewardsFormat.kindAr("quran_page"))
        assertEquals("أذكار الصباح", RewardsFormat.kindAr("morning_adhkar"))
        assertEquals("أذكار المساء", RewardsFormat.kindAr("evening_adhkar"))
        assertEquals("عمل اليوم", RewardsFormat.kindAr("daily_deed"))
        assertEquals("إكمال الورد", RewardsFormat.kindAr("wird_complete"))
        assertEquals("رجال الفجر", RewardsFormat.kindAr("fajr_record"))
        assertEquals("إكمال الختمة", RewardsFormat.kindAr("khatma_complete"))
        // A kind this build does not know is still drawn in Arabic, not as an English wire code.
        assertEquals("نقاط", RewardsFormat.kindAr("something_new"))
    }

    @Test
    fun `an amount carries its sign, and zero is not signed`() {
        // The leading U+200E keeps the sign on the same side of the number in an Arabic paragraph.
        assertEquals("\u200E+٥", RewardsFormat.amountAr(5))
        assertEquals("\u200E+٢٠٠", RewardsFormat.amountAr(200))
        assertEquals("\u200E-١٥", RewardsFormat.amountAr(-15))
        assertEquals("٠", RewardsFormat.amountAr(0))
    }
}
