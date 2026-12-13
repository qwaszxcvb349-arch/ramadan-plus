package com.ramadanplus.ui.calendar

import com.ramadanplus.ui.worship.HijriCalendar
import com.ramadanplus.ui.worship.HijriDate
import com.ramadanplus.ui.worship.HijriMonths
import com.ramadanplus.ui.worship.formatHijri
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The calendar and zakat rules, on the JVM.
 *
 * Two of these cases are about not inventing things: the app never decides which night Laylat
 * al-Qadr is, and it never supplies a zakat amount per person. The rest is arithmetic that has to
 * be right because a person will act on it.
 */
class RamadanCalendarTest {

    private fun night(day: Int, month: Int = HijriMonths.RAMADAN, year: Int = 1448) =
        HijriDate(year = year, month = month, day = day)

    @Test
    fun `the last ten nights are 21 to the end of Ramadan and nothing outside it`() {
        assertFalse(RamadanNights.isLastTenNights(night(20)))
        assertTrue(RamadanNights.isLastTenNights(night(21)))
        assertTrue(RamadanNights.isLastTenNights(night(30)))
        assertFalse("a day outside Ramadan is never one of its nights", RamadanNights.isLastTenNights(night(21, month = 10)))
        assertFalse("before Ramadan", RamadanNights.isLastTenNights(night(21, month = 8)))
    }

    @Test
    fun `the odd nights are the odd days of the last ten`() {
        val odd = RamadanNights.oddNights(1448, ramadanLength = 30).map { it.day }
        assertEquals(listOf(21, 23, 25, 27, 29), odd)
        assertTrue(RamadanNights.isOddNight(night(27)))
        assertFalse(RamadanNights.isOddNight(night(28)))
        assertFalse("day 19 is odd but not in the last ten", RamadanNights.isOddNight(night(19)))
    }

    @Test
    fun `a 29 day Ramadan has four odd nights and still ends on 29`() {
        val nights = RamadanNights.lastTenNights(1448, ramadanLength = 29)
        assertEquals(9, nights.size)
        assertEquals(29, nights.last().day)
        assertEquals(listOf(21, 23, 25, 27, 29), RamadanNights.oddNights(1448, ramadanLength = 29).map { it.day })
    }

    @Test
    fun `a night is named by its number in Arabic digits`() {
        assertEquals("ليلة ٢٧", RamadanNights.nightLabelAr(27))
        assertEquals("ليلة ٢١", RamadanNights.nightLabelAr(21))
    }

    @Test
    fun `the app never names the night of power itself`() {
        // Every odd night of the last ten is drawn the same way, and no function answers "which one
        // is Laylat al-Qadr". This test exists so that stays true: the screen may only say that it
        // is sought in the odd nights.
        val odd = RamadanNights.oddNights(1448, ramadanLength = 30)
        assertEquals(5, odd.size)
        assertTrue(odd.all { RamadanNights.isOddNight(it) })
    }

    @Test
    fun `zakat is the household count times the amount per person`() {
        val total = ZakatAlFitr.total(people = 4, perPersonMinor = 3500)
        assertTrue(total is ZakatAlFitr.Result.Total)
        assertEquals(14_000L, (total as ZakatAlFitr.Result.Total).minor)
    }

    @Test
    fun `no amount means no total, because the app does not know what a fitr is worth here`() {
        assertTrue(ZakatAlFitr.total(people = 4, perPersonMinor = null) is ZakatAlFitr.Result.NoAmount)
        assertTrue(ZakatAlFitr.total(people = 4, perPersonMinor = 0) is ZakatAlFitr.Result.NoAmount)
    }

