package com.ramadanplus.ui.statuses

/**
 * §3.2's viewer tap zones: the right half goes to the next status, the left half to the previous.
 *
 * The spec fixes the sides rather than following the layout direction, which is the opposite of what
 * a mirrored reading would suggest and is exactly why it is written down: a status viewer is used with
 * one thumb, and the thumb expects "forward" to be where the content is going. Keeping the rule here
 * means the sides can be checked without a screen.
 */
object StatusViewerZones {

    enum class Side { RIGHT, LEFT }

    enum class Action { NEXT, PREVIOUS }

    /** Which half of a viewer of [width] a tap at [x] landed in. */
    fun side(x: Float, width: Float): Side {
        if (width <= 0f) return Side.LEFT
        return if (x >= width / 2f) Side.RIGHT else Side.LEFT
    }

    /** What a tap on that half does: right is forward, left is back, in both languages. */
    fun action(side: Side): Action = when (side) {
        Side.RIGHT -> Action.NEXT
        Side.LEFT -> Action.PREVIOUS
    }
}
