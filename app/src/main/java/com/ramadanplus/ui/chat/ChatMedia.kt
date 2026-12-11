package com.ramadanplus.ui.chat

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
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
 * A voice note: how long it runs, and one control that plays it.
 *
 * The length comes from the message's own metadata, so it is drawn before anything is downloaded.
 * The button is drawn by the screen because playing is the screen's business; this only lays it
 * out next to the length.
 */
@Composable
fun ChatVoice(
    bubble: ChatBubble,
    playing: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth().testTag("chat_voice_${bubble.key}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.xs),
    ) {
        TextButton(onClick = onToggle, enabled = enabled, modifier = Modifier.testTag("chat_voice_toggle_${bubble.key}")) {
            Text(if (playing) ChatFormat.VOICE_STOP else ChatFormat.VOICE_PLAY)
        }
        Text(
            text = ChatFormat.duration(bubble.durationMs ?: 0L),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = Space.xs),
        )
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
