package com.ramadanplus.ui.chat.media

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.ramadanplus.data.DataResult
import com.ramadanplus.ui.chat.chatColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Section 13 of the skin, as one call: a picture, a video, a sticker, or a view-once row.
 *
 * The thread hands over a [ChatMediaSpec] and the session's own loader, and this draws whichever of
 * the doc's rows the message is in. Every number is [MediaGeometry]'s and every word is
 * [MediaStrings]', so a later pass on the skin has one place to change.
 *
 * What the doc puts on the server stays on the server: the sealed view-once row is closed because
 * the message says so, not because this file refused to fetch it. Nothing here decides that a
 * message has been opened; it records what the person did and draws what the server and the phone
 * already know.
 */
@Composable
fun ChatMediaBubble(
    spec: ChatMediaSpec,
    load: suspend (String) -> DataResult<ByteArray>,
    modifier: Modifier = Modifier,
    ledger: ViewOnceLedger? = null,
    language: MediaLanguage = MediaLanguage.Arabic,
    onOpened: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val rememberedLedger = remember(context) { ViewOnceLedger.of(context) }
    val store = ledger ?: rememberedLedger
    // The row flips to its opened dress on the tap that opened it, without waiting for the thread
    // to rebuild the message: the person is looking at the row when the viewer closes.
    var openedNow by remember(spec.key) { mutableStateOf(false) }
    var viewing by remember(spec.key) { mutableStateOf(false) }
    // And the record outranks the spec it was handed. A caller that rebuilds the row from the
    // message alone would otherwise hand back "sealed" every time the conversation is reopened, and
    // the row would offer an open the server has already refused. M11 says it cannot be opened
    // again, so the phone's own record is the last word here.
    val recordedOpen = remember(spec.key, store, spec.viewOnce, spec.mine) {
        if (spec.viewOnce && !spec.mine) store.openedAt(spec.key) else null
    }
    val phase = if (openedNow || recordedOpen != null) ViewOncePhase.Opened else spec.phase
    // M11: written before the file is shown, so closing the conversation and coming back cannot
    // offer it a second time.
    val openOnce: () -> Unit = {
        store.markOpened(spec.key, System.currentTimeMillis())
        openedNow = true
        onOpened(spec.key)
        viewing = true
    }

    when {
        spec.isSticker -> StickerBubble(spec = spec, load = load, language = language, modifier = modifier)

        !spec.viewOnce && spec.kind == MediaKind.Image ->
            ImageBubble(spec = spec, load = load, language = language, modifier = modifier)

        !spec.viewOnce && spec.kind == MediaKind.Video ->
            VideoBubble(spec = spec, load = load, language = language, modifier = modifier)

        spec.mine -> SentViewOnceBubble(spec = spec, load = load, language = language, modifier = modifier)

        phase == ViewOncePhase.Sealed -> SealedViewOnceBubble(
            spec = spec,
            language = language,
            modifier = modifier,
            // M10's one open is only offered when there is a file to open. A sealed row the server
            // sent without a url has nothing behind the tap, and a tap that opens a window which
            // can only say "not available" is worse than a row that says it is not here yet.
            onOpen = if (spec.canOpenNow) openOnce else null,
        )

        else -> OpenedViewOnceRow(spec = spec, phase = phase, language = language, modifier = modifier)
    }

    if (viewing) {
        ViewOnceViewer(spec = spec, load = load, language = language, onClosed = { viewing = false })
    }
}

/**
 * The bytes of one media file, loaded once per URL and again only when the row asks for a retry.
 *
 * The same shape as the app's existing picture loader: the session's own `load` fetches the file
 * with its header, because the media endpoint refuses anyone outside the conversation.
 */
@Composable
internal fun rememberMediaBytes(
    url: String?,
    localBytes: ByteArray?,
    load: suspend (String) -> DataResult<ByteArray>,
    reloads: Int,
): MediaBytes {
    val media by produceState(
        initialValue = MediaBytes.of(localBytes, url),
        url,
        reloads,
    ) {
        if (url == null) {
            value = MediaBytes.of(localBytes, null)
            return@produceState
        }
        if (reloads == 0 && localBytes != null) {
            value = MediaBytes(localBytes)
            return@produceState
        }
        value = MediaBytes(null)
        value = MediaBytes.after(load(url))
    }
    return media
}

