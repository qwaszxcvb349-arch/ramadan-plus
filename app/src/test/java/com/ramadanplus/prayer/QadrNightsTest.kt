package com.ramadanplus.prayer

import com.ramadanplus.ui.worship.HijriDate
import com.ramadanplus.ui.worship.HijriMonths
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Which night the Laylat al-Qadr reminder lands on.
 *
 * The nights are the odd ones of the last ten: 21, 23, 25, 27 and 29 (and 30 when the month runs
 * thirty days). A reminder on an even night, or outside the last ten, would be a reminder for a
 * night the app itself does not call one of them.
 */
class QadrNightsTest {

    private fun scan(today: HijriDate, table: Map<Int, HijriDate>, lookahead: Int = 40): Int? =
        QadrNights.nextOddNightOffset(today, { table[it] }, lookahead)

    @Test
    fun tonightWhenTonightIsOne() {
        val today = HijriDate(1448, HijriMonths.RAMADAN, 25)
        assertEquals(0, scan(today, emptyMap()))
    }

    @Test
    fun theNextOddNightIsFound() {
        // 22 Ramadan is inside the last ten but an even night; the next odd one is 23.
        val today = HijriDate(1448, HijriMonths.RAMADAN, 22)
        val table = mapOf(1 to HijriDate(1448, HijriMonths.RAMADAN, 23))
        assertEquals(1, scan(today, table))
    }

    @Test
    fun theNightOfTheTwentySeventhIsOne() {
        val today = HijriDate(1448, HijriMonths.RAMADAN, 27)
        assertEquals(0, scan(today, emptyMap()))
    }

    @Test
    fun afterTheLastTenThereIsNothing() {
        // 2 Shawwal, and the scan runs out of table: no odd night inside the lookahead.
        val today = HijriDate(1448, HijriMonths.SHAWWAL, 2)
        assertNull(scan(today, emptyMap()))
    }

    @Test
    fun theScanStopsAtTheLookaheadRatherThanGuessing() {
        val today = HijriDate(1448, HijriMonths.SHAWWAL, 2)
        // A dense table, because the scan ends at the first day the calendar cannot name: only the
        // four hundredth day here is an odd night, and every day before it is an ordinary one.
        val dense = (1..400).associateWith { days ->
            if (days == 400) HijriDate(1449, HijriMonths.RAMADAN, 21) else HijriDate(1448, HijriMonths.SHAWWAL, 3)
        }
        assertNull("399 days of lookahead must not reach a night on day 400", scan(today, dense, lookahead = 399))
        assertEquals("the four hundredth day is an odd night and must be found", 400, scan(today, dense, lookahead = 400) ?: -1)
    }

    @Test
    fun aDateOutsideTheCalendarTableEndsTheScan() {
        val today = HijriDate(1448, HijriMonths.SHAWWAL, 2)
        // The provider answers null from the third day on, which is what the real calendar does past
        // the end of its own table.
        val partial = mapOf(1 to HijriDate(1448, HijriMonths.SHAWWAL, 3))
        assertNull(scan(today, partial))
    }
}
