package com.ramadanplus.ui.chat.media

import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.json.JsonValue
import com.ramadanplus.data.json.array
import com.ramadanplus.data.json.field
import com.ramadanplus.data.json.nested
import com.ramadanplus.data.json.string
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
 * The thread copies the server's `type` straight into a bubble's `kind`, so these five strings are
 * the whole contract between this package and the server: a `video` is a video, and an
 * `image_once` is a picture that may be opened once. Nothing here guesses at a flag in the
 * metadata, because a guess that is wrong would draw a private photo as an ordinary one.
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
 * What the server says about a view-once message, read off the message's own `view_once` object.
 *
 * The sender's copy carries `view_once.receipt = { opened_at, opened_by }` and a `state` that flips
 * from `unopened` to `opened`; the recipient's copy carries `can_open`. That receipt is the only
 * evidence a sender ever gets, and with read receipts switched off it never arrives, which is why
 * [openedAtMillis] staying null is a normal state and not a failure to fetch something.
 */
data class ViewOnceServerState(
    val state: String? = null,
    val canOpen: Boolean? = null,
    val openedAtMillis: Long? = null,
    val openedBy: List<String> = emptyList(),
) {

    val isOpened: Boolean get() = state == "opened" || openedAtMillis != null

    companion object {
        /** Reads `view_once` from a message, or null when the message carries none. */
        fun read(json: JsonValue): ViewOnceServerState? {
            val viewOnce = json.nested("view_once") ?: return null
            val receipt = viewOnce.nested("receipt")
            val openedAt = receipt?.string("opened_at")?.let { instantMillis(it) }
                ?: viewOnce.string("opened_at")?.let { instantMillis(it) }
            val openedBy = receipt?.array("opened_by").orEmpty().mapNotNull { item ->
                (item as? JsonValue.Str)?.value
            }
            val canOpen = when (val flag = viewOnce.field("can_open")) {
                is JsonValue.Bool -> flag.value
                else -> null
            }
            return ViewOnceServerState(
                state = viewOnce.string("state"),
                canOpen = canOpen,
                openedAtMillis = openedAt,
                openedBy = openedBy,
            )
        }

        /** An ISO instant as milliseconds, or null when it cannot be read. */
        fun instantMillis(text: String): Long? {
            val format = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US)
            format.timeZone = java.util.TimeZone.getTimeZone("UTC")
            return runCatching { format.parse(text)?.time }.getOrNull()
        }
    }
}

/**
 * `message.view_once_opened`, as the socket sends it.
 *
 * The event is a hint, never the record: it tells the sender's screen which message was opened, and
 * the message itself is still what a reconnect reads back. The fields are read defensively for the
 * same reason every other frame is: a bad line must not take the connection down.
 */
data class ViewOnceOpenedEvent(
    val conversationId: String,
    val messageId: String,
    val userId: String,
    val openedAtMillis: Long?,
) {
    companion object {
        fun read(json: JsonValue): ViewOnceOpenedEvent? {
            val conversationId = json.string("conversation_id") ?: return null
            val messageId = json.string("message_id") ?: return null
            return ViewOnceOpenedEvent(
                conversationId = conversationId,
                messageId = messageId,
                userId = json.string("user_id").orEmpty(),
                openedAtMillis = json.string("opened_at")?.let { ViewOnceServerState.instantMillis(it) },
            )
        }
    }
}

/**
 * The two refusals the server answers a view-once open with, told apart from every other failure.
 *
 * `410 view_once_already_opened` means the message is spent: the row should say so rather than
 * offer a retry that cannot work. `422 view_once_type_mismatch` means the message is broken: it
 * says so too, and no amount of tapping fixes it.
 */
object ViewOnceRefusals {

    private const val ALREADY_OPENED = "view_once_already_opened"
    private const val TYPE_MISMATCH = "view_once_type_mismatch"

    fun isAlreadyOpened(error: DataError?): Boolean =
        error is DataError.Server && (error.statusCode == 410 || error.serverCode == ALREADY_OPENED)

