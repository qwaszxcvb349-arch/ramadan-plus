package com.ramadanplus.core.design

import kotlin.math.abs
import kotlin.math.roundToInt

/*
 * The player bar's arithmetic and its labels, with no Compose and no player involved.
 *
 * These are the rules the bar was approved with on the Quran screens; they moved here with it, so
 * the same numbers hold wherever the bar is used, and they can be asserted on the JVM.
 */

/** The speeds the speed control offers, in order. */
val PLAYBACK_SPEEDS = listOf(0.75f, 1f, 1.25f, 1.5f)

/** mm:ss for a position. Negative positions read as the start. */
fun formatPosition(millis: Int): String {
    val safe = millis.coerceAtLeast(0)
    val seconds = safe / 1000
    return "%d:%02d".format(seconds / 60, seconds % 60)
}

/**
 * One number, isolated left-to-right.
 *
 * The isolate is load bearing: inside an Arabic paragraph the bidi algorithm is free to reorder
 * neutral runs, and "0:51" can reach the reader as "51:0". Each number is isolated on its own, and
 * the row places position and total explicitly rather than trusting a paragraph direction.
 */
fun isolate(text: String): String = "\u2066$text\u2069"

/** Fraction of the current item played, kept here so the bar and the caller agree. */
fun progressFraction(positionMs: Int, durationMs: Int): Float =
    if (durationMs <= 0) 0f else (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)

/** The position a seek fraction names. */
fun fractionToMillis(fraction: Float, durationMs: Int): Int =
    (fraction.coerceIn(0f, 1f) * durationMs).roundToInt()

/** The next speed in the cycle, so the control can never land on a value the player refuses. */
fun nextSpeed(current: Float): Float {
    val index = PLAYBACK_SPEEDS.indexOfFirst { abs(it - current) < 0.001f }
    return PLAYBACK_SPEEDS[(index + 1).mod(PLAYBACK_SPEEDS.size)]
}

/** How the speed reads on the bar: 0.75x, 1.0x, 1.25x, 1.5x. */
fun speedLabel(speed: Float): String {
    val hundredths = (speed * 100).roundToInt()
    val whole = hundredths / 100
    val fraction = hundredths % 100
    return when {
        fraction == 0 -> "$whole.0×"
        fraction % 10 == 0 -> "$whole.${fraction / 10}×"
        else -> "$whole.${fraction.toString().padStart(2, '0')}×"
    }
}
