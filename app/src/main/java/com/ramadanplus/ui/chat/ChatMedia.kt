package com.ramadanplus.ui.chat

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.ramadanplus.data.DataResult
import com.ramadanplus.core.design.Space

/**
 * The three things a chat bubble can carry besides text: a picture, a voice note and a sticker.
 *
 * A picture is fetched with the session's own header through [load], never by handing the URL to
 * an image library: the service refuses media to anyone who is not in the conversation, so an
 * anonymous fetch would draw an error where a picture belongs.
 */
@Composable
fun ChatPicture(
    bubble: ChatBubble,
    load: suspend (String) -> DataResult<ByteArray>,
    modifier: Modifier = Modifier,
) {
    val url = bubble.mediaUrl
    val bytes by produceState<ByteArray?>(initialValue = bubble.localBytes, key1 = url) {
        if (value == null && url != null) {
            val result = load(url)
            if (result is DataResult.Success) value = result.value
        }
    }
    val bitmap = remember(bytes) {
        bytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
    }
    val maxWidth = if (bubble.isSticker) 148.dp else 240.dp
    when {
        bitmap != null -> Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = ChatFormat.mediaLabel(bubble.kind, bubble.body),
            modifier = modifier
                .widthIn(max = maxWidth)
                .testTag("chat_picture_${bubble.key}"),
        )

        bubble.localBytes != null -> Text(
            text = ChatFormat.IMAGE_LOADING,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier.testTag("chat_picture_loading_${bubble.key}"),
        )

        else -> Text(
            text = ChatFormat.IMAGE_FAILED,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier.testTag("chat_picture_failed_${bubble.key}"),
        )
    }
}

/**
 * A voice note, drawn to the doc's §16b row.
 *
 * The row is the bubble: a 46 disc carrying a 12 by 20 mic badge, the wave column with the time and
 * the length under it, and the play control at the far edge. The lengths come from the message's own
 * metadata, so they are drawn before anything is downloaded.
 *
 * The bars are a level line, not a waveform. This app stores no waveform with a voice note and does
 * not decode the audio to invent one, so every bar is the same height and the row says so by looking
 * like a level meter rather than a drawing of somebody's voice. The count, width and gap are the
 * doc's, so the day a real waveform arrives it drops into the same column.
 */
@Composable
fun ChatVoice(
    bubble: ChatBubble,
    playing: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = chatColors()
    Row(
        modifier = modifier
            .widthIn(max = ChatSurface.voiceWidth)
            .height(ChatSurface.voiceHeight)
            .testTag("chat_voice_${bubble.key}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(contentAlignment = Alignment.BottomEnd) {
            ChatAvatar(
                title = bubble.senderName.ifBlank { ChatFormat.UNKNOWN_TITLE },
                conversationId = bubble.key,
                avatarUrl = null,
                size = ChatSurface.voiceAvatar,
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(ChatSurface.voiceMicBadgeW, ChatSurface.voiceMicBadgeH)
                    .background(colors.action, RoundedCornerShape(ChatSurface.voiceMicBadgeRadius)),
            ) {
                Text("🎙", style = TextStyle(fontSize = 7.sp), color = Color.White)
            }
        }
        Spacer(Modifier.width(Space.s))
        Column(modifier = Modifier.weight(1f)) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(ChatSurface.voiceBarMax),
            ) {
                val barW = ChatSurface.voiceBarWidth.toPx()
                val gap = ChatSurface.voiceBarGap.toPx()
                val step = barW + gap
                val level = size.height * 0.22f
                val barColor = colors.secondaryText
                for (i in 0 until ChatSurface.voiceBarCount) {
                    val x = i * step
                    if (x + barW > size.width) break
                    drawRect(
                        color = if (playing && i == 0) colors.action else barColor,
                        topLeft = Offset(x, (size.height - level) / 2f),
                        size = Size(barW, level),
                    )
                }
                // The play head: a 12 dot at the start of the wave until the note is played.
                drawCircle(
                    color = colors.primaryText,
                    radius = ChatSurface.voiceDot.toPx() / 2f,
                    center = Offset(ChatSurface.voiceDot.toPx() / 2f, size.height / 2f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = Space.xxs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = bubble.timeLabel,
                    style = TextStyle(fontSize = ChatSurface.voiceMetaSize),
                    color = colors.secondaryText,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = ChatFormat.duration(bubble.durationMs ?: 0L),
                    style = TextStyle(fontSize = ChatSurface.voiceMetaSize),
                    color = colors.secondaryText,
                )
            }
        }
        Spacer(Modifier.width(Space.xs))
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(ChatSurface.voiceTriangle)
                .clickable(enabled = enabled, onClick = onToggle)
                .testTag("chat_voice_toggle_${bubble.key}"),
        ) {
            Canvas(modifier = Modifier.size(ChatSurface.voiceTriangle)) {
                val path = Path().apply {
                    moveTo(size.width * 0.18f, 0f)
                    lineTo(size.width * 0.92f, size.height / 2f)
                    lineTo(size.width * 0.18f, size.height)
                    close()
                }
                drawPath(path, color = ChatSurface.voiceTriangleColor)
            }
        }
    }
}

/**
 * The sticker sheet.
 *
 * The four stickers are the app's own drawings, bundled as assets: no third-party sticker pack is
 * downloaded, and nothing here needs a licence nobody checked. Sending one uploads the same PNG
 * the sheet drew, so what the sender saw is what the other side receives.
 */
object StickerCatalogue {

    /** Asset names, in the order the sheet draws them. */
    val ASSETS = listOf("hilal", "fanoos", "tamr", "najma")

    fun fileName(sticker: String): String = "$sticker.png"

    fun assetPath(sticker: String): String = "stickers/${fileName(sticker)}"
}

@Composable
fun StickerSheet(
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = Space.screen, vertical = Space.xs),
        horizontalArrangement = Arrangement.spacedBy(Space.s),
    ) {
        for (sticker in StickerCatalogue.ASSETS) {
            TextButton(
                onClick = { onPick(sticker) },
                modifier = Modifier.size(width = 64.dp, height = 48.dp).testTag("chat_sticker_$sticker"),
            ) {
                Text(stickerLabel(sticker), style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

/** A short Arabic name for each bundled sticker, used by the sheet and by tests of the list. */
fun stickerLabel(sticker: String): String = when (sticker) {
    "hilal" -> "هلال"
    "fanoos" -> "فانوس"
    "tamr" -> "تمر"
    "najma" -> "نجمة"
    else -> sticker
}
