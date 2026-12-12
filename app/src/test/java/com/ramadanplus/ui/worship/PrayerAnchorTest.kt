package com.ramadanplus.ui.worship

import com.ramadanplus.core.prayer.PrayerCalculator
import com.ramadanplus.core.prayer.PrayerSettings
import com.ramadanplus.prayer.PrayerCities
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The anchor the timetable, the home card and the adhan alarm all compute from.
 *
 * The defect this pins: the home card and the alarm resolved the place separately, from two
 * stores, so a phone in Qena showed Cairo's Fajr on the card while the alarm was armed on Qena's.
 * Eleven minutes apart, on the first screen a person opens.
 */
class PrayerAnchorTest {

    private val cairo = PrayerCities.default
    private val qena = PrayerCities.byId("qena")

    /** The emulator's own position, and the one his phone was set to in the capture session. */
    private val qenaFix = Fix(latitude = 26.1551, longitude = 32.7160, atMillis = 0L)

    @Test
    fun `a position with no explicit choice settles on the city the phone is standing in`() {
        val anchor = resolveAnchor(CityMode.AUTO, qenaFix, cairo, chosen = false)

        assertEquals("the city must be the one the phone is standing in", "qena", anchor.city.id)
        assertTrue("the place must be the device's own coordinates", anchor.place.fromDevice)
        assertTrue("an allowed position is an answer", anchor.settled)
    }

    @Test
    fun `nothing settled means nothing drawn, not Cairo`() {
        val anchor = resolveAnchor(CityMode.AUTO, fix = null, savedCity = cairo, chosen = false)

        assertFalse("a default city is not an answer", anchor.settled)
    }

    @Test
    fun `a picked city settles it without a position`() {
        val anchor = resolveAnchor(CityMode.MANUAL, fix = null, savedCity = qena, chosen = true)

        assertTrue(anchor.settled)
        assertEquals("qena", anchor.city.id)
        assertFalse("a pick is the city's own coordinates, not a device fix", anchor.place.fromDevice)
    }

    @Test
    fun `a manual pick wins over a position, so the times do not jump under the person`() {
        val anchor = resolveAnchor(CityMode.MANUAL, qenaFix, cairo, chosen = true)

        assertEquals("cairo", anchor.city.id)
        assertFalse(anchor.place.fromDevice)
    }

    @Test
    fun `a provider answering 0,0 is not a position`() {
        val anchor = resolveAnchor(CityMode.AUTO, Fix(0.0, 0.0, 0L), cairo, chosen = false)

        assertFalse("the null island is a provider with no fix, not a place", anchor.settled)
        assertEquals("cairo", anchor.city.id)
    }

    @Test
    fun `the card and the alarm compute the same Fajr, and it is Qena's`() {
        val anchor = resolveAnchor(CityMode.AUTO, qenaFix, cairo, chosen = false)

        // What every caller now computes: from the anchor's place.
        val viaAnchor = PrayerCalculator.forDate(
            anchor.place.latitude,
            anchor.place.longitude,
            2026,
            12,
            13,
            PrayerSettings.DEFAULT,
        )
        val qenaCity = PrayerCalculator.forDate(
            qena.latitude,
            qena.longitude,
            2026,
            12,
            13,
            PrayerSettings.DEFAULT,
        )
        val cairoCity = PrayerCalculator.forDate(
            cairo.latitude,
            cairo.longitude,
            2026,
            12,
            13,
            PrayerSettings.DEFAULT,
        )

        // The fix is Qena's own coordinate, so the timetable is Qena's to the minute.
        assertEquals(qenaCity.fajr, viaAnchor.fajr)
        // And the test can fail: Cairo's Fajr for that morning is a different minute, which is the
        // eleven-minute disagreement that was on the card.
        assertNotEquals(
            "if Cairo and Qena agreed here the test would prove nothing",
            cairoCity.fajr,
            viaAnchor.fajr,
        )
    }
}
