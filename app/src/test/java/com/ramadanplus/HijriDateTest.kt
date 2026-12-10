package com.ramadanplus

import com.ramadanplus.ui.worship.HijriCalendar
import com.ramadanplus.ui.worship.HijriDate
import com.ramadanplus.ui.worship.HijriMonths
import com.ramadanplus.ui.worship.formatHijri
import java.time.LocalDate
import java.time.ZoneId
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The Hijri date against the calendar it came from.
 *
 * The table in HijriCalendar was generated from OpenJDK's islamic-umalqura chronology, so the test
 * walks every day of its range and asks that chronology what the date is, one day at a time. If the
 * table is ever edited by hand, or the walk is off by one, this fails on the day it happens rather
 * than on the day someone looks at the screen during Ramadan.
 */
class HijriDateTest {

    @Test
    fun everyDayInTheTableMatchesTheUmmAlQuraChronology() {
        val first = HijrahDate.of(HijriCalendar.FIRST_YEAR, 1, 1).toEpochDay()
        val last = HijrahDate.of(HijriCalendar.LAST_YEAR, 12, 1).toEpochDay() +
            HijrahDate.of(HijriCalendar.LAST_YEAR, 12, 1).lengthOfMonth() - 1
        var checked = 0
        for (epochDay in first..last) {
            val expected = HijrahDate.from(LocalDate.ofEpochDay(epochDay))
            val actual = HijriCalendar.fromEpochDay(epochDay)
            assertEquals("epoch day $epochDay", expectedHijri(expected), actual)
            checked++
        }
        assertEquals("the table must cover 41 years of days", 14_529, checked)
    }

    private fun expectedHijri(date: HijrahDate) = HijriDate(
        year = date.get(ChronoField.YEAR_OF_ERA).toInt(),
        month = date.get(ChronoField.MONTH_OF_YEAR).toInt(),
        day = date.get(ChronoField.DAY_OF_MONTH).toInt(),
    )

    @Test
    fun theDayIsTheLocalDayNotTheUtcOne() {
        val cairo = TimeZone.getTimeZone("Africa/Cairo")
        val lateNight = LocalDate.of(2026, 12, 11)
            .atTime(23, 30)
            .atZone(ZoneId.of("Africa/Cairo"))
            .toInstant()
            .toEpochMilli()
        val justAfterMidnight = LocalDate.of(2026, 12, 11)
            .atTime(0, 30)
            .atZone(ZoneId.of("Africa/Cairo"))
            .toInstant()
            .toEpochMilli()
        // Both are 11 December in Cairo, and 30 minutes after midnight is still 10 December in UTC.
        assertEquals(LocalDate.of(2026, 12, 11).toEpochDay(), HijriCalendar.epochDayOf(justAfterMidnight, cairo))
        assertEquals(LocalDate.of(2026, 12, 11).toEpochDay(), HijriCalendar.epochDayOf(lateNight, cairo))
    }

    @Test
    fun todaysDateAndTheStartOfRamadan() {
        assertEquals(
            HijriDate(1448, 7, 2),
            HijriCalendar.fromEpochDay(LocalDate.of(2026, 12, 11).toEpochDay()),
        )
        // 1 Ramadan 1447, the month the app exists for.
        assertEquals(
            HijriDate(1447, 9, 1),
            HijriCalendar.fromEpochDay(LocalDate.of(2026, 2, 18).toEpochDay()),
        )
        assertEquals(9, HijriMonths.RAMADAN)
    }

    @Test
    fun outsideTheTableThereIsNoDateRatherThanAGuess() {
        assertNull(HijriCalendar.fromEpochDay(LocalDate.of(1990, 1, 1).toEpochDay()))
        assertNull(HijriCalendar.fromEpochDay(LocalDate.of(2060, 1, 1).toEpochDay()))
        assertEquals(HijriDate(1430, 1, 1), HijriCalendar.fromEpochDay(LocalDate.of(2008, 12, 29).toEpochDay()))
    }

    @Test
    fun theDateIsWrittenInArabicIndicDigitsWithTheMonthByName() {
        assertEquals("٢ رجب ١٤٤٨ هـ", formatHijri(HijriDate(1448, 7, 2)))
        assertEquals("١ رمضان ١٤٤٧ هـ", formatHijri(HijriDate(1447, 9, 1)))
        assertEquals("١٥ ذو القعدة ١٤٤٨ هـ", formatHijri(HijriDate(1448, 11, 15)))
        assertEquals("محرم", HijriMonths.arabic(1))
        assertEquals("ذو الحجة", HijriMonths.arabic(12))
        assertEquals("", HijriMonths.arabic(13))
    }
}
