package com.ramadanplus.core.design.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The accent rule, checked as arithmetic rather than promised in a document.
 *
 * What this has to prove before the picker ships: a hue offered to a person always lands on text
 * that can be read on the paper behind it, on the cream paper and on the night paper, for every hue
 * on the wheel; a colour that cannot be read is refused rather than accepted; and the shade offered
 * when the paper changes really does pass.
 */
class AccentMathTest {

    private val cream = 0xFFF6F1E8.toInt()
    private val night = 0xFF0D1524.toInt()

    @Test
    fun theKnownAnchorsMeasureWhatWcagSaysTheyMeasure() {
        // Black on white is the maximum ratio WCAG defines, and a colour against itself is the
        // minimum. If these two are right, the rest of the arithmetic is anchored.
        assertEquals(21.0, AccentMath.contrast(0xFF000000.toInt(), 0xFFFFFFFF.toInt()), 0.01)
        assertEquals(1.0, AccentMath.contrast(0xFF123456.toInt(), 0xFF123456.toInt()), 0.001)
    }

    @Test
    fun everyHueOnTheWheelGetsAReadableAccentOnCreamPaper() {
        for (hue in 0 until 360 step 5) {
            val accent = AccentMath.accentFor(hue.toDouble(), cream)
            assertNotNull("hue $hue produced no accent on cream", accent)
            val ratio = AccentMath.contrast(accent!!, cream)
            assertTrue(
                "hue $hue is only ${"%.2f".format(ratio)}:1 on cream",
                ratio >= AccentMath.TEXT_FLOOR,
            )
        }
    }

    @Test
    fun everyHueOnTheWheelGetsAReadableAccentOnNightPaper() {
        for (hue in 0 until 360 step 5) {
            val accent = AccentMath.accentFor(hue.toDouble(), night)
            assertNotNull("hue $hue produced no accent on night", accent)
            val ratio = AccentMath.contrast(accent!!, night)
            assertTrue(
                "hue $hue is only ${"%.2f".format(ratio)}:1 on night",
                ratio >= AccentMath.TEXT_FLOOR,
            )
        }
    }

    @Test
    fun theStricterFloorIsMetOrTheColourIsRefused() {
        // Scripture and the hero prayer line ask for 7:1. Every hue either clears it or is refused;
        // nothing comes back that only looks close.
        for (hue in 0 until 360 step 10) {
            val accent = AccentMath.accentFor(hue.toDouble(), cream, AccentMath.SCRIPTURE_FLOOR)
            if (accent != null) {
                assertTrue(
                    "hue $hue came back for 7:1 at ${"%.2f".format(AccentMath.contrast(accent, cream))}:1",
                    AccentMath.contrast(accent, cream) >= AccentMath.SCRIPTURE_FLOOR,
                )
            }
        }
    }

    @Test
    fun aHueThatCannotPassIsMovedToTheNearestShadeThatDoes() {
        // The paper changed under a colour the person chose: the picker must offer a passing shade,
        // not drop the choice. Whatever comes back has to clear the floor on the new paper.
        for (hue in 0 until 360 step 15) {
            val offered = AccentMath.nearestPassing(hue.toDouble(), night)
            assertNotNull("no passing shade near hue $hue on night", offered)
            assertTrue(AccentMath.passes(offered!!, night, AccentMath.TEXT_FLOOR))
        }
    }

    @Test
    fun theInkOnAnAccentIsTheOneThatCanBeRead() {
        // An accent derived for text on cream is dark, so the readable ink on it is the light one -
        // the first version of this test expected dark ink on a "yellow" accent that came back
        // olive, which was the test being wrong about what an accent on cream is. What the rule
        // promises is the better of the two, whichever that is.
        for (hue in 0 until 360 step 30) {
            val accent = AccentMath.accentFor(hue.toDouble(), cream)!!
            val ink = AccentMath.inkOn(accent)
            val other = if (ink == 0xFFFFFFFF.toInt()) 0xFF111111.toInt() else 0xFFFFFFFF.toInt()
            assertTrue(
                "hue $hue: the chosen ink is not the more readable one",
                AccentMath.contrast(ink, accent) >= AccentMath.contrast(other, accent),
            )
        }
    }

    @Test
    fun aColourOutsideSrgbIsPulledInWithoutChangingItsHue() {
        // Chroma 0.4 is beyond sRGB for every hue; the result has to be a real colour with the hue
        // it was asked for, not a clamped per-channel approximation of it.
        for (hue in listOf(20.0, 140.0, 260.0, 330.0)) {
            val argb = AccentMath.inGamut(Oklch(0.6, 0.4, hue))
            assertNotNull("hue $hue could not be brought into sRGB", argb)
            val distance = AccentMath.hueDistance(AccentMath.hueOf(argb!!), hue)
            assertTrue("hue $hue came back as ${AccentMath.hueOf(argb)}", distance <= 2.0)
        }
    }

    @Test
    fun theHueOfAChosenColourComesBackWhereItStarted() {
        val accent = AccentMath.accentFor(140.0, cream)!!
        val distance = AccentMath.hueDistance(AccentMath.hueOf(accent), 140.0)
        assertTrue("the derived green came back as hue ${AccentMath.hueOf(accent)}", distance <= 2.0)
    }

    @Test
    fun nothingAtAllIsNotAPassingColour() {
        // The guard the picker uses: a colour equal to the paper is 1:1 and must never be accepted.
        assertTrue(!AccentMath.passes(cream, cream))
    }
}
