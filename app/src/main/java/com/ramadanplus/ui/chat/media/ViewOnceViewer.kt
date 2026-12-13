package com.ramadanplus.ui.chat.media

import android.view.WindowManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.ramadanplus.data.DataResult

/**
 * M10: the one time a view-once message is opened, full screen.
 *
 * Three things the report settles, and all three are here rather than in the row:
 *
 *  - the open is a single window with the media and nothing else. Forward, save, copy and star are
 *    absent from it, not greyed out, because the report says the menu does not carry them.
 *  - a screenshot is blocked on this window only, with FLAG_SECURE, which is what makes the
 *    capture come out black. Nothing is drawn to warn anyone: the report is explicit that there is
 *    no warning, no detection and no notification.
 *  - closing it is the whole interaction. There is no second attempt because the row that opened
 *    it has already been written down as opened by the time this window exists.
 */
@Composable
fun ViewOnceViewer(
    spec: ChatMediaSpec,
    load: suspend (String) -> DataResult<ByteArray>,
    language: MediaLanguage = MediaLanguage.Arabic,
    onClosed: () -> Unit,
) {
    Dialog(
        onDismissRequest = onClosed,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = false,
            dismissOnBackPress = true,
        ),
    ) {
        SecureWindow()
        val media by produceState(
            initialValue = MediaBytes.of(spec.localBytes, spec.mediaUrl),
            spec.mediaUrl,
        ) {
            val url = spec.mediaUrl
            if (url != null && spec.localBytes == null) {
                value = MediaBytes.after(load(url))
            }
        }
        val bytes = media.bytes
        val bitmap = remember(bytes) { MediaBitmaps.decode(bytes) }

        // 410 view_once_already_opened: the message was spent, here or on another phone. The row
        // already reads opened, so the window closes instead of showing a file that cannot come.
        LaunchedEffect(media.error) {
            if (ViewOnceRefusals.isAlreadyOpened(media.error)) onClosed()
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .clickable(onClick = onClosed)
                .testTag("chat_view_once_viewer"),
            contentAlignment = Alignment.Center,
        ) {
            when {
                spec.kind == MediaKind.Video && bytes != null -> InBubbleVideo(
                    bytes = bytes,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(spec.aspectRatio ?: MediaGeometry.defaultAspect),
                    onEnded = onClosed,
                    onError = onClosed,
                )

                bitmap != null -> Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = MediaStrings.sealedViewOnce(spec.kind, language),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )

                media.failed -> Text(
                    text = if (media.terminal) {
                        MediaStrings.unavailable(language)
                    } else {
                        MediaStrings.failed(language)
                    },
                    style = TextStyle(fontSize = 15.sp),
                    color = Color.White,
                )

                else -> Text(
                    text = MediaStrings.loading(language),
                    style = TextStyle(fontSize = 15.sp),
                    color = Color.White,
                )
            }
        }
    }
}

/**
 * FLAG_SECURE on the viewer's own window, and nowhere else.
 *
 * The rest of the app keeps its captures: only the window that is showing a one-time picture is
 * black in a screenshot, in a screen recording, in a cast, and in the recent-apps thumbnail.
 */
@Composable
private fun SecureWindow() {
    val view = LocalView.current
    DisposableEffect(view) {
        val window = (view.parent as? DialogWindowProvider)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }
}
