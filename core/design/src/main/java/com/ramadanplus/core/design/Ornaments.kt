package com.ramadanplus.core.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp

/** How thick the medallion's ring is, as a fraction of its diameter. */
private const val RING_STROKE_FRACTION = 0.07f

/**
 * A single-circle medallion: one ring, one glyph inside it.
 *
 * One ring, drawn once. The printed page's double circle came from adding the ayah marker in front
 * of digits a font already framed, and the same mistake is easy to make here by passing
 * [ArabicText.ayahMarker] as [text]; pass [ArabicText.digits] instead when the medallion stands for
 * an ayah number.
 *
 * Used for what the app already circles: a surah number, a level, a badge, a friend's initial.
 */
@Composable
fun Medallion(
    text: String,
    modifier: Modifier = Modifier,
    size: Dp = Sizes.medallion,
    ring: Color = MaterialTheme.colorScheme.primary,
    fill: Color = Color.Transparent,
    textStyle: TextStyle = MaterialTheme.typography.labelMedium,
    textColor: Color = MaterialTheme.colorScheme.primary,
) {
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(size)) {
            val diameter = this.size.minDimension
            val strokeWidth = diameter * RING_STROKE_FRACTION
            val radius = (diameter - strokeWidth) / 2f
            if (fill != Color.Transparent) {
                drawCircle(color = fill, radius = radius)
            }
            drawCircle(color = ring, radius = radius, style = Stroke(width = strokeWidth))
        }
        Text(text = text, style = textStyle, color = textColor)
    }
}
