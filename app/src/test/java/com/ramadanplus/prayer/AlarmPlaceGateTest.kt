package com.ramadanplus.prayer

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The rule that decides whether an alarm may be armed.
 *
 * An alarm computed for the wrong city rings at the wrong minute, and the wrong adhan at Fajr is
 * worse than no screen at all. So the alarm waits for an answer: the position allowed, or a city
 * picked. The exception is an install from before this rule existed, where a city that is not the
 * default is itself the answer - stopping those people's adhan to make the rule tidy would be a
 * worse defect than the one being fixed.
 */
class AlarmPlaceGateTest {

    private val cairo = PrayerCities.default
    private val qena = PrayerCities.byId("qena")

    @Test
    fun `the default city with no answer is not settled`() {
        assertFalse(alarmPlaceSettled(cairo, explicitChoice = false))
    }

    @Test
    fun `an allowed position settles it even on the default city`() {
        assertTrue(alarmPlaceSettled(cairo, explicitChoice = true))
    }

    @Test
    fun `a chosen city settles it without the flag, which is what an older install looks like`() {
        assertTrue(alarmPlaceSettled(qena, explicitChoice = false))
    }

    @Test
    fun `the default city really is Cairo, so the rule above is about the case he hit`() {
        assertTrue(cairo.id == "cairo")
        assertFalse("Qena must not be the default, or this test proves nothing", qena.id == cairo.id)
    }
}
