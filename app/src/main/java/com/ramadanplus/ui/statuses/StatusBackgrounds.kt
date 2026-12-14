package com.ramadanplus.ui.statuses

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/**
 * §3.2's four religious backgrounds, as data.
 *
 * Each is a 135-degree gradient with a motif tiled over it at 6% ink, and each is named for what it
 * draws. They are values rather than four composables so the spec's numbers can be checked without a
 * screen: the endpoints, the motif colour, and the fact that white ink still reads on both ends of
 * every one of them - a status is white text on a dark ground, and a background that fails that is a
 * background nobody can read.
 */
data class StatusBackground(
    val id: String,
    val name: String,
    val start: Color,
    val end: Color,
    val motif: Color,
    val shape: Motif,
) {
    /** What the motif is: each name in §3.2 comes with a different one. */
    enum class Motif { LATTICE, ROSETTE, CRESCENT_ARC, ARCH }
}

object StatusBackgrounds {

    /** §3.2: the motif is drawn at 6% ink over a 48dp tile. */
    const val MOTIF_ALPHA = 0.06f
    val MOTIF_TILE = 48.dp

    val ALL: List<StatusBackground> = listOf(
        StatusBackground(
            id = "fajr_crescent",
            name = "هلال الفجر",
            start = Color(0xFF142E27),
            end = Color(0xFF1F473C),
            motif = Color(0xFF7AD1B3),
            shape = StatusBackground.Motif.LATTICE,
        ),
        StatusBackground(
            id = "mushaf_light",
            name = "نور المصحف",
            start = Color(0xFF241E16),
            end = Color(0xFF3A2F22),
            motif = Color(0xFFE5C68B),
            shape = StatusBackground.Motif.ROSETTE,
        ),
        StatusBackground(
            id = "ramadan_sky",
            name = "سماء رمضان",
            start = Color(0xFF0F192B),
            end = Color(0xFF1B2D4A),
            motif = Color(0xFF8CB4E8),
            shape = StatusBackground.Motif.CRESCENT_ARC,
        ),
        StatusBackground(
            id = "andalus_mihrab",
            name = "محراب الأندلس",
            start = Color(0xFF26181E),
            end = Color(0xFF3D242E),
            motif = Color(0xFFE2A4B8),
            shape = StatusBackground.Motif.ARCH,
        ),
    )

    /** The one a status with no stored choice draws, chosen the same way on every phone. */
    fun forId(id: String): StatusBackground = ALL[Math.floorMod(id.hashCode(), ALL.size)]

    /** §3.2's 135-degree gradient: top-left to bottom-right. */
    fun brush(background: StatusBackground, size: Size): Brush =
        Brush.linearGradient(
            colors = listOf(background.start, background.end),
            start = Offset.Zero,
            end = Offset(size.width, size.height),
        )
}

/**
 * A status's ground: the gradient, then its motif tiled over it at 6% ink.
 *
 * The motif is drawn as geometry, not as a bitmap, so it stays sharp at any size and costs nothing to
 * ship. Each shape is deliberately simple - a lattice of lines, a rosette of petals, an arc, a pointed
 * arch - because at 6% ink anything more detailed turns into a grey smudge.
 */
@Composable
fun StatusBackdrop(background: StatusBackground, modifier: Modifier = Modifier) {
    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(brush = StatusBackgrounds.brush(background, size))
            val tile = StatusBackgrounds.MOTIF_TILE.toPx()
            if (tile <= 0f) return@Canvas
            val ink = background.motif.copy(alpha = StatusBackgrounds.MOTIF_ALPHA)
            var y = 0f
            while (y < size.height + tile) {
                var x = 0f
                while (x < size.width + tile) {
                    drawMotif(background.shape, ink, Offset(x, y), tile)
                    x += tile
                }
                y += tile
            }
        }
    }
}

/** One tile of the motif, drawn inside the tile it is given. */
private fun DrawScope.drawMotif(shape: StatusBackground.Motif, ink: Color, at: Offset, tile: Float) {
    val inset = tile * 0.18f
    val left = at.x + inset
    val top = at.y + inset
    val side = tile - inset * 2f
    when (shape) {
        StatusBackground.Motif.LATTICE -> {
            // Two crossing diagonals: a lattice reads as stonework even when it is only lines.
            drawLine(ink, Offset(left, top), Offset(left + side, top + side), strokeWidth = side * 0.06f)
            drawLine(ink, Offset(left + side, top), Offset(left, top + side), strokeWidth = side * 0.06f)
        }

        StatusBackground.Motif.ROSETTE -> {
            val centre = Offset(left + side / 2f, top + side / 2f)
            val radius = side / 2f
            for (petal in 0 until 4) {
                val angle = Math.toRadians((petal * 45).toDouble())
                val dx = (Math.cos(angle) * radius).toFloat()
                val dy = (Math.sin(angle) * radius).toFloat()
                drawLine(ink, centre - Offset(dx, dy), centre + Offset(dx, dy), strokeWidth = side * 0.06f)
            }
            drawCircle(ink, radius = radius * 0.22f, center = centre, style = Stroke(width = side * 0.05f))
        }

        StatusBackground.Motif.CRESCENT_ARC -> {
            drawArc(
                color = ink,
                startAngle = 40f,
                sweepAngle = 260f,
                useCenter = false,
                topLeft = Offset(left, top),
                size = Size(side, side),
                style = Stroke(width = side * 0.07f),
            )
        }

        StatusBackground.Motif.ARCH -> {
            // A pointed arch: two curves meeting at the top, which is the shape of a mihrab.
            val path = Path().apply {
                moveTo(left, top + side)
                lineTo(left, top + side * 0.45f)
                quadraticTo(left + side * 0.5f, top - side * 0.15f, left + side, top + side * 0.45f)
                lineTo(left + side, top + side)
            }
            drawPath(path, ink, style = Stroke(width = side * 0.06f))
        }
    }
}
