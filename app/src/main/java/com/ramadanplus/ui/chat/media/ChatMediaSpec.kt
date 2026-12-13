package com.ramadanplus.ui.chat.media

import com.ramadanplus.data.DataError
import com.ramadanplus.ui.chat.BubbleReceipt
import com.ramadanplus.ui.chat.ChatBubble
import com.ramadanplus.ui.chat.ChatFormat

/** The three things section 13 adds to a bubble: a picture, a video and a sticker. */
enum class MediaKind { Image, Video, Sticker }

/** Where a view-once message is in its life (M10, M11, and the fourteen days of validity). */
enum class ViewOncePhase { Sealed, Opened, Expired }

/**
 * The message types §13 needs, as they are spelled on the wire.
 *
 * The thread copies the server's `type` straight into a bubble's `kind`, so these four strings are
 * the whole contract between this package and the server: a `video` is a video, and an `image_once`
 * is a picture that may be opened once. Nothing here guesses at a flag in the metadata, because a
 * guess that is wrong would draw a private photo as an ordinary one.
 */
object ChatMediaTypes {
    const val IMAGE = "image"
    const val VIDEO = "video"
    const val STICKER = "sticker"
    const val IMAGE_ONCE = "image_once"
    const val VIDEO_ONCE = "video_once"

    fun kindOf(type: String): MediaKind? = when (type) {
        IMAGE, IMAGE_ONCE -> MediaKind.Image
        VIDEO, VIDEO_ONCE -> MediaKind.Video
        STICKER -> MediaKind.Sticker
        else -> null
    }

    fun isViewOnce(type: String): Boolean = type == IMAGE_ONCE || type == VIDEO_ONCE

    fun isMedia(type: String): Boolean = kindOf(type) != null

    /** The type a send should carry for this kind of file. */
    fun sendType(kind: MediaKind, viewOnce: Boolean): String = when (kind) {
        MediaKind.Image -> if (viewOnce) IMAGE_ONCE else IMAGE
        MediaKind.Video -> if (viewOnce) VIDEO_ONCE else VIDEO
        MediaKind.Sticker -> STICKER
    }
}

/**
 * One media bubble, as the drawing code needs it.
 *
 * It is separate from `ChatBubble` because a bubble is what the thread stores and this is what one
 * row of §13 draws: the same message is a picture at the sender and a sealed row at the recipient,
 * and that difference belongs to the view, not to the message.
 */
data class ChatMediaSpec(
    val key: String,
    val kind: MediaKind,
    val mine: Boolean,
    /** The sender's own words under the media, with the media label stripped off (see [MediaCaption]). */
    val caption: String,
    val timeLabel: String,
    val viewOnce: Boolean = false,
    val phase: ViewOncePhase = ViewOncePhase.Sealed,
    val mediaUrl: String? = null,
    val localBytes: ByteArray? = null,
    /**
     * A preview the server has already blurred, or null.
     *
     * The phone never blurs anything itself: `Modifier.blur` draws only on Android 12 and up, so a
     * phone below that would show a sharp picture of a photo that is meant to stay closed. A
     * preview is drawn only when the server says it is one.
     */
    val blurredPreviewUrl: String? = null,
    val durationMs: Long? = null,
    /** Width over height when it is known, so the row can hold its space before the file arrives. */
    val aspectRatio: Float? = null,
    /** The other side has read this message; on a view-once one that is what "اتفتحت" rests on. */
    val readByThem: Boolean = false,
) {

    /** M7: a sticker is drawn with no bubble behind it. */
    val isSticker: Boolean get() = kind == MediaKind.Sticker

    /** M12: the sender keeps the thumbnail, and never gets a route to open it again. */
    val openedByThem: Boolean get() = mine && viewOnce && readByThem

    /** M10: only the recipient, only while sealed, and only when there is a file to fetch. */
    val canOpenNow: Boolean
        get() = viewOnce && !mine && phase == ViewOncePhase.Sealed &&
            (mediaUrl != null || localBytes != null)

    /** M11: a received view-once row loses its picture the moment it is opened. */
    val showsPicture: Boolean get() = !viewOnce || mine

    companion object {

        /**
         * The spec for one bubble.
         *
         * The phase comes from the phone's own record ([ViewOnceLedger]) because `ChatBubble` carries
         * a formatted time label and no instant, so a message's age cannot be read off it. The first
         * time this phone draws a view-once row stands in for the moment it was sent; when the
         * bubble grows a `createdAt` the real instant replaces it here and nothing else moves.
         */
        fun of(bubble: ChatBubble, ledger: ViewOnceLedger?, nowMillis: Long): ChatMediaSpec? {
            val kind = ChatMediaTypes.kindOf(bubble.kind) ?: return null
            val viewOnce = ChatMediaTypes.isViewOnce(bubble.kind)
            val phase = if (!viewOnce) {
                ViewOncePhase.Sealed
            } else {
                ViewOnceRules.phase(
                    openedAtMillis = ledger?.openedAt(bubble.key),
                    firstSeenMillis = ledger?.firstSeenAt(bubble.key, nowMillis) ?: nowMillis,
                    nowMillis = nowMillis,
                )
            }
            return ChatMediaSpec(
                key = bubble.key,
                kind = kind,
                mine = bubble.mine,
                caption = MediaCaption.fromBody(bubble.body),
                timeLabel = bubble.timeLabel,
                viewOnce = viewOnce,
                phase = phase,
                mediaUrl = bubble.mediaUrl,
                localBytes = bubble.localBytes,
                durationMs = bubble.durationMs,
                readByThem = bubble.mine && bubble.receipt == BubbleReceipt.Read,
            )
        }
    }
}

/**
 * The bytes of one media file, or the reason they are not here yet.
 *
 * A bubble has three states and no fourth: loading, here, or failed. Keeping them in one value
 * stops the row from being able to draw a spinner and an error at the same time.
 */
data class MediaBytes(val bytes: ByteArray?, val error: DataError? = null) {

    val isLoading: Boolean get() = bytes == null && error == null

    val failed: Boolean get() = bytes == null && error != null

    companion object {
        fun of(localBytes: ByteArray?, url: String?): MediaBytes = when {
            localBytes != null -> MediaBytes(localBytes)
            url == null -> MediaBytes(null, DataError.NotConfigured("this message carries no media"))
            else -> MediaBytes(null)
        }
    }
}

/**
 * The caption a media bubble draws.
 *
 * The thread writes a media message's body as its label plus whatever the sender typed
 * (`ChatFormat.bubbleText`), so an image with no caption arrives as "📷 صورة". A media bubble draws
 * the picture and the caption, not the label, so the label is taken off here. When the body is
 * exactly the label the caption is empty, which is what M2 means by "لو فيه كابشن".
 */
object MediaCaption {

    private val labels = listOf(
        ChatFormat.IMAGE_MESSAGE,
        ChatFormat.VOICE_MESSAGE,
        ChatFormat.STICKER_MESSAGE,
    )

    fun fromBody(body: String): String {
        val trimmed = body.trim()
        if (trimmed.isEmpty()) return ""
        for (label in labels) {
            if (trimmed == label) return ""
            if (trimmed.startsWith(label + "\n")) return trimmed.removePrefix(label + "\n").trim()
        }
        return trimmed
    }
}
