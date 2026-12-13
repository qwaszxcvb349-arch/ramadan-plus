package com.ramadanplus.ui.chat.media

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ramadanplus.ui.chat.chatColors

/**
 * The small pieces a media bubble is built from: the scrim, the meta line, the read mark, the
 * view-once marker, the play disc and the length pill.
 *
 * They are here rather than inside the bubble so the picture, the video and the sealed row draw the
 * same marker and the same time, at the same size, in the same place.
 */

/**
 * M3: the scrim under the time and the tick.
 *
 * A real vertical gradient, transparent at its top and 45% black at its bottom edge, over the
 * doc's 86: no step, no hard edge anywhere along the picture. It is the gradient that makes white
 * text legible on a bright photo, so it is drawn even on a dark one.
 */
@Composable
fun MediaScrim(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.background(
            Brush.verticalGradient(
                colors = listOf(
                    MediaGeometry.scrimColor.copy(alpha = MediaGeometry.scrimTopAlpha),
                    MediaGeometry.scrimColor.copy(alpha = MediaGeometry.scrimBottomAlpha),
                ),
            ),
        ),
    )
}

/**
 * The time, and whatever else the row has to say, laid over the picture on the scrim.
 *
 * M3 puts both the time and the tick on the picture itself, so this is the one place in a media
 * bubble that writes them. On a caption the same line is drawn below the caption instead, on the
 * bubble's own colour.
 */
@Composable
fun MediaMetaRow(
    spec: ChatMediaSpec,
    language: MediaLanguage,
    onPicture: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = chatColors()
    val tint = if (onPicture) Color.White else colors.secondaryText
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MediaGeometry.metaGap),
    ) {
        Text(
            text = spec.timeLabel,
            style = TextStyle(fontSize = MediaGeometry.metaSize),
            color = tint,
        )
        if (spec.openedByThem) {
            Text(
                text = MediaStrings.senderOpened(language),
                style = TextStyle(fontSize = MediaGeometry.metaSize),
                color = tint,
                modifier = Modifier.testTag("chat_view_once_opened_${spec.key}"),
            )
        }
        if (spec.readByThem) {
            // §9 and X1: the read mark is the tick blue in every theme, because it is a fact about
            // the other phone and not decoration.
            ReadTick(color = colors.tickRead, tag = "chat_read_${spec.key}")
        }
    }
}

/** One tick, drawn rather than typed, so it sits on the baseline of an 11pt time. */
@Composable
fun ReadTick(color: Color, tag: String) {
    Canvas(modifier = Modifier.size(14.dp, 10.dp).testTag(tag)) {
        val stroke = Stroke(
            width = 1.6.dp.toPx(),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        )
        val tick = Path().apply {
            moveTo(size.width * 0.04f, size.height * 0.56f)
            lineTo(size.width * 0.36f, size.height * 0.9f)
            lineTo(size.width * 0.92f, size.height * 0.12f)
        }
        drawPath(path = tick, color = color, style = stroke)
    }
}

/**
 * M9: the "١" marker, a filled circle with a dotted ring around it.
 *
 * The correction to M9 is explicit that the ring is dotted rather than solid, which is how the
 * iPhone draws a view-once row, so it is drawn as a dashed stroke rather than a border.
 */
@Composable
fun OnceBadge(sealed: Boolean, language: MediaLanguage, modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(MediaGeometry.onceBadge)
            .testTag("chat_view_once_badge"),
    ) {
        Canvas(modifier = Modifier.size(MediaGeometry.onceBadge)) {
            val radius = size.minDimension / 2f
            val ring = Stroke(
                width = 1.2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(
                    intervals = floatArrayOf(2.dp.toPx(), 2.dp.toPx()),
                    phase = 0f,
                ),
            )
            if (sealed) {
                drawCircle(color = MediaGeometry.onceBadgeFill, radius = radius)
            }
            drawCircle(
                color = MediaGeometry.onceBadgeRing.copy(alpha = if (sealed) 0.9f else 0.6f),
                radius = radius - 0.6.dp.toPx(),
                style = ring,
            )
        }
        Text(
            text = MediaStrings.digits(1, language),
            style = TextStyle(fontSize = MediaGeometry.onceBadgeTextSize),
            color = if (sealed) Color.White else chatColors().secondaryText,
        )
    }
}

/**
 * M5: the play disc in the middle of a video's still.
 *
 * The triangle points the same way in both directions, like the play control the voice row already
 * draws: it means "forward in time", not "forward in the sentence", and flipping it would read as
 * a rewind in English.
 */
