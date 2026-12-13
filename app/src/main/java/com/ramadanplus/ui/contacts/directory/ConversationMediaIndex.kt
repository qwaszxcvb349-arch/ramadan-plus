package com.ramadanplus.ui.contacts.directory

import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.ChatApi
import com.ramadanplus.data.model.Message

/** The five filters the media screen offers, in the order §22 draws them. */
enum class MediaFilter { Images, Videos, Documents, Links, Audio }

/** What one row of a filter is. */
enum class SharedMediaKind { Image, Video, Audio, Link, Document }

/**
 * One shared thing, as the conversation itself records it.
 *
 * Every field comes off a message the server returned: [mediaUrl] is the message's own media url,
 * [sentAtIso] its `created_at`, [senderName] the sender the server named. Nothing is synthesised.
 */
data class SharedMediaItem(
    val messageId: String,
    val kind: SharedMediaKind,
    /** The url `GET /media/{id}` is read through, for a picture, a video or a voice note. */
    val mediaUrl: String?,
    val mimeType: String?,
    /** The message's own text: a caption on a photo, or the message a link was sent in. */
    val text: String?,
    /** The link itself, for [SharedMediaKind.Link] only. */
    val link: String?,
    val sentAtIso: String,
    val senderName: String,
    val durationMs: Long?,
    /** The conversation's own ordering key, so a row can be opened where it sits. */
    val seq: Long,
)

/** One page of a filter: what was found, and where the next read starts. */
data class SharedMediaPage(
    val items: List<SharedMediaItem>,
    val nextCursor: String?,
    /** How many messages this page actually read, so the screen can say how far it got. */
    val messagesRead: Int,
    /** True when the read reached the start of the conversation. */
    val reachedStart: Boolean,
)

/**
 * How a filter can be served at all.
 *
 * The distinction matters to the reader: "there is nothing yet" and "this can never have anything"
 * are different sentences, and only one of them is worth waiting on.
 */
sealed interface FilterSupport {

    /**
     * The server has no route that lists shared media, so the list is built by reading the
     * conversation's own messages. [missingRoute] is the route that would replace this scan.
     */
    data class ReadFromThread(val missingRoute: String) : FilterSupport

    /** The server has no message type for this filter, so no scan can ever find one. */
    data class NoMessageType(val missingType: String) : FilterSupport
}

/**
 * Where the media screen reads from.
 *
 * It is an interface for one reason: the server has no shared-media endpoint, so the honest build
 * reads the thread instead. When `GET /conversations/{id}/media` lands, one implementation is
 * swapped in and the screen does not change.
 */
interface ConversationMediaIndex {

    /** What the server can do for [filter]. */
    fun support(filter: MediaFilter): FilterSupport

    /**
     * One page of [filter], newest first, starting at [cursor].
     *
     * [cursor] is the page cursor of whatever the implementation reads, so the caller only ever
     * passes back what a previous page returned.
     */
    suspend fun page(
        conversationId: String,
        filter: MediaFilter,
        cursor: String?,
        limit: Int = ChatApi.DEFAULT_PAGE_SIZE,
    ): DataResult<SharedMediaPage>
}

/**
 * The media index this build has: it reads the conversation's own messages.
 *
 * Why it exists: `API_SPECIFICATION.md` §6 has `GET /conversations/{id}/search?q=` and nothing that
 * lists a conversation's media, links or documents. So the screen is built against
 * [ConversationMediaIndex] and this implementation pages `GET /conversations/{id}/messages` and
 * keeps the messages a filter is about. It is real data, and it is incomplete in one stated way: it
 * only knows the messages it has read, which is why every page reports [SharedMediaPage.messagesRead]
 * and why the screen offers to read older messages instead of implying it saw the whole thread.
 *
 * Two exclusions, both deliberate:
 * - a view-once photo or video is not listed. It is sealed on purpose and cannot be opened again
 *   (M11), so a grid of it would be a row that cannot do what tapping it implies;
 * - a sticker is not listed as an image. It is not one, and §13 draws it as its own kind.
 */
class ThreadScanMediaIndex(private val chat: ChatApi) : ConversationMediaIndex {

    override fun support(filter: MediaFilter): FilterSupport = when (filter) {
        MediaFilter.Documents -> FilterSupport.NoMessageType(DOCUMENT_TYPE)
        else -> FilterSupport.ReadFromThread(MISSING_ROUTE)
    }

