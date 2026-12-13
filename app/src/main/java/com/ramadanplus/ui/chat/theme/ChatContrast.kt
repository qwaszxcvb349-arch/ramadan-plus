package com.ramadanplus.ui.chat.theme

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * §14 X4's arithmetic: the contrast behind every choice the picker offers.
 *
 * The numbers are WCAG 2's relative luminance and contrast ratio, which is what §14's own table is
 * computed with: all five rows of X4's table reproduce here to the hundredth (5.53, 5.53, 5.43,
 * 5.60, 5.51 for the text and 3.06, 3.05, 3.00, 3.09, 3.04 for the tick), and the derivation below
 * lands on the doc's five shades within two steps of any one channel. That is the check that this
 * file is the doc's method and not a lookalike.
 *
 * The derivation, in one sentence: the bubble keeps the accent's hue and saturation and is darkened
 * until the bubble's own text clears 4.5:1 and the read tick clears 3:1. The tick is the binding
 * constraint - it is the lighter of the two, so it decides where the darkening stops - which is why
 * the doc's table shows the tick at 3.00-3.09 and the text at 5.43-5.60.
 *
 * By day the same rule would darken the bubble, and a dark bubble is not what the day theme draws:
 * WhatsApp's own day bubble is a pale green. So the day shade is the accent's hue at the day
 * bubble's own saturation and value, and the floor it has to clear is its ink text. The tick floor
 * does not apply by day, because the read tick on WhatsApp's day bubble is blue on pale green by
 * design (2.13:1 on white), and §1 keeps that as a matching row rather than a customisation.
 */
object ChatContrast {

    /** §14: text has to clear 4.5:1, a mark 3:1. */
    const val MIN_TEXT: Double = 4.5
    const val MIN_MARK: Double = 3.0

    /** §1/§2: the text on a bubble in each theme, and the tick that says "read". */
    private const val NIGHT_TEXT: Long = 0xFFE9EDEF
    private const val DAY_TEXT: Long = 0xFF111B21
    private const val READ_TICK: Long = 0xFF53BDEB

    /** §2/§1: WhatsApp's own two bubbles. With the default accent these are what is drawn. */
    const val NIGHT_BUBBLE: Long = 0xFF005C4B
    const val DAY_BUBBLE: Long = 0xFFD9FDD3

    /**
     * The day shade's saturation and value, read off [DAY_BUBBLE] itself - it is a pale green at
     * 0.17 and 0.99 - so the day shade of any accent is a pastel of the same weight as the bubble
     * WhatsApp draws by day. It is not a replacement for that bubble: with the default accent the
     * derivation does not run at all, and `#D9FDD3` is drawn exactly.
     */
    private const val DAY_SATURATION = 0.166
    private const val DAY_VALUE = 0.992

    /** WCAG relative luminance of one colour, alpha ignored. */
    fun luminance(argb: Long): Double {
        val r = channel(argb, 16)
        val g = channel(argb, 8)
        val b = channel(argb, 0)
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    private fun channel(argb: Long, shift: Int): Double {
        val value = ((argb shr shift) and 0xFF).toDouble() / 255.0
        return if (value <= 0.04045) value / 12.92 else ((value + 0.055) / 1.055).pow(2.4)
    }

    /** WCAG contrast between two colours, from 1 to 21. */
    fun ratio(a: Long, b: Long): Double {
        val first = luminance(a)
        val second = luminance(b)
        val high = max(first, second)
        val low = min(first, second)
        return (high + 0.05) / (low + 0.05)
    }

    /** §1/§2: the colour a bubble's own text is drawn in, by theme. */
    fun bubbleText(night: Boolean): Long = if (night) NIGHT_TEXT else DAY_TEXT

    fun textRatio(bubble: Long, night: Boolean): Double = ratio(bubbleText(night), bubble)

    fun markRatio(bubble: Long): Double = ratio(READ_TICK, bubble)

    /** X4: does this bubble keep its own text readable, and (at night) the read tick visible? */
    fun passes(bubble: Long, night: Boolean): Boolean =
        textRatio(bubble, night) >= MIN_TEXT && (!night || markRatio(bubble) >= MIN_MARK)

    /**
     * The bubble an accent derives, or null when no shade of that hue passes.
     *
     * Null is not a failure to hide: it is X4 doing its job. The sheet leaves the accent out of its
     * row instead of offering a colour it would then have to apologise for.
     */
    fun bubbleFor(accent: ChatAccent, night: Boolean): Long? {
        if (accent.isDefault) return if (night) NIGHT_BUBBLE else DAY_BUBBLE
        val hsv = hsvOf(accent.argb)
        if (night) {
            // Contrast only rises as the bubble darkens, so the lightest value that still passes is
            // found by bisection: that keeps the shade as close to the accent as the floors allow.
            var low = 0.0
            var high = hsv[2]
            var best: Long? = null
            repeat(40) {
                val mid = (low + high) / 2.0
                val candidate = argbOf(hsv[0], hsv[1], mid)
                if (passes(candidate, true)) {
                    best = candidate
                    low = mid
                } else {
                    high = mid
                }
            }
            return best
        }
        var value = DAY_VALUE
        repeat(24) {
            val candidate = argbOf(hsv[0], DAY_SATURATION, value)
            if (passes(candidate, false)) return candidate
            value -= 0.03
        }
        return null
    }

    /** Hue in degrees, saturation and value from 0 to 1. */
    fun hsvOf(argb: Long): DoubleArray {
        val r = ((argb shr 16) and 0xFF).toDouble() / 255.0
        val g = ((argb shr 8) and 0xFF).toDouble() / 255.0
        val b = (argb and 0xFF).toDouble() / 255.0
        val high = max(r, max(g, b))
        val low = min(r, min(g, b))
        val delta = high - low
        val hue = when {
            delta == 0.0 -> 0.0
            high == r -> 60.0 * (((g - b) / delta) % 6.0)
            high == g -> 60.0 * (((b - r) / delta) + 2.0)
            else -> 60.0 * (((r - g) / delta) + 4.0)
        }
        val saturation = if (high == 0.0) 0.0 else delta / high
        return doubleArrayOf(if (hue < 0.0) hue + 360.0 else hue, saturation, high)
    }

    /** An opaque colour from a hue, a saturation and a value. */
    fun argbOf(hue: Double, saturation: Double, value: Double): Long {
        val chroma = value * saturation
        val position = ((if (hue < 0.0) hue + 360.0 else hue) % 360.0) / 60.0
        val second = chroma * (1.0 - abs((position % 2.0) - 1.0))
        val r: Double
        val g: Double
        val b: Double
        when {
            position < 1.0 -> { r = chroma; g = second; b = 0.0 }
            position < 2.0 -> { r = second; g = chroma; b = 0.0 }
            position < 3.0 -> { r = 0.0; g = chroma; b = second }
            position < 4.0 -> { r = 0.0; g = second; b = chroma }
            position < 5.0 -> { r = second; g = 0.0; b = chroma }
            else -> { r = chroma; g = 0.0; b = second }
        }
        val floor = value - chroma
        return 0xFF000000L or (byteOf(r + floor) shl 16) or (byteOf(g + floor) shl 8) or byteOf(b + floor)
    }

    private fun byteOf(value: Double): Long =
        (max(0.0, min(1.0, value)) * 255.0 + 0.5).toLong()

    /** `5.53` for a ratio, for the line the sheet prints under the derived bubble. */
    fun format(value: Double): String = String.format(java.util.Locale.US, "%.2f", value)
}
