package com.ramadanplus.ui.chat.attachments

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ramadanplus.ui.chat.media.MediaLanguage

/**
 * The twelve glyphs of §32 A2, drawn rather than imported.
 *
 * §10 rules out SF Symbols (Apple's, licensed to Apple's apps) and §7 gives the weight the skin's
 * icons carry: outlined, constant stroke, rounded ends. These are the app's own drawings at that
 * weight, so the sheet does not mix one licensed icon set with the drawn sticker glyph the composer
 * already uses, and every shape here means the same thing in both reading directions.
 *
 * The two cells whose meaning is a word rather than a shape - the "1" of view once and "GIF" - draw
 * their frame on the canvas and their text over it, so the digit can follow the interface language
 * (§34b) instead of being baked into a drawing.
 */
@Composable
fun AttachmentGlyph(
    cell: AttachmentCell,
    tint: Color,
    language: MediaLanguage,
    modifier: Modifier = Modifier,
    size: Dp = AttachmentSheetSpec.glyph,
) {
    Box(contentAlignment = Alignment.Center, modifier = modifier.size(size)) {
        Canvas(modifier = Modifier.size(size)) {
            when (cell) {
                AttachmentCell.Document -> drawDocument(tint)
                AttachmentCell.Camera -> drawCamera(tint)
                AttachmentCell.Gallery -> drawGallery(tint)
                AttachmentCell.Audio -> drawAudio(tint)
                AttachmentCell.Location -> drawLocation(tint)
                AttachmentCell.Contact -> drawContact(tint)
                AttachmentCell.Poll -> drawPoll(tint)
                AttachmentCell.Event -> drawEvent(tint)
                AttachmentCell.ViewOnce -> drawOnceCircle(tint)
                AttachmentCell.Temporary -> drawClock(tint)
                AttachmentCell.Stickers -> drawSticker(tint)
                AttachmentCell.Gif -> drawGifFrame(tint)
            }
        }
        when (cell) {
            AttachmentCell.ViewOnce -> Text(
                text = AttachmentsCopy.onceDigit(language),
                style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                color = tint,
            )

            AttachmentCell.Gif -> Text(
                text = "GIF",
                style = TextStyle(fontSize = 8.sp, fontWeight = FontWeight.Bold),
                color = tint,
            )

            else -> Unit
        }
    }
}

// ---- the drawings ---------------------------------------------------------------------------
//
// Each one is written in fractions of the 24 box, so the same code draws at any size. The stroke is
// 1.6 at 24 - §7's constant weight - and every end and join is round.

private fun DrawScope.outline(tint: Color): Stroke = Stroke(
    width = 1.6.dp.toPx(),
    cap = StrokeCap.Round,
    join = StrokeJoin.Round,
)

/** A page with two rules on it. */
private fun DrawScope.drawDocument(tint: Color) {
    val stroke = outline(tint)
    val x0 = size.width * 0.26f
    val x1 = size.width * 0.74f
    val top = size.height * 0.10f
    val bottom = size.height * 0.90f
    drawRoundRect(
        color = tint,
        topLeft = Offset(x0, top),
        size = Size(x1 - x0, bottom - top),
        cornerRadius = CornerRadius(size.width * 0.10f),
        style = stroke,
    )
    for (fraction in listOf(0.40f, 0.56f, 0.72f)) {
        drawLine(
            color = tint,
            start = Offset(size.width * 0.36f, size.height * fraction),
            end = Offset(size.width * 0.64f, size.height * fraction),
            strokeWidth = stroke.width,
            cap = StrokeCap.Round,
        )
    }
}

/** A body with a lens and the little hump the viewfinder sits under. */
private fun DrawScope.drawCamera(tint: Color) {
    val stroke = outline(tint)
    drawRoundRect(
        color = tint,
        topLeft = Offset(size.width * 0.06f, size.height * 0.28f),
        size = Size(size.width * 0.88f, size.height * 0.52f),
        cornerRadius = CornerRadius(size.width * 0.10f),
        style = stroke,
    )
    drawCircle(
        color = tint,
        radius = size.width * 0.15f,
        center = Offset(size.width * 0.5f, size.height * 0.54f),
        style = stroke,
    )
    val hump = Path().apply {
        moveTo(size.width * 0.32f, size.height * 0.28f)
        lineTo(size.width * 0.38f, size.height * 0.17f)
        lineTo(size.width * 0.62f, size.height * 0.17f)
        lineTo(size.width * 0.68f, size.height * 0.28f)
    }
    drawPath(path = hump, color = tint, style = stroke)
}

/** A frame with a hill and a sun in it. */
private fun DrawScope.drawGallery(tint: Color) {
    val stroke = outline(tint)
    drawRoundRect(
        color = tint,
        topLeft = Offset(size.width * 0.06f, size.height * 0.16f),
        size = Size(size.width * 0.88f, size.height * 0.68f),
        cornerRadius = CornerRadius(size.width * 0.10f),
        style = stroke,
    )
    drawCircle(
        color = tint,
        radius = size.width * 0.07f,
        center = Offset(size.width * 0.34f, size.height * 0.36f),
        style = stroke,
    )
    val hill = Path().apply {
        moveTo(size.width * 0.12f, size.height * 0.74f)
        lineTo(size.width * 0.38f, size.height * 0.46f)
        lineTo(size.width * 0.58f, size.height * 0.66f)
        lineTo(size.width * 0.70f, size.height * 0.54f)
        lineTo(size.width * 0.88f, size.height * 0.74f)
    }
    drawPath(path = hill, color = tint, style = stroke)
}