/** The ratio a media row holds while its file is on the way, from whatever is known about it. */
private fun ratioOf(bitmap: Bitmap?, aspectRatio: Float?): Float {
    val fromBitmap = bitmap?.let { if (it.height > 0) it.width.toFloat() / it.height.toFloat() else null }
    return fromBitmap ?: aspectRatio ?: MediaGeometry.defaultAspect
}

/**
 * M1 to M4: the picture, which is the bubble.
 *
 * No padding around the picture, the bubble's own radius with the sender's corner squared, at most
 * 80% wide. With no caption the time sits on the picture under the scrim; with a caption the
 * picture comes first and the time follows the caption on its own line, which is what M3 asks for.
 */
@Composable
private fun ImageBubble(
    spec: ChatMediaSpec,
    load: suspend (String) -> DataResult<ByteArray>,
    language: MediaLanguage,
    modifier: Modifier,
) {
    val colors = chatColors()
    var reloads by remember(spec.key) { mutableStateOf(0) }
    val media = rememberMediaBytes(spec.mediaUrl, spec.localBytes, load, reloads)
    val bytes = media.bytes
    val bitmap = remember(bytes) { MediaBitmaps.decode(bytes) }
    val ratio = remember(bitmap, spec.aspectRatio) {
        ratioOf(bitmap, spec.aspectRatio ?: MediaBitmaps.aspectOf(bytes))
    }

    BoxWithConstraints(modifier = modifier) {
        val maxBubble = maxWidth * MediaGeometry.maxWidthFraction
        Column(
            modifier = Modifier
                .widthIn(max = maxBubble)
                .clip(mediaBubbleShape(spec.mine))
                .background(if (spec.mine) colors.outgoing else colors.incoming)
                .testTag("chat_media_${spec.key}"),
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = contentDescription(spec, language),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(ratio)
                            .testTag("chat_picture_${spec.key}"),
                    )
                } else {
                    MediaLoadPlaceholder(
                        aspectRatio = ratio,
                        failed = media.failed,
                        terminal = media.terminal,
                        language = language,
                        onRetry = { reloads++ },
                        modifier = Modifier.testTag("chat_picture_placeholder_${spec.key}"),
                    )
                }
                if (spec.caption.isEmpty()) {
                    MediaScrim(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(MediaGeometry.scrimHeight)
                            .align(Alignment.BottomStart),
                    )
                    MediaMetaRow(
                        spec = spec,
                        language = language,
                        onPicture = true,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(
                                horizontal = MediaGeometry.scrimInsetH,
                                vertical = MediaGeometry.scrimInsetV,
                            ),
                    )
                }
            }
            if (spec.caption.isNotEmpty()) {
                Text(
                    text = spec.caption,
                    style = TextStyle(
                        fontSize = MediaGeometry.captionSize,
                        lineHeight = MediaGeometry.captionLineHeight,
                    ),
                    color = colors.primaryText,
                    modifier = Modifier.padding(
                        start = MediaGeometry.bubblePadH,
                        end = MediaGeometry.bubblePadH,
                        top = MediaGeometry.bubblePadV,
                    ),
                )
                MediaMetaRow(
                    spec = spec,
                    language = language,
                    onPicture = false,
                    modifier = Modifier
                        .align(Alignment.End)
                        .padding(
                            start = MediaGeometry.bubblePadH,
                            end = MediaGeometry.bubblePadH,
                            bottom = MediaGeometry.bubblePadV,
                        ),
                )
            }
        }
    }
}

/**
 * M5 and M6: the video, which is the picture's row plus a play disc and a length.
 *
 * Tapping the disc plays the file inside the bubble, the disc goes away while it plays, and the
 * still comes back when it ends. There is no second screen for a video in a conversation, which is
 * what M6 asks for.
 */
