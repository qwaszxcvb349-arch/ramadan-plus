package com.ramadanplus.data

import com.ramadanplus.data.model.PointsEventKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The client's idea of an event and the contract's table have to agree, or the app would ask the
 * server for one thing and label it as another on screen.
 */
class PointsEventKindTest {

    @Test
    fun `every kind uses the wire name from the contract`() {
        val expected = mapOf(
            "quran_page" to PointsEventKind.QuranPage,
            "morning_adhkar" to PointsEventKind.MorningAdhkar,
            "evening_adhkar" to PointsEventKind.EveningAdhkar,
            "daily_deed" to PointsEventKind.DailyDeed,
            "wird_complete" to PointsEventKind.WirdComplete,
            "fajr_record" to PointsEventKind.FajrRecord,
            "khatma_complete" to PointsEventKind.KhatmaComplete,
        )
        assertEquals(expected.size, PointsEventKind.entries.size)
        for ((wire, kind) in expected) {
            assertEquals(wire, kind.wire)
            assertEquals(kind, PointsEventKind.fromWire(wire))
        }
    }

    @Test
    fun `the award table matches the contract`() {
        // Contract section 7: quran_page 5, morning_adhkar 10, evening_adhkar 10, daily_deed 15,
        // wird_complete 20, fajr_record 25, khatma_complete 200.
        assertEquals(5, PointsEventKind.QuranPage.award.points)
        assertEquals(10, PointsEventKind.MorningAdhkar.award.points)
        assertEquals(10, PointsEventKind.EveningAdhkar.award.points)
        assertEquals(15, PointsEventKind.DailyDeed.award.points)
        assertEquals(20, PointsEventKind.WirdComplete.award.points)
        assertEquals(25, PointsEventKind.FajrRecord.award.points)
        assertEquals(200, PointsEventKind.KhatmaComplete.award.points)
    }

    @Test
    fun `an unknown kind is not silently mapped`() {
        assertNull(PointsEventKind.fromWire("free_points"))
    }
}
