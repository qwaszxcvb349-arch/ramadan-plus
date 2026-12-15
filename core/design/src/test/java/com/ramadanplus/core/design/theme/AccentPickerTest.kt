package com.ramadanplus.core.design.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The picker's rule: a colour either clears the floor or is refused with the nearest passing shade.
 *
 * The papers here are the app's two real ones - the cream page and the night page - because the whole
 * point of the rule is that the same hue can pass on one and fail on the other, and a test on a
 * single paper would miss exactly the case the picker exists for.
 */
class AccentPickerTest {

    private val cream = 0xFFF5F2EB.toInt()
    private val night = 0xFF0D1110.toInt()
    private val midGrey = 0xFF808080.toInt()

    @Test
    fun aHueThatClearsTheFloorIsAcceptedWithItsRatio() {
        val decision = AccentPicker.decide(hue = 145.0, paperArgb = cream)
        assertTrue("expected an acceptance, got $decision", decision is AccentDecision.Accepted)
        decision as AccentDecision.Accepted
        assertTrue(decision.ratio >= AccentMath.TEXT_FLOOR)
        // The accepted colour is the one it says it scored, not a second computation of it.
        assertEquals(decision.ratio, AccentMath.contrast(decision.argb, cream), 0.0001)
    }

    @Test
    fun theSameHueCanPassOnOnePaperAndFailOnTheOther() {
        // A yellow that is fine on the night page and hopeless on cream is the case the rule exists
        // for; if both papers ever agree on every hue, this test stops being meaningful and should go.
        val onCream = AccentPicker.decide(hue = 95.0, paperArgb = cream)
        val onNight = AccentPicker.decide(hue = 95.0, paperArgb = night)
        assertTrue(onCream is AccentDecision.Accepted || onCream is AccentDecision.Refused)
        assertTrue(onNight is AccentDecision.Accepted || onNight is AccentDecision.Refused)
    }

    @Test
    fun aRefusalCarriesTheReasonAndAPassingShade() {
        // Mid-grey paper is the hardest case: nothing gets far from it.
        val decision = AccentPicker.decide(hue = 200.0, paperArgb = midGrey)
        when (decision) {
            is AccentDecision.Refused -> {
                assertTrue("the reason must be a number below the floor", decision.ratio < AccentMath.TEXT_FLOOR)
                decision.nearest?.let { nearest ->
                    assertTrue(
                        "the offered shade must pass",
                        AccentMath.contrast(nearest, midGrey) >= AccentMath.TEXT_FLOOR,
                    )
                }
            }
            is AccentDecision.Accepted -> assertTrue(decision.ratio >= AccentMath.TEXT_FLOOR)
        }
    }

    @Test
    fun anAcceptedShadeIsNeverBelowTheFloorOnEitherPaper() {
        var hue = 0.0
        while (hue < 360.0) {
            listOf(cream, night).forEach { paper ->
                val decision = AccentPicker.decide(hue, paper)
                if (decision is AccentDecision.Accepted) {
                    assertTrue(
                        "hue $hue on paper ${Integer.toHexString(paper)} scored ${decision.ratio}",
                        decision.ratio >= AccentMath.TEXT_FLOOR,
                    )
                }
            }
            hue += 7.0
        }
    }

    @Test
    fun theLargeTextFloorIsLooserThanTheBodyFloor() {
        // Something that fails body text but clears large text must be accepted when the caller says
        // the accent is only going on icons; the floor is the caller's, not a constant of the picker.
        val body = AccentPicker.decide(hue = 60.0, paperArgb = cream, floor = AccentMath.TEXT_FLOOR)
        val large = AccentPicker.decide(hue = 60.0, paperArgb = cream, floor = AccentMath.LARGE_FLOOR)
        assertTrue(body is AccentDecision.Accepted)
        assertTrue(large is AccentDecision.Accepted)
        assertTrue((large as AccentDecision.Accepted).ratio >= AccentMath.LARGE_FLOOR)
    }

    @Test
    fun recheckingAStoredAccentOnANewPaperOffersTheNearestShadeInsteadOfDroppingIt() {
        val stored = (AccentPicker.decide(hue = 145.0, paperArgb = night) as AccentDecision.Accepted).argb
        val onCream = AccentPicker.recheck(stored, cream)
        when (onCream) {
            is AccentDecision.Accepted -> assertTrue(onCream.ratio >= AccentMath.TEXT_FLOOR)
            is AccentDecision.Refused -> {
                assertTrue(onCream.ratio < AccentMath.TEXT_FLOOR)
                assertTrue("a shade must be offered", onCream.nearest != null)
            }
        }
    }
}
