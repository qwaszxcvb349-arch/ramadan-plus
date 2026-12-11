package com.ramadanplus.ui.extras.radio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The radio catalogue the app ships, checked as data.
 *
 * Every assertion here is about what the screen will actually hand to the player: an https address
 * on the directory's own host, a name a person can read, and an id that can be stored. A station
 * that fails one of these is a row that plays nothing, which is worse than a row that is not there.
 *
 * The addresses themselves were verified by hand on 2026-12-11 (each answered 200 with
 * `content-type: audio/mpeg`); a JVM test cannot reach the network, and a test that pretended to
 * would be the kind of test he called worthless.
 */
class QuranRadioStationsTest {

    @Test
    fun `the catalogue is not empty and every id is unique`() {
        assertTrue("the radio must ship at least one station", QuranRadioStations.all.size >= 8)
        val ids = QuranRadioStations.all.map { it.id }
        assertEquals("two stations share an id", ids.size, ids.toSet().size)
    }

    @Test
    fun `every station is an https address on the directory host`() {
        QuranRadioStations.all.forEach { station ->
            assertTrue(
                "${station.id} is not a playable address: ${station.url}",
                QuranRadioStations.isStreamUrl(station.url),
            )
            assertTrue("${station.id} must start with https", station.url.startsWith("https://"))
            assertTrue(
                "${station.id} must be served from ${QuranRadioStations.STREAM_HOST}",
                station.url.startsWith("https://${QuranRadioStations.STREAM_HOST}/"),
            )
        }
    }

    @Test
    fun `an http address is refused, because the platform refuses it anyway`() {
        // The two live stations that redirect to an http edge: shipped, they would be dead buttons.
        assertFalse(QuranRadioStations.isStreamUrl("http://backup.qurango.net/radio/maher"))
        assertFalse(QuranRadioStations.isStreamUrl("https://stream.radiojar.com/8s5u5tpdtwzuv"))
        assertFalse(QuranRadioStations.isStreamUrl("https://backup.qurango.net/"))
        assertFalse(QuranRadioStations.isStreamUrl(""))
    }

    @Test
    fun `every station has an Arabic name and a kind`() {
        QuranRadioStations.all.forEach { station ->
            assertTrue("${station.id} has no name", station.nameAr.isNotBlank())
            assertTrue("${station.id} has no kind", station.kindAr.isNotBlank())
            assertTrue(
                "${station.id}'s name must be Arabic: ${station.nameAr}",
                station.nameAr.any { it in 'ء'..'ي' },
            )
            assertFalse(
                "${station.id}'s name must not be Latin: ${station.nameAr}",
                station.nameAr.any { it in 'a'..'z' || it in 'A'..'Z' },
            )
        }
    }

    @Test
    fun `the readings that are not Hafs are in the list`() {
        // A reader who follows ورش or قالون has to find their reading here, not a Hafs copy of it.
        val kinds = QuranRadioStations.all.map { it.kindAr }
        assertTrue("ورش is missing", kinds.any { it.contains("ورش") })
        assertTrue("قالون is missing", kinds.any { it.contains("قالون") })
        assertTrue("مجوّد is missing", kinds.any { it.contains("مجوّد") })
    }

    @Test
    fun `a stored station is restored, and an unknown one falls back to the first`() {
        val second = QuranRadioStations.all[1]
        assertEquals(second, QuranRadioStations.starting(second.id))
        assertEquals(QuranRadioStations.all.first(), QuranRadioStations.starting(null))
        assertEquals(QuranRadioStations.all.first(), QuranRadioStations.starting("no-such-station"))
        assertNotNull(QuranRadioStations.byId(second.id))
    }

    @Test
    fun `the title a row draws is the name and the reading`() {
        val station = QuranRadioStations.byId("abdulbasit_mojawwad")!!
        assertEquals("عبد الباسط عبد الصمد - مجوّد", station.titleAr)
    }
}
