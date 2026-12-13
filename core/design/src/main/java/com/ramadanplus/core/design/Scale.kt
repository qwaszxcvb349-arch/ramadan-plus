package com.ramadanplus.core.design

/**
 * The spacing the screens already use, as one scale in dp, with no Compose type in it.
 *
 * The numbers are read from the approved screens, not chosen: 16.dp is the screen edge and the card
 * inset (used 29 times), 12.dp is the gap above and below a list row's text and between the lines of
 * one stack (13 times), 8.dp is the gap between chips, 4.dp between a label and the value under it.
 *
 * Integers here, `Dp` in [Space]: a scale is a decision about numbers, and the numbers can be
 * asserted on the JVM without a device.
 */
object SpaceScale {
    const val hairline = 1
    const val xxs = 2
    const val xs = 4
    const val s = 6
    const val sm = 8
    const val m = 12
    const val l = 16
    const val xl = 20
    const val xxl = 24
    const val xxxl = 32

    /** The smallest comfortable control, and the gap the redesign uses between a hero and a list. */
    const val touch = 48

    /** The scale in order, smallest first. */
    val steps: List<Int> = listOf(hairline, xxs, xs, s, sm, m, l, xl, xxl, xxxl, touch)
}

/**
 * The sizes the screens draw, as plain integers first, for the same reason as [SpaceScale].
 */
object SizeScale {
    /** Every control is at least this across, so a thumb can hit it. */
    const val touchTarget = 48
    const val playerControl = 48
    const val playerPlay = 64
    const val playerSmallControl = 40
    const val playerSliderHeight = 28
    const val medallion = 32
    const val medallionLarge = 56

    /** The star in a section divider: small enough to read as a full stop, not as a badge. */
    const val starSmall = 12
}