@Composable
private fun VideoBubble(
    spec: ChatMediaSpec,
    load: suspend (String) -> DataResult<ByteArray>,
    language: MediaLanguage,
    modifier: Modifier,
) {
    val colors = chatColors()
    val context = LocalContext.current
    var reloads by remember(spec.key) { mutableStateOf(0) }
    var playing by remember(spec.key) { mutableStateOf(false) }
    val media = rememberMediaBytes(spec.mediaUrl, spec.localBytes, load, reloads)
    val bytes = media.bytes

    val frame by produceState<Bitmap?>(initialValue = null, bytes) {
        if (bytes != null) {
            value = withContext(Dispatchers.IO) { MediaBitmaps.videoFrame(context, bytes) }
        }
    }
    val measured by produceState<Long?>(initialValue = null, bytes) {
        if (bytes != null) {
            value = withContext(Dispatchers.IO) { MediaBitmaps.videoDurationMs(context, bytes) }
        }
    }
    val duration = spec.durationMs ?: measured
    val ratio = remember(frame, spec.aspectRatio) { ratioOf(frame, spec.aspectRatio) }

    BoxWithConstraints(modifier = modifier) {
        val maxBubble = maxWidth * MediaGeometry.maxWidthFraction
        Column(
            modifier = Modifier
                .widthIn(max = maxBubble)
                .clip(mediaBubbleShape(spec.mine))
                .background(if (spec.mine) colors.outgoing else colors.incoming)
                .testTag("chat_media_${spec.key}"),
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                val still = frame
                if (playing && bytes != null) {
                    InBubbleVideo(
                        bytes = bytes,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(ratio)
                            .testTag("chat_video_${spec.key}"),
                        onEnded = { playing = false },
                        onError = { playing = false },
                    )
                } else if (still != null) {
                    Image(
                        bitmap = still.asImageBitmap(),
                        contentDescription = contentDescription(spec, language),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(ratio)
                            .testTag("chat_video_still_${spec.key}"),
                    )
                } else {
                    MediaLoadPlaceholder(
                        aspectRatio = ratio,
                        failed = media.failed,
                        terminal = media.terminal,
                        language = language,
                        onRetry = { reloads++ },
                        modifier = Modifier.testTag("chat_video_placeholder_${spec.key}"),
                    )
                }
                if (!playing) {
                    MediaScrim(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(MediaGeometry.scrimHeight)
                            .align(Alignment.BottomStart),
                    )
                    if (bytes != null) {
                        PlayDisc(
                            onClick = { playing = true },
                            modifier = Modifier.align(Alignment.Center),
                        )
                    }
                    if (duration != null && duration > 0L) {
                        DurationPill(
                            text = MediaStrings.duration(duration, language),
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(
                                    horizontal = MediaGeometry.scrimInsetH,
                                    vertical = MediaGeometry.scrimInsetV,
                                ),
                        )
                    }
                    MediaMetaRow(
                        spec = spec,
                        language = language,
                        onPicture = true,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(
                                horizontal = MediaGeometry.scrimInsetH,
                                vertical = MediaGeometry.scrimInsetV,
                            ),
                    )
                }
            }
            if (spec.caption.isNotEmpty()) {
                Text(
                    text = spec.caption,
                    style = TextStyle(
                        fontSize = MediaGeometry.captionSize,
                        lineHeight = MediaGeometry.captionLineHeight,
                    ),
                    color = colors.primaryText,
                    modifier = Modifier.padding(
                        start = MediaGeometry.bubblePadH,
                        end = MediaGeometry.bubblePadH,
                        top = MediaGeometry.bubblePadV,
                    ),
                )
                MediaMetaRow(
                    spec = spec,
                    language = language,
                    onPicture = false,
                    modifier = Modifier
                        .align(Alignment.End)
                        .padding(
                            start = MediaGeometry.bubblePadH,
                            end = MediaGeometry.bubblePadH,
                            bottom = MediaGeometry.bubblePadV,
                        ),
                )
            }
        }
    }
}

/**
 * M7 and M8: the sticker, which has no bubble at all.
 *
 * Transparent behind it, one fixed size, and the time written under it on the wallpaper. It is not
 * clickable: M8 says a press does not blow it up to the whole screen, and a control that does
 * nothing is worse than no control, so there is nothing to press.
 */