/** A quaver: one stem, one flag, one filled head. */
private fun DrawScope.drawAudio(tint: Color) {
    val stroke = outline(tint)
    drawLine(
        color = tint,
        start = Offset(size.width * 0.44f, size.height * 0.22f),
        end = Offset(size.width * 0.44f, size.height * 0.70f),
        strokeWidth = stroke.width,
        cap = StrokeCap.Round,
    )
    val flag = Path().apply {
        moveTo(size.width * 0.44f, size.height * 0.22f)
        lineTo(size.width * 0.72f, size.height * 0.32f)
        lineTo(size.width * 0.72f, size.height * 0.46f)
        lineTo(size.width * 0.44f, size.height * 0.36f)
    }
    drawPath(path = flag, color = tint, style = stroke)
    drawCircle(
        color = tint,
        radius = size.width * 0.11f,
        center = Offset(size.width * 0.33f, size.height * 0.72f),
    )
}

/** A pin: a ring with a point under it. */
private fun DrawScope.drawLocation(tint: Color) {
    val stroke = outline(tint)
    drawCircle(
        color = tint,
        radius = size.width * 0.21f,
        center = Offset(size.width * 0.5f, size.height * 0.38f),
        style = stroke,
    )
    val point = Path().apply {
        moveTo(size.width * 0.33f, size.height * 0.52f)
        lineTo(size.width * 0.5f, size.height * 0.88f)
        lineTo(size.width * 0.67f, size.height * 0.52f)
    }
    drawPath(path = point, color = tint, style = stroke)
}

/** A person: a head and the shoulders under it. */
private fun DrawScope.drawContact(tint: Color) {
    val stroke = outline(tint)
    drawCircle(
        color = tint,
        radius = size.width * 0.15f,
        center = Offset(size.width * 0.5f, size.height * 0.32f),
        style = stroke,
    )
    drawArc(
        color = tint,
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(size.width * 0.18f, size.height * 0.56f),
        size = Size(size.width * 0.64f, size.height * 0.40f),
        style = stroke,
    )
}

/** Three bars of different heights: the poll's own shape. */
private fun DrawScope.drawPoll(tint: Color) {
    val stroke = outline(tint)
    val heights = listOf(0.52f to 0.80f, 0.34f to 0.80f, 0.20f to 0.80f)
    val columns = listOf(0.26f, 0.50f, 0.74f)
    for (index in heights.indices) {
        drawLine(
            color = tint,
            start = Offset(size.width * columns[index], size.height * heights[index].first),
            end = Offset(size.width * columns[index], size.height * heights[index].second),
            strokeWidth = stroke.width * 1.6f,
            cap = StrokeCap.Round,
        )
    }
}

/** A calendar: a frame, the line under its head, and the two rings. */
private fun DrawScope.drawEvent(tint: Color) {
    val stroke = outline(tint)
    drawRoundRect(
        color = tint,
        topLeft = Offset(size.width * 0.10f, size.height * 0.20f),
        size = Size(size.width * 0.80f, size.height * 0.66f),
        cornerRadius = CornerRadius(size.width * 0.10f),
        style = stroke,
    )
    drawLine(
        color = tint,
        start = Offset(size.width * 0.10f, size.height * 0.38f),
        end = Offset(size.width * 0.90f, size.height * 0.38f),
        strokeWidth = stroke.width,
        cap = StrokeCap.Round,
    )
    for (x in listOf(0.32f, 0.68f)) {
        drawLine(
            color = tint,
            start = Offset(size.width * x, size.height * 0.10f),
            end = Offset(size.width * x, size.height * 0.26f),
            strokeWidth = stroke.width,
            cap = StrokeCap.Round,
        )
    }
}

/** §13 M9's marker: the ring the "1" sits in. */
private fun DrawScope.drawOnceCircle(tint: Color) {
    drawCircle(
        color = tint,
        radius = size.width * 0.40f,
        center = Offset(size.width * 0.5f, size.height * 0.5f),
        style = outline(tint),
    )
}

/** A clock: a ring, and the two hands of a timer. */
private fun DrawScope.drawClock(tint: Color) {
    val stroke = outline(tint)
    drawCircle(
        color = tint,
        radius = size.width * 0.38f,
        center = Offset(size.width * 0.5f, size.height * 0.5f),
        style = stroke,
    )
    drawLine(
        color = tint,
        start = Offset(size.width * 0.5f, size.height * 0.5f),
        end = Offset(size.width * 0.5f, size.height * 0.28f),
        strokeWidth = stroke.width,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = tint,
        start = Offset(size.width * 0.5f, size.height * 0.5f),
        end = Offset(size.width * 0.68f, size.height * 0.58f),
        strokeWidth = stroke.width,
        cap = StrokeCap.Round,
    )
}

/** A sticker: a rounded square with its corner peeled, the same idea as the composer's trigger. */
private fun DrawScope.drawSticker(tint: Color) {
    val stroke = outline(tint)
    drawRoundRect(
        color = tint,
        topLeft = Offset(size.width * 0.10f, size.height * 0.10f),
        size = Size(size.width * 0.80f, size.height * 0.80f),
        cornerRadius = CornerRadius(size.width * 0.18f),
        style = stroke,
    )
    val peel = Path().apply {
        moveTo(size.width * 0.34f, size.height * 0.90f)
        lineTo(size.width * 0.66f, size.height * 0.90f)
        lineTo(size.width * 0.5f, size.height * 0.64f)
        close()
    }
    drawPath(path = peel, color = tint)
}

/** The box the letters GIF sit in. */
private fun DrawScope.drawGifFrame(tint: Color) {
    drawRoundRect(
        color = tint,
        topLeft = Offset(size.width * 0.04f, size.height * 0.26f),
        size = Size(size.width * 0.92f, size.height * 0.48f),
        cornerRadius = CornerRadius(size.width * 0.10f),
        style = outline(tint),
    )
}
