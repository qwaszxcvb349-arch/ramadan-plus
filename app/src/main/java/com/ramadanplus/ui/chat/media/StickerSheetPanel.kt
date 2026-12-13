package com.ramadanplus.ui.chat.media

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ramadanplus.core.design.Space
import com.ramadanplus.ui.chat.StickerCatalogue
import com.ramadanplus.ui.chat.chatColors
import com.ramadanplus.ui.chat.stickerLabel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * M14: the sticker sheet, which is its own sheet and not the picture gallery.
 *
 * It is reached by the sticker icon in the attachments bar ([StickerSheetTrigger]), it draws the
 * app's own four stickers from the bundle, and picking one hands the name to the caller. No pack
 * is downloaded and nothing here needs a licence nobody checked: these are the app's drawings.
 */
@Composable
fun StickerSheetPanel(
    onPick: (String) -> Unit,
    onClose: () -> Unit,
    language: MediaLanguage = MediaLanguage.Arabic,
    modifier: Modifier = Modifier,
) {
    val colors = chatColors()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(
                RoundedCornerShape(
                    topStart = MediaGeometry.stickerSheetRadius,
                    topEnd = MediaGeometry.stickerSheetRadius,
                ),
            )
            .background(colors.chrome)
            .padding(horizontal = Space.screen, vertical = Space.s)
            .testTag("chat_sticker_sheet"),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = MediaStrings.stickerSheet(language),
                style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                color = colors.primaryText,
            )
            Spacer(Modifier.weight(1f))
            CancelControl(onClick = onClose, language = language)
        }
        Spacer(Modifier.size(Space.xs))
        Row(
            horizontalArrangement = Arrangement.spacedBy(MediaGeometry.stickerTileGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (sticker in StickerCatalogue.ASSETS) {
                StickerTile(sticker = sticker, language = language, onClick = { onPick(sticker) })
            }
        }
    }
}

/** One sticker in the sheet: the drawing itself, at the tile's size, with its Arabic name. */
@Composable
private fun StickerTile(sticker: String, language: MediaLanguage, onClick: () -> Unit) {
    val context = LocalContext.current
    val bitmap by produceState<Bitmap?>(initialValue = null, sticker) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                context.assets.open(StickerCatalogue.assetPath(sticker)).use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            }.getOrNull()
        }
    }
    val picture = bitmap
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(MediaGeometry.stickerTile)
            .clip(RoundedCornerShape(MediaGeometry.previewRadius))
            .clickable(onClick = onClick)
            .testTag("chat_sticker_$sticker"),
    ) {
        if (picture != null) {
            Image(
                bitmap = picture.asImageBitmap(),
                contentDescription = stickerLabel(sticker),
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(MediaGeometry.stickerTile),
            )
        } else {
            Text(
                text = stickerLabel(sticker),
                style = TextStyle(fontSize = MediaGeometry.metaSize),
                color = chatColors().secondaryText,
            )
        }
    }
}

/**
 * M14: the sticker icon in the attachments bar.
 *
 * Drawn rather than imported, at the doc's outlined weight and rounded ends (§7), so it matches the
 * rest of the bar and needs no licensed glyph. It carries its own open state, so the sheet and the
 * icon cannot disagree about whether the sheet is showing.
 */
@Composable
fun StickerSheetTrigger(
    open: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = chatColors()
    val tint = if (open) colors.action else colors.secondaryText
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(MediaGeometry.controlDisc)
            .clickable(onClick = onToggle)
            .testTag("chat_attach_sticker"),
    ) {
        Canvas(modifier = Modifier.size(18.dp)) {
            val stroke = Stroke(
                width = 1.6.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            )
            drawRoundRect(
                color = tint,
                topLeft = Offset(stroke.width / 2f, stroke.width / 2f),
                size = Size(size.width - stroke.width, size.height - stroke.width),
                cornerRadius = CornerRadius(5.dp.toPx()),
                style = stroke,
            )
            // The peeled corner, at the bottom edge and centred, so the glyph means the same thing
            // in both directions and no side of it depends on the reading direction.
            val peel = Path().apply {
                moveTo(size.width * 0.34f, size.height - stroke.width)
                lineTo(size.width * 0.66f, size.height - stroke.width)
                lineTo(size.width * 0.5f, size.height * 0.66f)
                close()
            }
            drawPath(path = peel, color = tint)
        }
    }
}
