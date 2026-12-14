package com.ramadanplus.ui.chat

import androidx.compose.ui.graphics.Color

/**
 * §1.4's voice row, as arithmetic: how much of the wave is played, and the three speeds.
 *
 * The row's bars are an honest level line, not a drawing of somebody's voice - this app stores no
 * waveform and does not decode the audio to invent one. What playback does know is the position, and
 * that is enough to colour the bars that have been heard and to put the play head where the sound is.
 * Keeping the maths here means the played fraction is a number a test can check rather than a pixel
 * nobody measures.
 */
object VoicePlayback {

    /** §1.4's three speeds, in the order the pill cycles them. */
    val SPEEDS: List<Float> = listOf(1f, 1.5f, 2f)

    /**
     * The speed after this one, wrapping back to ١× after ٢×.
     *
     * A value that is none of the three counts as ١×, so the first tap on a pill left at some other
     * number moves to ١٫٥×. Treating it as "before ١×" instead made that first tap a control that did
     * nothing, which is the kind of no-op a person reads as a broken button.
     */
    fun next(speed: Float): Float {
        val at = SPEEDS.indexOfFirst { kotlin.math.abs(it - speed) < 0.001f }
        val from = if (at < 0) 0 else at
        return SPEEDS[(from + 1) % SPEEDS.size]
    }

    /**
     * The pill's label: «١×», «١٫٥×», «٢×».
     *
     * Written with the Arabic decimal separator U+066B rather than a dot, because a Latin "1.5x" in an
     * RTL row is reordered by the bidi algorithm into "x1.5" and reads as a different number.
     */
    fun speedLabel(speed: Float): String = when {
        kotlin.math.abs(speed - 2f) < 0.001f -> "٢×"
        kotlin.math.abs(speed - 1.5f) < 0.001f -> "١٫٥×"
        else -> "١×"
    }

    /** How many bars of [count] have been heard at [progress], clamped to the bar range. */
    fun playedBars(progress: Float, count: Int): Int {
        if (count <= 0) return 0
        val fraction = progress.coerceIn(0f, 1f)
        return (fraction * count).toInt().coerceIn(0, count)
    }

    /** §1.4's played colour: the accent in the dark, a darker green in the light where it must hold. */
    fun playedColor(night: Boolean): Color = if (night) Color(0xFF25D366) else Color(0xFF179E49)

    /** §1.4's unplayed colour, which has to stay visible on both canvases. */
    fun unplayedColor(night: Boolean): Color = if (night) Color(0xFF4D5B54) else Color(0xFF9AA69F)

    /**
     * Where the play head sits across a track of [trackWidth], or null before anything is played.
     *
     * At zero the row draws its resting dot at the start instead of a head, so a note nobody has
     * heard does not look as if it is playing from the beginning.
     */
    fun headOffset(progress: Float, trackWidth: Float): Float? {
        if (progress <= 0f) return null
        return (progress.coerceIn(0f, 1f) * trackWidth)
    }
}