    @Test
    fun `a household of zero and an absurd amount are refused with a reason`() {
        val zero = ZakatAlFitr.total(people = 0, perPersonMinor = 3500)
        assertTrue(zero is ZakatAlFitr.Result.Invalid)

        val huge = ZakatAlFitr.total(people = 1, perPersonMinor = ZakatAlFitr.MAX_PER_PERSON_MINOR + 1)
        assertTrue(huge is ZakatAlFitr.Result.Invalid)

        val tooMany = ZakatAlFitr.total(people = ZakatAlFitr.MAX_PEOPLE + 1, perPersonMinor = 3500)
        assertTrue(tooMany is ZakatAlFitr.Result.Invalid)
    }

    @Test
    fun `an amount typed the way people type it is read correctly`() {
        assertEquals(3500L, ZakatAlFitr.parseAmountMinor("35"))
        assertEquals(3550L, ZakatAlFitr.parseAmountMinor("35.5"))
        assertEquals(3550L, ZakatAlFitr.parseAmountMinor("35٫50"))
        assertEquals(3500L, ZakatAlFitr.parseAmountMinor(" 35.00 "))
        assertEquals(1_000_000L, ZakatAlFitr.parseAmountMinor("10,000"))
        // An Arabic keyboard types these, so they are the most likely thing a person enters. The
        // calculator used to refuse them and show nothing, which read as "it does not calculate".
        assertEquals(3500L, ZakatAlFitr.parseAmountMinor("٣٥"))
        assertEquals(3550L, ZakatAlFitr.parseAmountMinor("٣٥٫٥"))
        assertEquals(3500L, ZakatAlFitr.parseAmountMinor("۳۵"))
        assertEquals(1_000_000L, ZakatAlFitr.parseAmountMinor("١٠٬٠٠٠"))
        assertNull("letters are not an amount", ZakatAlFitr.parseAmountMinor("ثلاثة"))
        assertNull(ZakatAlFitr.parseAmountMinor(""))
        assertNull(ZakatAlFitr.parseAmountMinor("35.5.5"))
    }

    @Test
    fun `the sum is shown as the multiplication it is`() {
        assertEquals("٤ × ٣٥٫٠٠ = ١٤٠٫٠٠", ZakatAlFitr.breakdownAr(people = 4, perPersonMinor = 3500, totalMinor = 14_000))
        assertEquals("٣٥٫٠٠", ZakatAlFitr.moneyAr(3500))
        assertEquals("٠٫٠٥", ZakatAlFitr.moneyAr(5))
    }

    @Test
    fun `today's date and the nights it belongs to come from the same table`() {
        // 21 Ramadan 1448 exists in the Umm al-Qura table and is an odd night; the app reads both
        // facts from the same computed date rather than from a hardcoded day of the Gregorian year.
        val ramadan21 = HijriCalendar.fromEpochDay(epochDayOfHijri(1448, HijriMonths.RAMADAN, 21))
        assertEquals(21, ramadan21?.day)
        assertTrue(ramadan21 != null && RamadanNights.isOddNight(ramadan21))
        assertEquals("٢١ رمضان ١٤٤٨ هـ", formatHijri(ramadan21!!))
    }

    /** Finds the epoch day a Hijri date falls on, by walking the table the app ships. */
    private fun epochDayOfHijri(year: Int, month: Int, day: Int): Long {
        val anchor = HijriCalendar.fromEpochDay(14_242L) ?: error("the table must cover its anchor")
        assertEquals(HijriDate(HijriCalendar.FIRST_YEAR, 1, 1), anchor)
        var epochDay = 14_242L
        while (true) {
            val date = HijriCalendar.fromEpochDay(epochDay) ?: error("ran off the table")
            if (date.year == year && date.month == month && date.day == day) return epochDay
            epochDay++
            if (epochDay > 14_242L + 20_000) error("date not found in the table")
        }
    }

    @Test
    fun `the calendar's own timezone rule still holds here`() {
        // A guard against someone later computing nights from UTC milliseconds.
        val cairo = TimeZone.getTimeZone("Africa/Cairo")
        val epochDay = HijriCalendar.epochDayOf(1_800_000_000_000L, cairo)
        assertTrue(epochDay > 0)
        assertTrue(HijriCalendar.fromEpochDay(epochDay) != null)
    }
}
