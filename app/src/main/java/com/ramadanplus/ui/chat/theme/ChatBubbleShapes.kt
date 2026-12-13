package com.ramadanplus.ui.chat.theme

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.ramadanplus.ui.chat.ChatBubbleShape
import com.ramadanplus.ui.chat.ChatSurface

/**
 * §14 X2: the silhouette a bubble is drawn with.
 *
 * §14 says the shape changes the radius and the tail and nothing else - the colours, the padding,
 * the time and the tick are the same in every shape - so the two new shapes here take their tail
 * measurements from §3's tokens rather than restating them, and they reserve the same strip for the
 * tail that §3's own bubble does. Text therefore sits at the same place in all three.
 *
 * The WhatsApp shape is not re-drawn: it is `ChatBubbleShape` from `ChatSurface`, the one the
 * conversation already draws, so choosing it changes nothing at all.
 */

/**
 * X2 names 12 for the WhatsApp shape; §3 measured WhatsApp's own bubble at 14.6dp and the token
 * table carries that as `ChatSurface.bubbleRadius`. The default shape is the one that has to keep
 * the matching row, so it keeps the measured value and follows the token table if that number
 * changes. `WHATSAPP_RADIUS_ALT` is X2's number, kept here so the difference is written down
 * instead of argued with.
 */
private val ROUND_RADIUS: Dp = 18.dp
private val SQUARE_RADIUS: Dp = 4.dp

/** X2's own figure for the WhatsApp shape, unused by default. See the note above. */
const val WHATSAPP_RADIUS_ALT: Float = 12f

private enum class BubbleTail { SQUARE, ROUNDED, NONE }

/** The shape a bubble with this sender and this style draws with. */
fun chatBubbleShape(mine: Boolean, style: ChatBubbleStyle): Shape = when (style) {
    ChatBubbleStyle.WHATSAPP -> ChatBubbleShape(mine = mine)
    ChatBubbleStyle.ROUND -> TailedBubbleShape(mine = mine, radius = ROUND_RADIUS, tail = BubbleTail.ROUNDED)
    ChatBubbleStyle.SQUARE -> TailedBubbleShape(mine = mine, radius = SQUARE_RADIUS, tail = BubbleTail.NONE)
}

/**
 * A rounded rectangle whose tail sits on the corner nearest the sender's edge, exactly where §3
 * puts the tail of the WhatsApp bubble: my own message sits at the end of the row, theirs at the
 * start, and end and start follow the layout direction. So the tail is on the left when I wrote it
 * in Arabic and on the right when they did, and the English mirror is the same code.
 *
 * A rounded tail is the same tail with a curved outer edge instead of a straight one; the square
 * shape has no tail, and no strip is reserved for one, so its text sits symmetrically.
 */
private class TailedBubbleShape(
    private val mine: Boolean,
    private val radius: Dp,
    private val tail: BubbleTail,
) : Shape {

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val radiusPx = with(density) { radius.toPx() }
        val tailWidth = with(density) { ChatSurface.tailWidth.toPx() }
        val tailHeight = with(density) { ChatSurface.tailHeight.toPx() }

        val tailOnLeft = if (layoutDirection == LayoutDirection.Rtl) mine else !mine
        val strip = if (tail == BubbleTail.NONE) 0f else tailWidth
        val bodyLeft = if (tailOnLeft) strip else 0f
        val bodyRight = if (tailOnLeft) size.width else size.width - strip

        val corner = CornerRadius(radiusPx)
        val path = Path().apply {
            addRoundRect(
                RoundRect(
                    left = bodyLeft,
                    top = 0f,
                    right = bodyRight,
                    bottom = size.height,
                    topLeftCornerRadius = corner,
                    topRightCornerRadius = corner,
                    bottomLeftCornerRadius = corner,
                    bottomRightCornerRadius = corner,
                ),
            )
        }

        if (tail != BubbleTail.NONE) {
            val edge = if (tailOnLeft) bodyLeft else bodyRight
            val outer = if (tailOnLeft) 0f else size.width
            val tailPath = Path().apply {
                moveTo(edge, size.height - tailHeight)
                if (tail == BubbleTail.ROUNDED) {
                    quadraticBezierTo(outer, size.height - tailHeight, outer, size.height)
                } else {
                    lineTo(outer, size.height)
                }
                lineTo(edge, size.height)
                close()
            }
            path.addPath(tailPath)
        }

        return Outline.Generic(path)
    }
}
