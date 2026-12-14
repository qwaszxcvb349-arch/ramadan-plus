package com.ramadanplus.ui.chat

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * §1.5's composer pill, as arithmetic instead of a magic height.
 *
 * The spec draws the pill at 48dp for one line of text, growing to 136dp at five lines and scrolling
 * inside itself after that, with the radius tightening from 24 to 20 once the text wraps. Those three
 * numbers are the whole of the pill's behaviour, so they live here where a test can read them: a
 * composer that grows by a different step than the table says is a difference nobody would notice in
 * a screenshot of a single-line message.
 */
object ComposerPillGeometry {

    /** The height of the pill with this many lines of text in it. */
    fun height(lines: Int): Dp = when {
        lines <= 1 -> 48.dp
        lines >= MAX_LINES -> 136.dp
        else -> {
            // Five steps between 48 and 136, so each extra line adds 22dp and the last line lands
            // exactly on the table's number instead of a pixel short of it.
            val step = (136 - 48) / (MAX_LINES - 1)
            48.dp + (step * (lines - 1)).dp
        }
    }

    /** 24dp at one line, 20dp once the text wraps: a tall pill with a tight radius looks pinched. */
    fun radius(lines: Int): Dp = if (lines <= 1) 24.dp else 20.dp

    /** After this many lines the field scrolls inside the pill rather than growing further. */
    const val MAX_LINES: Int = 5

    /** The focus border's width, §1.5: 1.5dp and the accent colour. */
    val FOCUS_BORDER: Dp = 1.5.dp

    /** How many lines a draft will draw, from its own line breaks, capped at [MAX_LINES]. */
    fun lineCount(draft: String): Int {
        if (draft.isEmpty()) return 1
        val breaks = draft.count { it == '\n' } + 1
        return breaks.coerceIn(1, MAX_LINES)
    }
}