    override suspend fun page(
        conversationId: String,
        filter: MediaFilter,
        cursor: String?,
        limit: Int,
    ): DataResult<SharedMediaPage> {
        // Nothing to read for a type the server cannot carry. Answering with an empty page rather
        // than a failure keeps "there are no documents" out of the error state, where it would
        // read as "something went wrong".
        if (support(filter) is FilterSupport.NoMessageType) {
            return DataResult.Success(
                SharedMediaPage(items = emptyList(), nextCursor = null, messagesRead = 0, reachedStart = true),
            )
        }
        return when (val result = chat.messages(conversationId, cursor, limit)) {
            is DataResult.Failure -> result
            is DataResult.Success -> {
                val page = result.value
                val items = page.items.flatMap { itemsOf(it, filter) }
                DataResult.Success(
                    SharedMediaPage(
                        items = items,
                        nextCursor = page.nextCursor,
                        messagesRead = page.items.size,
                        reachedStart = page.isLast,
                    ),
                )
            }
        }
    }

    /** The rows one message contributes to [filter]; usually none. */
    fun itemsOf(message: Message, filter: MediaFilter): List<SharedMediaItem> {
        // A deleted message keeps its place in the thread and loses its body and its media, so
        // there is nothing to list for it.
        if (message.deletedAt != null) return emptyList()
        val sender = message.senderName
        val base = SharedMediaItem(
            messageId = message.id,
            kind = SharedMediaKind.Image,
            mediaUrl = message.media?.url,
            mimeType = message.media?.mimeType,
            text = message.body?.takeIf { it.isNotBlank() },
            link = null,
            sentAtIso = message.createdAt,
            senderName = sender,
            durationMs = message.durationMs,
            seq = message.seq,
        )
        return when (filter) {
            MediaFilter.Images ->
                if (message.type == ChatApi.TYPE_IMAGE && message.media != null) {
                    listOf(base.copy(kind = SharedMediaKind.Image))
                } else {
                    emptyList()
                }

            MediaFilter.Videos ->
                if (message.type == ChatApi.TYPE_VIDEO && message.media != null) {
                    listOf(base.copy(kind = SharedMediaKind.Video))
                } else {
                    emptyList()
                }

            MediaFilter.Audio ->
                if (message.type == ChatApi.TYPE_VOICE && message.media != null) {
                    listOf(base.copy(kind = SharedMediaKind.Audio))
                } else {
                    emptyList()
                }

            MediaFilter.Links -> {
                val link = if (message.type == ChatApi.TYPE_TEXT) SharedLinks.first(message.body) else null
                if (link == null) emptyList() else listOf(base.copy(kind = SharedMediaKind.Link, link = link))
            }

            MediaFilter.Documents -> emptyList()
        }
    }

    companion object {
        /** The route that would make this scan unnecessary. It does not exist on the server today. */
        const val MISSING_ROUTE = "GET /conversations/{id}/media"

        /** The message type that would make a documents list possible. It does not exist either. */
        const val DOCUMENT_TYPE = "document"
    }
}

/**
 * Finding a link in a message's text.
 *
 * It reads what the server stored and nothing else: a message whose body holds no address has no
 * link, and the address is returned exactly as it was written, because the row opens the link the
 * person actually sent.
 */
object SharedLinks {

    private val PATTERN = Regex("""(?:https?://|www\.)[^\s<>"]+""", RegexOption.IGNORE_CASE)

    /** The first address in [text], trimmed of the punctuation a sentence puts after it. */
    fun first(text: String?): String? = all(text).firstOrNull()

    /** Every address in [text], in the order it was written, without duplicates. */
    fun all(text: String?): List<String> {
        if (text.isNullOrBlank()) return emptyList()
        val found = mutableListOf<String>()
        for (match in PATTERN.findAll(text)) {
            val trimmed = match.value.trimEnd('.', ',', ';', ':', '!', '?', ')', ']', '}', '»', '،', '؛', '؟')
            if (trimmed.isEmpty()) continue
            val full = if (trimmed.startsWith("www.", ignoreCase = true)) "https://$trimmed" else trimmed
            if (found.none { it == full }) found += full
        }
        return found
    }
}
