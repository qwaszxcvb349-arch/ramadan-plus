package com.ramadanplus.core.design.theme

/**
 * What the theme picker says about a hue the person just chose.
 *
 * The approved rule is that a colour failing the floor is refused at the moment of picking, with the
 * reason in one line, and the nearest passing shade offered in its place. That is a decision with
 * three parts - is it accepted, what was its ratio, and what is offered instead - so it is a value
 * here rather than a chain of ifs in a composable, and the line the screen prints is written from
 * these numbers instead of being invented next to them.
 */
sealed class AccentDecision {

    /** The hue cleared the floor: this is the accent, and this is what it scores. */
    data class Accepted(val argb: Int, val ratio: Double) : AccentDecision()

    /**
     * The hue could not clear the floor at any lightness.
     *
     * [nearest] is the closest hue that does, or null when nothing on this paper does - which happens
     * on a paper so close to mid-grey that no accent reaches 4.5:1, and the screen then offers to
     * change the paper instead of pretending a shade exists.
     */
    data class Refused(
        val ratio: Double,
        val nearest: Int?,
        val nearestRatio: Double?,
        val nearestHue: Double?,
    ) : AccentDecision()
}

/** The picker's own arithmetic, so a screen never has to decide whether a colour is allowed. */
object AccentPicker {

    /**
     * Decides one pick.
     *
     * [floor] is 4.5 for text, 3.0 for large text and icons, and 7.0 for scripture; the caller passes
     * the strictest thing the accent will be drawn on, because a colour that only works for icons is
     * not an accent - it is an icon colour.
     */
    fun decide(hue: Double, paperArgb: Int, floor: Double = AccentMath.TEXT_FLOOR): AccentDecision {
        val wrapped = ((hue % 360) + 360) % 360
        AccentMath.accentFor(wrapped, paperArgb, floor)?.let { argb ->
            return AccentDecision.Accepted(argb, AccentMath.contrast(argb, paperArgb))
        }
        // What it scored at its best lightness, for the line that says why it was refused.
        val best = AccentMath.accentFor(wrapped, paperArgb, 0.0)
        val bestRatio = best?.let { AccentMath.contrast(it, paperArgb) } ?: 1.0
        val nearest = AccentMath.nearestPassing(wrapped, paperArgb, floor)
        return AccentDecision.Refused(
            ratio = bestRatio,
            nearest = nearest,
            nearestRatio = nearest?.let { AccentMath.contrast(it, paperArgb) },
            nearestHue = nearest?.let { AccentMath.hueOf(it) },
        )
    }

    /** The accent already stored, judged again because the paper under it may have changed. */
    fun recheck(storedArgb: Int, paperArgb: Int, floor: Double = AccentMath.TEXT_FLOOR): AccentDecision {
        val ratio = AccentMath.contrast(storedArgb, paperArgb)
        if (ratio >= floor) return AccentDecision.Accepted(storedArgb, ratio)
        val hue = AccentMath.hueOf(storedArgb)
        val nearest = AccentMath.nearestPassing(hue, paperArgb, floor)
        return AccentDecision.Refused(
            ratio = ratio,
            nearest = nearest,
            nearestRatio = nearest?.let { AccentMath.contrast(it, paperArgb) },
            nearestHue = nearest?.let { AccentMath.hueOf(it) },
        )
    }
}