@Composable
fun PlayDisc(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(MediaGeometry.playDisc)
            .background(Color.Black.copy(alpha = 0.38f), CircleShape)
            .clickable(onClick = onClick)
            .testTag("chat_video_play"),
    ) {
        Canvas(modifier = Modifier.size(MediaGeometry.playGlyph)) {
            val triangle = Path().apply {
                moveTo(size.width * 0.16f, 0f)
                lineTo(size.width * 0.94f, size.height / 2f)
                lineTo(size.width * 0.16f, size.height)
                close()
            }
            drawPath(path = triangle, color = Color.White)
        }
    }
}

/** M5: the length of the video, at the edge of its still. */
@Composable
fun DurationPill(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .background(
                color = Color.Black.copy(alpha = 0.45f),
                shape = RoundedCornerShape(MediaGeometry.durationPillRadius),
            )
            .padding(
                horizontal = MediaGeometry.durationPillPadH,
                vertical = MediaGeometry.durationPillPadV,
            ),
    ) {
        Text(
            text = text,
            style = TextStyle(fontSize = MediaGeometry.metaSize),
            color = Color.White,
        )
    }
}

/**
 * M4: a picture that is still on its way.
 *
 * A rectangle at the picture's own ratio holding a loading disc, with no bubble drawn around an
 * empty box. When the load failed the same rectangle says so and takes a tap to try again, because
 * a row that can never recover is a row a person has to work around.
 */
@Composable
fun MediaLoadPlaceholder(
    aspectRatio: Float,
    failed: Boolean,
    terminal: Boolean,
    language: MediaLanguage,
    onRetry: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val colors = chatColors()
    val safe = if (aspectRatio > 0f) aspectRatio else MediaGeometry.defaultAspect
    val retry = if (failed && !terminal) onRetry else null
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(safe)
            .then(if (retry != null) Modifier.clickable(onClick = retry) else Modifier),
    ) {
        if (failed) {
            Text(
                text = if (terminal) MediaStrings.unavailable(language) else MediaStrings.failed(language),
                style = TextStyle(fontSize = MediaGeometry.metaSize),
                color = colors.secondaryText,
            )
        } else {
            CircularProgressIndicator(
                color = colors.secondaryText,
                strokeWidth = 2.dp,
                modifier = Modifier.size(MediaGeometry.loadingDisc),
            )
        }
    }
}

/**
 * M10: the body of a sealed view-once bubble.
 *
 * Nothing is fetched and nothing is drawn from the message: the server keeps a sealed file's url,
 * bytes and dimensions to itself, so the row holds a block with the file's kind on it and no more.
 * That is the doc's own instruction ("مفيش صورة باينة ولا تحميل"), and it is also the only drawing
 * that cannot be wrong about what is inside.
 */
@Composable
fun SealedMediaPlaceholder(kind: MediaKind, modifier: Modifier = Modifier) {
    val colors = chatColors()
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .height(MediaGeometry.sealedPlaceholderHeight)
            .background(colors.primaryText.copy(alpha = 0.06f))
            .testTag("chat_view_once_placeholder"),
    ) {
        MediaKindGlyph(
            kind = kind,
            tint = colors.tertiaryText,
            glyphSize = MediaGeometry.controlDisc,
        )
    }
}

/**
 * A picture's or a video's own glyph, drawn at the doc's outlined weight (§7).
 *
 * It says what kind of file a sealed row is holding without drawing any part of the file, and it
 * reads the same way in both directions, so it needs no mirroring in English.
 */
@Composable
fun MediaKindGlyph(kind: MediaKind, tint: Color, glyphSize: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(glyphSize)) {
        val stroke = Stroke(
            width = 1.6.dp.toPx(),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        )
        val inset = stroke.width / 2f
        drawRoundRect(
            color = tint,
            topLeft = Offset(inset, inset),
            size = Size(size.width - stroke.width, size.height - stroke.width),
            cornerRadius = CornerRadius(4.dp.toPx()),
            style = stroke,
        )
        if (kind == MediaKind.Video) {
            val triangle = Path().apply {
                moveTo(size.width * 0.4f, size.height * 0.3f)
                lineTo(size.width * 0.72f, size.height * 0.5f)
                lineTo(size.width * 0.4f, size.height * 0.7f)
                close()
            }
            drawPath(path = triangle, color = tint)
        } else {
            // A picture: a sun and a horizon, the two marks that say "photograph" without a frame.
            drawCircle(
                color = tint,
                radius = size.width * 0.09f,
                center = Offset(size.width * 0.34f, size.height * 0.34f),
            )
            val ridge = Path().apply {
                moveTo(size.width * 0.16f, size.height * 0.76f)
                lineTo(size.width * 0.42f, size.height * 0.5f)
                lineTo(size.width * 0.62f, size.height * 0.7f)
                lineTo(size.width * 0.76f, size.height * 0.58f)
                lineTo(size.width * 0.86f, size.height * 0.76f)
            }
            drawPath(path = ridge, color = tint, style = stroke)
        }
    }
}
