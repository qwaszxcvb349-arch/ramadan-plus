package com.ramadanplus.core.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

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

/**
 * The eight-pointed star, خاتم: two squares, one turned 45°, and the star is their outline.
 *
 * The shape is computed, not typed as a table of points, because the value a typed table gets wrong
 * is the inner radius. It is `cos 45° / cos 22.5°` of the outer radius, 0.7653669, and not
 * `√2 - 1` (0.4142), which is the number a hand-drawn khatam usually uses and which leaves the star
 * looking hollow. [OrnamentGeometry] holds the numbers, so a JVM test can check the shape.
 */
object OrnamentGeometry {
    /** The eight outer points and the eight crossings, in drawing order. */
    const val POINTS = 16

    /** How far in the eight inner vertices sit, as a fraction of the outer radius. */
    val INNER_RATIO: Double = cos(PI / 4) / cos(PI / 8)

    /**
     * The outline as x/y pairs around the centre, starting at the right and going round.
     *
     * Even indices are the square corners, at [radius]; odd indices are the crossings, at
     * `radius * INNER_RATIO`.
     */
    fun khatam(radius: Float): List<Pair<Float, Float>> = (0 until POINTS).map { index ->
        val angle = index * 2.0 * PI / POINTS
        val reach = if (index % 2 == 0) radius.toDouble() else radius * INNER_RATIO
        (cos(angle) * reach).toFloat() to (sin(angle) * reach).toFloat()
    }
}

/**
 * The eight-pointed star at [size] across.
 *
 * A stroke by default, so it reads as ornament rather than as a badge; [filled] is for the small
 * star in [OrnamentDivider], where a hairline edge would disappear.
 */
@Composable
fun KhatamStar(
    modifier: Modifier = Modifier,
    size: Dp = Sizes.medallion,
    color: Color = MaterialTheme.colorScheme.primary,
    filled: Boolean = false,
    stroke: Dp = Space.hairline,
) {
    Canvas(modifier = modifier.size(size)) {
        val radius = this.size.minDimension / 2f
        val path = Path()
        OrnamentGeometry.khatam(radius).forEachIndexed { index, vertex ->
            val x = center.x + vertex.first
            val y = center.y + vertex.second
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        if (filled) {
            drawPath(path, color = color)
        } else {
            drawPath(path, color = color, style = Stroke(width = stroke.toPx()))
        }
    }
}

/**
 * A section break: the hairline the lists already draw, with one star at its centre.
 *
 * Both rules are [HairlineRule], so a divider inside a card and a divider on a screen carry the same
 * weight of line, and the star is the only thing that differs.
 */
@Composable
fun OrnamentDivider(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.outline,
    starColor: Color = MaterialTheme.colorScheme.primary,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HairlineRule(modifier = Modifier.weight(1f), color = color)
        KhatamStar(
            modifier = Modifier.padding(horizontal = Space.sm),
            size = Sizes.starSmall,
            color = starColor,
            filled = true,
        )
        HairlineRule(modifier = Modifier.weight(1f), color = color)
    }
}
