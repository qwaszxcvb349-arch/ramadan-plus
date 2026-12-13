package com.ramadanplus.core.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * The Water Glass surface, applied to a bar.
 *
 * A glass bar here is a gradient and a rim, not a blur, and both reasons are practical:
 *
 *  - **There is nothing behind it to blur.** The bottom bar is in the Scaffold's `bottomBar` slot,
 *    so the content is laid out above it rather than under it. A blur would sample the colour the
 *    bar is already drawn on, and cost a RenderEffect (API 31+, with a fallback path below it) for
 *    a change nobody could see.
 *  - **The two tones it moves between are the app's own two papers**, and both are already held to
 *    the text contrast the palette's test measures. So the labels keep the contrast they had
 *    before this was drawn, which is the one thing a surface treatment must not spend.
 *
 * [content] is laid out exactly as it was: no size, padding or position is touched, and this only
 * draws underneath it. That matters because the bar is under review screen by screen right now.
 */
@Composable
fun GlassBarSurface(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val top = MaterialTheme.colorScheme.surface
    val bottom = MaterialTheme.colorScheme.background
    val rim = Color(GlassBarStops.rim)
    Box(
        modifier = modifier
            .background(Brush.verticalGradient(listOf(top, bottom)))
            .drawBehind {
                // The rim: one hairline at the top edge, where a glass edge catches the light. It
                // is drawn inside the box's own bounds, so it cannot add a pixel of height.
                val thickness = 1.dp.toPx()
                drawLine(
                    color = rim.copy(alpha = RIM_ALPHA),
                    start = Offset(0f, thickness / 2f),
                    end = Offset(size.width, thickness / 2f),
                    strokeWidth = thickness,
                )
            },
    ) {
        content()
    }
}

/**
 * The rim at 55%: visible as an edge on cream, and quiet enough that it does not read as a divider
 * drawn across the screen. A full-strength gold line on a bar that scrolls sideways pulls the eye
 * to the bar instead of the screen above it.
 */
private const val RIM_ALPHA: Float = 0.55f