    fun isTypeMismatch(error: DataError?): Boolean =
        error is DataError.Server && (error.statusCode == 422 || error.serverCode == TYPE_MISMATCH)

    /** True when retrying the same request can never succeed. */
    fun isTerminal(error: DataError?): Boolean = isAlreadyOpened(error) || isTypeMismatch(error)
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
    val durationMs: Long? = null,
    /** Width over height when it is known, so the row can hold its space before the file arrives. */
    val aspectRatio: Float? = null,
    /** The other side has read this message; only meaningful on a message of mine. */
    val readByThem: Boolean = false,
    /**
     * When the server says the recipient opened this view-once message, or null.
     *
     * This is the sender's whole signal. It comes from `view_once.receipt.opened_at`, never from a
     * read receipt, and it stays null when the recipient has read receipts off: the row then keeps
     * saying what it knows, which is that the message was sent.
     */
    val openedByThemAtMillis: Long? = null,
) {

    /** M7: a sticker is drawn with no bubble behind it. */
    val isSticker: Boolean get() = kind == MediaKind.Sticker

    /** M12: the sender's row says "اتفتحت" only when the server's receipt says it was opened. */
    val openedByThem: Boolean get() = mine && viewOnce && openedByThemAtMillis != null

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
         * The phase comes from two places and needs both. The server's `view_once` says whether the
         * message is spent (opened, or no longer openable), and the phone's own [ViewOnceLedger]
         * remembers the open that happened here, because M11 requires the row to stay opened even
         * after the conversation is closed and reopened and the server has not been asked again.
         *
         * The fourteen days are the phone's arithmetic: `ChatBubble` carries a formatted time label
         * and no instant, so the first time this phone drew the row stands in for the moment it was
         * sent. The server refuses a spent open anyway; this only stops the row from offering it.
         */
        fun of(
            bubble: ChatBubble,
            ledger: ViewOnceLedger?,
            nowMillis: Long,
            server: ViewOnceServerState? = null,
        ): ChatMediaSpec? {
            val kind = ChatMediaTypes.kindOf(bubble.kind) ?: return null
            val viewOnce = ChatMediaTypes.isViewOnce(bubble.kind)
            val phase = if (!viewOnce) {
                ViewOncePhase.Sealed
            } else {
                ViewOnceRules.phase(
                    openedAtMillis = ledger?.openedAt(bubble.key),
                    firstSeenMillis = ledger?.firstSeenAt(bubble.key, nowMillis) ?: nowMillis,
                    nowMillis = nowMillis,
                    serverOpened = server?.isOpened == true,
                    serverCanOpen = server?.canOpen,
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
                openedByThemAtMillis = if (bubble.mine) server?.openedAtMillis else null,
            )
        }
    }
}

/**
 * The bytes of one media file, or the reason they are not here yet.
 *
 * A bubble has three states and no fourth: loading, here, or failed. Keeping them in one value
 * stops the row from being able to draw a spinner and an error at the same time. [terminal] marks a
 * failure the server will repeat, so the row does not offer a retry that cannot work.
 */
data class MediaBytes(
    val bytes: ByteArray?,
    val error: DataError? = null,
    val terminal: Boolean = false,
) {

    val isLoading: Boolean get() = bytes == null && error == null

    val failed: Boolean get() = bytes == null && error != null

    companion object {
        fun of(localBytes: ByteArray?, url: String?): MediaBytes = when {
            localBytes != null -> MediaBytes(localBytes)
            url == null -> MediaBytes(
                bytes = null,
                error = DataError.NotConfigured("this message carries no media"),
                terminal = true,
            )
            else -> MediaBytes(null)
        }

        /** The state after a load came back. */
        fun after(result: DataResult<ByteArray>): MediaBytes = when (result) {
            is DataResult.Success -> MediaBytes(result.value)
            is DataResult.Failure -> MediaBytes(
                bytes = null,
                error = result.error,
                terminal = ViewOnceRefusals.isTerminal(result.error),
            )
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