@Composable
private fun StickerBubble(
    spec: ChatMediaSpec,
    load: suspend (String) -> DataResult<ByteArray>,
    language: MediaLanguage,
    modifier: Modifier,
) {
    val colors = chatColors()
    var reloads by remember(spec.key) { mutableStateOf(0) }
    val media = rememberMediaBytes(spec.mediaUrl, spec.localBytes, load, reloads)
    val bytes = media.bytes
    val bitmap = remember(bytes) { MediaBitmaps.decode(bytes) }

    Column(
        horizontalAlignment = if (spec.mine) Alignment.End else Alignment.Start,
        modifier = modifier
            .widthIn(max = MediaGeometry.stickerSize)
            .testTag("chat_sticker_bubble_${spec.key}"),
    ) {
        val picture = bitmap
        if (picture != null) {
            Image(
                bitmap = picture.asImageBitmap(),
                contentDescription = MediaStrings.kindName(MediaKind.Sticker, language),
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(MediaGeometry.stickerSize)
                    .testTag("chat_picture_${spec.key}"),
            )
        } else {
            MediaLoadPlaceholder(
                aspectRatio = 1f,
                failed = media.failed,
                terminal = media.terminal,
                language = language,
                onRetry = { reloads++ },
                modifier = Modifier
                    .size(MediaGeometry.stickerSize)
                    .testTag("chat_sticker_placeholder_${spec.key}"),
            )
        }
        Spacer(Modifier.height(MediaGeometry.stickerTimeGap))
        Text(
            text = spec.timeLabel,
            style = TextStyle(fontSize = MediaGeometry.metaSize),
            color = colors.secondaryText,
        )
    }
}

/**
 * M10 and M9: a view-once message before the recipient opens it.
 *
 * Closed: no file is fetched, nothing is decoded, and the row says what it is and carries the "١"
 * marker. A tap is the only thing it offers, and that tap is the one open the message gets.
 *
 * There is no preview and no blurred thumbnail, because the server does not send one: a sealed
 * file's url, bytes and dimensions stay on the server until it is opened, so the body is a
 * placeholder with the file's kind on it. Blurring a picture on the phone is not an option either:
 * `Modifier.blur` draws only on Android 12 and up, and a phone below that would show a sharp photo
 * of something meant to stay closed.
 */
@Composable
private fun SealedViewOnceBubble(
    spec: ChatMediaSpec,
    language: MediaLanguage,
    modifier: Modifier,
    onOpen: (() -> Unit)?,
) {
    val colors = chatColors()

    BoxWithConstraints(modifier = modifier) {
        val maxBubble = maxWidth * MediaGeometry.maxWidthFraction
        Column(
            modifier = Modifier
                .widthIn(max = maxBubble)
                .clip(mediaBubbleShape(spec.mine))
                .background(colors.incoming)
                .then(if (onOpen != null) Modifier.clickable(onClick = onOpen) else Modifier)
                .testTag("chat_view_once_sealed_${spec.key}"),
        ) {
            SealedMediaPlaceholder(kind = spec.kind)
            Row(
                verticalAlignment = Alignment.Top,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = MediaGeometry.bubblePadH,
                        end = MediaGeometry.bubblePadH,
                        top = MediaGeometry.bubblePadV,
                        bottom = MediaGeometry.bubblePadV,
                    ),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = MediaStrings.sealedViewOnce(spec.kind, language),
                        style = TextStyle(
                            fontSize = MediaGeometry.captionSize,
                            lineHeight = MediaGeometry.captionLineHeight,
                        ),
                        color = colors.primaryText,
                    )
                    MediaMetaRow(
                        spec = spec,
                        language = language,
                        onPicture = false,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                    if (onOpen == null) {
                        Text(
                            text = MediaStrings.sealedNoFile(language),
                            style = TextStyle(fontSize = MediaGeometry.metaSize),
                            color = colors.secondaryText,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .testTag("chat_view_once_no_file_${spec.key}"),
                        )
                    }
                }
                Spacer(Modifier.size(MediaGeometry.controlGap))
                OnceBadge(sealed = true, language = language)
            }
        }
    }
}

/**
 * M12: the sender's own view-once message.
 *
 * The bubble stays as it was sent, with its picture, its marker and its label, and the sender has
 * no route to open it: the report calls that a strict client-side check. When the other side opens
 * it, and only when their read receipts are on, the line under it becomes "اتفتحت" and the tick
 * turns the read blue.
 */
