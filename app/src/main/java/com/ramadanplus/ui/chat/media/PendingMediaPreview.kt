package com.ramadanplus.ui.chat.media

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.ramadanplus.core.design.Space
import com.ramadanplus.ui.chat.chatColors

/**
 * The file a person has chosen and not yet sent.
 *
 * [viewOnce] is the switch M13 draws beside the preview: it is the difference between a picture and
 * a picture the other side may see exactly once, so it travels with the pending file rather than
 * with the screen.
 */
data class PendingMedia(
    val kind: MediaKind,
    val bytes: ByteArray? = null,
    val aspectRatio: Float? = null,
    val viewOnce: Boolean = false,
)

/**
 * M13: the attachment bar, open, with a file chosen.
 *
 * A small preview of the chosen picture or video above the field, the "١" control that turns it
 * into a view-once file, and a cancel control. The preview is drawn from the same bytes that will
 * be uploaded, so the row cannot show one file and send another.
 *
 * The row reads start to end, so in Arabic the preview is on the right and in English on the left
 * without anything here naming a side.
 */
@Composable
fun PendingMediaPreview(
    pending: PendingMedia,
    onToggleViewOnce: () -> Unit,
    onCancel: () -> Unit,
    language: MediaLanguage = MediaLanguage.Arabic,
    modifier: Modifier = Modifier,
) {
    val colors = chatColors()
    val bitmap = remember(pending.bytes) { MediaBitmaps.decode(pending.bytes) }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MediaGeometry.controlGap),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Space.screen, vertical = Space.xs)
            .testTag("chat_media_preview"),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(MediaGeometry.previewSize)
                .clip(RoundedCornerShape(MediaGeometry.previewRadius))
                .background(colors.chrome)
                .testTag("chat_media_preview_picture"),
        ) {
            val picture = bitmap
            if (picture != null) {
                Image(
                    bitmap = picture.asImageBitmap(),
                    contentDescription = MediaStrings.kindName(pending.kind, language),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Text(
                    text = MediaStrings.kindName(pending.kind, language),
                    style = TextStyle(fontSize = MediaGeometry.metaSize),
                    color = colors.secondaryText,
                )
            }
            if (pending.kind == MediaKind.Video) {
                // A video's chosen file is drawn as a still with the same play glyph the bubble
                // uses, so the preview says "video" without a word.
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

        OnceToggle(
            selected = pending.viewOnce,
            onClick = onToggleViewOnce,
            language = language,
        )

        CancelControl(onClick = onCancel, language = language)

        Spacer(Modifier.weight(1f))
    }
}

/**
 * M13's "١" control.
 *
 * A filled disc when the file will be view-once and a ring when it will not, with a spoken label,
 * because a bare digit is not something to announce on its own.
 */
@Composable
fun OnceToggle(
    selected: Boolean,
    onClick: () -> Unit,
    language: MediaLanguage = MediaLanguage.Arabic,
    modifier: Modifier = Modifier,
) {
    val colors = chatColors()
    val spoken = MediaStrings.onceToggle(language)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(MediaGeometry.controlDisc)
            .clip(CircleShape)
            .background(if (selected) colors.action else colors.chrome)
            .border(
                width = 1.dp,
                color = if (selected) colors.action else colors.tertiaryText,
                shape = CircleShape,
            )
            .clickable(onClick = onClick)
            .semantics { contentDescription = spoken }
            .testTag("chat_media_once_toggle"),
    ) {
        Text(
            text = MediaStrings.digits(1, language),
            style = TextStyle(fontSize = MediaGeometry.onceBadgeTextSize),
            color = if (selected) Color.White else colors.secondaryText,
        )
    }
}

/** M13's cancel control, at the same size as the "١" beside it. */
@Composable
fun CancelControl(
    onClick: () -> Unit,
    language: MediaLanguage = MediaLanguage.Arabic,
    modifier: Modifier = Modifier,
) {
    val colors = chatColors()
    val spoken = MediaStrings.cancel(language)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(MediaGeometry.controlDisc)
            .clip(CircleShape)
            .background(colors.chrome)
            .border(width = 1.dp, color = colors.tertiaryText, shape = CircleShape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = spoken }
            .testTag("chat_media_cancel"),
    ) {
        Canvas(modifier = Modifier.size(12.dp)) {
            val width = 1.6.dp.toPx()
            drawLine(
                color = colors.secondaryText,
                start = Offset(0f, 0f),
                end = Offset(size.width, size.height),
                strokeWidth = width,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = colors.secondaryText,
                start = Offset(size.width, 0f),
                end = Offset(0f, size.height),
                strokeWidth = width,
                cap = StrokeCap.Round,
            )
        }
    }
}
