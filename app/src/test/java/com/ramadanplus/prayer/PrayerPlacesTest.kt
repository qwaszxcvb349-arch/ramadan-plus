package com.ramadanplus.prayer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Which coordinates the timetable is computed from.
 *
 * The rule that matters to a person: when the phone knows where it is and the screen is automatic,
 * the times are theirs, not the nearest governorate capital's. When it does not, the saved city is
 * still a real answer and the app must not fall back to a coordinate nobody measured.
 */
class PrayerPlacesTest {

    private val qena = PrayerCity("qena", "قنا", 26.1667, 32.7167)

    @Test
    fun `an automatic screen with a fix computes from the fix`() {
        val dendera = Position(26.1422, 32.6694)
        val place = PrayerPlaces.resolve(auto = true, position = dendera, city = qena)

        assertTrue(place.fromDevice)
        assertEquals(PrayerPlaces.FROM_DEVICE_LABEL, place.labelAr)
        assertEquals(26.1422, place.latitude, 1e-9)
        assertEquals(32.6694, place.longitude, 1e-9)
    }

    @Test
    fun `a manual choice wins over the phone's own position`() {
        val place = PrayerPlaces.resolve(auto = false, position = Position(26.1422, 32.6694), city = qena)

        assertFalse(place.fromDevice)
        assertEquals("قنا", place.labelAr)
        assertEquals(qena.latitude, place.latitude, 1e-9)
    }

    @Test
    fun `no fix means the saved city, not a coordinate nobody measured`() {
        val place = PrayerPlaces.resolve(auto = true, position = null, city = qena)
        assertFalse(place.fromDevice)
        assertEquals(qena.latitude, place.latitude, 1e-9)
    }

    @Test
    fun `a provider answering zero zero is treated as no fix`() {
        // Some providers answer 0,0 when they have nothing. A timetable for the Gulf of Guinea is
        // worse than the saved city.
        val place = PrayerPlaces.resolve(auto = true, position = Position(0.0, 0.0), city = qena)
        assertFalse(place.fromDevice)
        assertEquals("قنا", place.labelAr)
    }

    @Test
    fun `a coordinate outside the world is refused`() {
        val place = PrayerPlaces.resolve(auto = true, position = Position(120.0, 32.0), city = qena)
        assertFalse(place.fromDevice)
    }
}
