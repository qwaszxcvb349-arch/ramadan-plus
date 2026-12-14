package com.ramadanplus.core.design.theme

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * The colour arithmetic behind the theme picker: OKLCH, WCAG contrast, and the one rule that makes a
 * free accent safe to offer.
 *
 * The user chooses a hue. The app chooses the lightness, because lightness is what decides whether
 * text can be read and a person picking a colour is not measuring anything. Every accent the picker
 * accepts is derived here and checked here, so the screen can never show a combination that fails:
 * a hue that cannot clear the floor on the current paper is refused, and [nearestPassing] finds the
 * closest hue that can, which is what the picker offers instead of silently dropping the choice.
 *
 * Pure Kotlin on purpose: no Android, no Compose, so the whole thing is decided by unit tests rather
 * than by looking at a phone.
 */
object AccentMath {

    /** Body text floor. */
    const val TEXT_FLOOR = 4.5

    /** Large text, icons and fills floor. */
    const val LARGE_FLOOR = 3.0

    /** Quran text and the hero prayer line, which is the strictest thing on the screen. */
    const val SCRIPTURE_FLOOR = 7.0

    /** The most chroma an accent may carry. Above this the hue stops reading as a hue on a phone. */
    const val MAX_CHROMA = 0.16

    /**
     * An accent for [hue] that clears [floor] against [paperArgb], as ARGB.
     *
     * The search walks lightness away from the paper until the floor is met, keeping the hue and
     * capping the chroma, then pulls the chroma back until the result is inside sRGB. A hue that
     * cannot clear the floor at any lightness returns null, and the caller refuses it.
     */
    fun accentFor(hue: Double, paperArgb: Int, floor: Double = TEXT_FLOOR): Int? {
        val paperL = luminance(paperArgb)
        // Text on light paper has to be darker; text on dark paper has to be lighter.
        val darken = paperL > 0.5
        val steps = 200
        for (i in 1..steps) {
            val t = i / steps.toDouble()
            // 0.18 is about as dark as a hue still reads as a hue, 0.92 about as light.
            val l = if (darken) 0.55 - 0.37 * t else 0.62 + 0.30 * t
            val argb = inGamut(Oklch(l, MAX_CHROMA, hue)) ?: continue
            // The first lightness that clears the floor, walking away from the paper: the least
            // drastic shade that is still readable, which is the one that keeps the chosen hue.
            if (contrast(argb, paperArgb) >= floor) return argb
        }
        return null
    }

    /**
     * The hue closest to [hue] that clears [floor] on [paperArgb], or null when none does.
     *
     * Used when the paper changes under a colour the person already chose: they are told, and this is
     * the shade offered, so the choice is moved rather than dropped.
     */
    fun nearestPassing(hue: Double, paperArgb: Int, floor: Double = TEXT_FLOOR): Int? {
        accentFor(hue, paperArgb, floor)?.let { return it }
        for (step in 1..180) {
            for (candidate in listOf(hue + step, hue - step)) {
                val wrapped = ((candidate % 360) + 360) % 360
                accentFor(wrapped, paperArgb, floor)?.let { return it }
            }
        }
        return null
    }

    /** Whether a colour can be used as accent text on [paperArgb] at [floor]. */
    fun passes(accentArgb: Int, paperArgb: Int, floor: Double = TEXT_FLOOR): Boolean =
        contrast(accentArgb, paperArgb) >= floor

    /** The readable one of a light and a dark ink on [backgroundArgb], for text drawn on the accent. */
    fun inkOn(backgroundArgb: Int, light: Int = 0xFFFFFFFF.toInt(), dark: Int = 0xFF111111.toInt()): Int =
        if (contrast(light, backgroundArgb) >= contrast(dark, backgroundArgb)) light else dark

    /** WCAG 2.x contrast ratio between two ARGB colours, 1.0 to 21.0. */
    fun contrast(a: Int, b: Int): Double {
        val la = luminance(a)
        val lb = luminance(b)
        val hi = maxOf(la, lb)
        val lo = minOf(la, lb)
        return (hi + 0.05) / (lo + 0.05)
    }

    /** WCAG relative luminance of an ARGB colour. */
    fun luminance(argb: Int): Double {
        val r = linear((argb shr 16) and 0xFF)
        val g = linear((argb shr 8) and 0xFF)
        val b = linear(argb and 0xFF)
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    /** A colour's hue in OKLCH degrees, for showing the picker where the current accent sits. */
    fun hueOf(argb: Int): Double {
        val r = linear((argb shr 16) and 0xFF)
        val g = linear((argb shr 8) and 0xFF)
        val b = linear(argb and 0xFF)
        val l = cbrt(0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b)
        val m = cbrt(0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b)
        val s = cbrt(0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b)
        val a = 1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s
        val bb = 0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s
        val hue = Math.toDegrees(kotlin.math.atan2(bb, a))
        return ((hue % 360) + 360) % 360
    }

    private fun linear(channel: Int): Double {
        val c = channel / 255.0
        return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }

    private fun cbrt(x: Double): Double = if (x < 0) -((-x).pow(1.0 / 3.0)) else x.pow(1.0 / 3.0)

    /**
     * OKLCH to ARGB, or null when the colour is outside sRGB at full chroma.
     *
     * A colour outside the gamut is not clamped per channel: clamping shifts the hue, and a shifted
     * hue is exactly what makes a picked colour look like a different colour than the one chosen.
     */
    fun inGamut(oklch: Oklch): Int? {
        toArgb(oklch)?.let { return it }
        // Chroma is reduced until the colour fits; 0 chroma is always inside sRGB. Clamping the
        // channels instead would shift the hue, which is the one thing a picked colour must keep.
        var c = oklch.c
        while (c > 0.0) {
            toArgb(oklch.copy(c = c))?.let { return it }
            c -= 0.004
        }
        return toArgb(oklch.copy(c = 0.0))
    }

    private fun toArgb(oklch: Oklch): Int? {
        val radians = Math.toRadians(oklch.h)
        val a = oklch.c * cos(radians)
        val b = oklch.c * sin(radians)
        val lPrime = oklch.l + 0.3963377774 * a + 0.2158037573 * b
        val mPrime = oklch.l - 0.1055613458 * a - 0.0638541728 * b
        val sPrime = oklch.l - 0.0894841775 * a - 1.2914855480 * b
        val l = lPrime * lPrime * lPrime
        val m = mPrime * mPrime * mPrime
        val s = sPrime * sPrime * sPrime
        val r = 4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s
        val g = -1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s
        val bl = -0.0041960863 * l - 0.7034186147 * m + 1.7076147010 * s
        if (r < -0.0001 || r > 1.0001 || g < -0.0001 || g > 1.0001 || bl < -0.0001 || bl > 1.0001) {
            return null
        }
        return 0xFF shl 24 or (encode(r) shl 16) or (encode(g) shl 8) or encode(bl)
    }

    private fun encode(linearChannel: Double): Int {
        val c = linearChannel.coerceIn(0.0, 1.0)
        val v = if (c <= 0.0031308) 12.92 * c else 1.055 * c.pow(1.0 / 2.4) - 0.055
        return Math.round(v * 255.0).toInt().coerceIn(0, 255)
    }

    /** A hue's distance on the colour wheel, for naming the nearest passing shade. */
    fun hueDistance(a: Double, b: Double): Double {
        val d = abs(a - b) % 360.0
        return if (d > 180) 360 - d else d
    }
}

/** A colour in OKLCH: lightness 0..1, chroma, hue in degrees. */
data class Oklch(val l: Double, val c: Double, val h: Double)