@Composable
private fun SentViewOnceBubble(
    spec: ChatMediaSpec,
    load: suspend (String) -> DataResult<ByteArray>,
    language: MediaLanguage,
    modifier: Modifier,
) {
    val colors = chatColors()
    val context = LocalContext.current
    var reloads by remember(spec.key) { mutableStateOf(0) }
    val media = rememberMediaBytes(spec.mediaUrl, spec.localBytes, load, reloads)
    val bytes = media.bytes
    val bitmap = remember(bytes) { MediaBitmaps.decode(bytes) }
    // A view-once video is sent as a video, so its still comes from the first frame rather than
    // from a decode that would fail on a video container.
    val still by produceState<Bitmap?>(initialValue = null, bytes, spec.kind) {
        if (bytes != null && spec.kind == MediaKind.Video) {
            value = withContext(Dispatchers.IO) { MediaBitmaps.videoFrame(context, bytes) }
        }
    }
    val shown = if (spec.kind == MediaKind.Video) still else bitmap
    val ratio = remember(shown, spec.aspectRatio) {
        ratioOf(shown, spec.aspectRatio ?: MediaBitmaps.aspectOf(bytes))
    }

    BoxWithConstraints(modifier = modifier) {
        val maxBubble = maxWidth * MediaGeometry.maxWidthFraction
        Column(
            modifier = Modifier
                .widthIn(max = maxBubble)
                .clip(mediaBubbleShape(spec.mine))
                .background(colors.outgoing)
                .testTag("chat_media_${spec.key}"),
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                val picture = shown
                if (picture != null) {
                    Image(
                        bitmap = picture.asImageBitmap(),
                        contentDescription = MediaStrings.sealedViewOnce(spec.kind, language),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(ratio)
                            .testTag("chat_picture_${spec.key}"),
                    )
                } else {
                    MediaLoadPlaceholder(
                        aspectRatio = ratio,
                        failed = media.failed,
                        terminal = media.terminal,
                        language = language,
                        onRetry = { reloads++ },
                        modifier = Modifier.testTag("chat_picture_placeholder_${spec.key}"),
                    )
                }
                OnceBadge(
                    sealed = true,
                    language = language,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(MediaGeometry.onceBadgeInset),
                )
            }
            Text(
                text = MediaStrings.sealedViewOnce(spec.kind, language),
                style = TextStyle(
                    fontSize = MediaGeometry.captionSize,
                    lineHeight = MediaGeometry.captionLineHeight,
                ),
                color = colors.primaryText,
                modifier = Modifier.padding(
                    start = MediaGeometry.bubblePadH,
                    end = MediaGeometry.bubblePadH,
                    top = MediaGeometry.bubblePadV,
                ),
            )
            MediaMetaRow(
                spec = spec,
                language = language,
                onPicture = false,
                modifier = Modifier
                    .align(Alignment.End)
                    .padding(
                        start = MediaGeometry.bubblePadH,
                        end = MediaGeometry.bubblePadH,
                        bottom = MediaGeometry.bubblePadV,
                    ),
            )
        }
    }
}

/**
 * M11: the row a view-once message becomes once the recipient has opened it.
 *
 * One line, no picture, no route back in. The report is explicit that there is no toast and no
 * dialog telling anyone they can only open it once: the row simply keeps its opened dress, and a
 * second tap does nothing at all.
 */
@Composable
private fun OpenedViewOnceRow(
    spec: ChatMediaSpec,
    phase: ViewOncePhase,
    language: MediaLanguage,
    modifier: Modifier,
) {
    val colors = chatColors()
    val label = if (phase == ViewOncePhase.Expired) {
        MediaStrings.expiredViewOnce(spec.kind, language)
    } else {
        MediaStrings.openedViewOnce(spec.kind, language)
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MediaGeometry.controlGap),
        modifier = modifier
            .padding(vertical = 2.dp)
            .testTag("chat_view_once_row_${spec.key}"),
    ) {
        OnceBadge(sealed = false, language = language)
        Text(
            text = label,
            style = TextStyle(fontSize = MediaGeometry.openedRowSize),
            color = colors.secondaryText,
        )
        Text(
            text = spec.timeLabel,
            style = TextStyle(fontSize = MediaGeometry.metaSize),
            color = colors.tertiaryText,
        )
    }
}

/** What a screen reader says about a picture that has no caption of its own. */
private fun contentDescription(spec: ChatMediaSpec, language: MediaLanguage): String =
    spec.caption.ifBlank { MediaStrings.kindName(spec.kind, language) }
