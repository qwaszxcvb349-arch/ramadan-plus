package com.ramadanplus.ui.home

import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The home screen's text formats, pinned without a device. Times are built in Cairo's zone because
 * that is where the user is, and the same instant is then read in UTC to prove the zone is used.
 */
class HomeFormatTest {

    private val cairo: TimeZone = TimeZone.getTimeZone("Africa/Cairo")
    private val utc: TimeZone = TimeZone.getTimeZone("UTC")

    private fun instant(
        zone: TimeZone,
        year: Int,
        month: Int,
        day: Int,
        hour: Int,
        minute: Int,
        second: Int = 0,
    ): Long = Calendar.getInstance(zone).apply {
        clear()
        set(year, month, day, hour, minute, second)
    }.timeInMillis

    @Test
    fun latinDigitsBecomeArabicIndicAndNothingElseMoves() {
        assertEquals("٠", HomeFormat.arabicDigits(0))
        assertEquals("٦٠٤", HomeFormat.arabicDigits(604))
        assertEquals("١٢٣٤٥٦٧٨٩", HomeFormat.arabicDigits(123456789))
        assertEquals("١٢a٣", HomeFormat.digits("١٢a3"))
        assertEquals("الجزء ٣٠", HomeFormat.digits("الجزء 30"))
    }

    @Test
    fun clockReadsInTheGivenZoneWithArabicDigits() {
        val fajr = instant(cairo, 2026, Calendar.DECEMBER, 11, 5, 4)
        assertEquals("٥:٠٤ ص", HomeFormat.clock(fajr, cairo))
        assertEquals("٣:٠٤ ص", HomeFormat.clock(fajr, utc))
    }

    @Test
    fun clockUsesTwelveHoursWithTheRightHalfOfTheDay() {
        assertEquals("١:٠٧ م", HomeFormat.clock(instant(cairo, 2026, Calendar.DECEMBER, 11, 13, 7), cairo))
        assertEquals("١٢:٣٠ ص", HomeFormat.clock(instant(cairo, 2026, Calendar.DECEMBER, 11, 0, 30), cairo))
        assertEquals("١٢:٠٠ م", HomeFormat.clock(instant(cairo, 2026, Calendar.DECEMBER, 11, 12, 0), cairo))
        assertEquals("١١:٥٩ ص", HomeFormat.clock(instant(cairo, 2026, Calendar.DECEMBER, 11, 11, 59), cairo))
    }

    @Test
    fun countdownKeepsTheLargestUnitThatIsNotZero() {
        assertEquals("بعد ٢ س ١٤ د", HomeFormat.countdown((2 * 3600L + 14 * 60L) * 1000L))
        assertEquals("بعد ١٤ د ٣ ث", HomeFormat.countdown((14 * 60L + 3L) * 1000L))
        assertEquals("بعد ٤٥ ث", HomeFormat.countdown(45_000L))
    }

    @Test
    fun countdownSaysNowOnceTheMomentHasArrived() {
        assertEquals("الآن", HomeFormat.countdown(0L))
        assertEquals("الآن", HomeFormat.countdown(-5_000L))
    }

    @Test
    fun dateLineNamesTheWeekdayAndTheMonthInArabic() {
        assertEquals("الخميس ١٠ ديسمبر", HomeFormat.dateLine(instant(cairo, 2026, Calendar.DECEMBER, 10, 21, 0), cairo))
        assertEquals("الجمعة ١ يناير", HomeFormat.dateLine(instant(cairo, 2027, Calendar.JANUARY, 1, 9, 0), cairo))
    }

    @Test
    fun dateLineFollowsTheZoneAndNotTheDevice() {
        // 00:30 in Cairo is still the previous evening in UTC.
        val lateNight = instant(cairo, 2026, Calendar.DECEMBER, 11, 0, 30)
        assertEquals("الجمعة ١١ ديسمبر", HomeFormat.dateLine(lateNight, cairo))
        assertEquals("الخميس ١٠ ديسمبر", HomeFormat.dateLine(lateNight, utc))
    }
}
