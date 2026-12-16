package com.ramadanplus.ui.chat

import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.ChatApi
import com.ramadanplus.data.api.GroupsApi
import com.ramadanplus.data.api.MediaApi
import com.ramadanplus.data.chat.ChatEvent
import com.ramadanplus.data.media.MediaTypes
import com.ramadanplus.data.model.ChatMember
import com.ramadanplus.data.model.Conversation
import com.ramadanplus.data.model.Message
import com.ramadanplus.data.model.MessageMention
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

/**
 * The conversation list's work, with no Compose and no Android in it.
 *
 * Everything here can be run against the real [ChatApi] interface by a plain JVM test, which is
 * where the empty state and the failure copy are proved rather than eyeballed.
 */
class ChatListController(
    private val api: ChatApi,
    private val zone: TimeZone = TimeZone.getDefault(),
) {

    var state: ChatListUiState = ChatListUiState.Loading
        private set

    suspend fun load(notice: String? = null): ChatListUiState {
        state = when (val result = api.conversations()) {
            is DataResult.Success -> {
                val rows = result.value.items.map { ChatFormat.row(it, zone) }
                if (rows.isEmpty()) ChatListUiState.Empty else ChatListUiState.Ready(rows, notice)
            }
            is DataResult.Failure -> ChatListUiState.Failed(result.error)
        }
        return state
    }

    /**
     * A pushed event, applied to the one row it changes.
     *
     * The list is the first thing a person looks at, so a message arriving while it is open has to
     * move it. Patching one row is the right shape: reloading the whole list on every message is a
     * round trip per message and a flicker of the rows that did not change.
     *
     * What the event can carry is patched at once - the preview, the hour, whether the message was
     * deleted, and the row's place. What it cannot carry is the unread count, which is the server's
     * arithmetic, so that one conversation is read back rather than counted here. A conversation
     * the list does not have at all is the one case that reloads the list: a row needs a title, and
     * inventing one from a message is not possible.
     */
    suspend fun onEvent(event: ChatEvent): ChatListUiState {
        val rows = (state as? ChatListUiState.Ready)?.rows ?: return state
        when (event) {
            is ChatEvent.NewMessage -> {
                val id = event.message.conversationId
                if (rows.none { it.conversationId == id }) return load()
                patch(id) { row ->
                    row.copy(
                        preview = ChatFormat.preview(event.message),
                        timeLabel = ChatFormat.timeLabel(event.message.createdAt, zone),
                        lastMessageDeleted = event.message.deletedAt != null,
                    )
                }
                readBack(id)
            }
            is ChatEvent.MessageDeleted -> {
                if (rows.none { it.conversationId == event.conversationId }) return state
                // Which message was the row's preview is not on the row, so the row is read again
                // rather than guessed at from the id that went away.
                readBack(event.conversationId)
            }
            // A read receipt moves a tick inside the thread and nothing on the row: the badge is
            // this person's unread, not the other side's reading. Drawing something here would be
            // inventing an effect, so the rows are left exactly as they are.
            else -> Unit
        }
        return state
    }

    /** Applies a change to one row and moves it to the top of the unpinned block. */
    private fun patch(conversationId: String, change: (ChatRow) -> ChatRow) {
        val ready = state as? ChatListUiState.Ready ?: return
        val touched = ready.rows.firstOrNull { it.conversationId == conversationId } ?: return
        val changed = change(touched)
        val rest = ready.rows.filterNot { it.conversationId == conversationId }
        // Pinned rows stay above the rest, as the server orders them; among the rest, the row that
        // just moved is the newest activity.
        val (pinned, unpinned) = rest.partition { it.pinned }
        val rows = if (changed.pinned) pinned + changed + unpinned else pinned + listOf(changed) + unpinned
        state = ready.copy(rows = rows)
    }

    /** Reads one conversation back and corrects its row: the count and the flags are the server's. */
    private suspend fun readBack(conversationId: String) {
        when (val result = api.conversation(conversationId)) {
            is DataResult.Success -> {
                val fresh = ChatFormat.row(result.value, zone)
                patch(conversationId) { fresh }
            }
            // The patched row stays as it is: a failed refresh must not blank a row that is right
            // about everything except the badge.
            is DataResult.Failure -> Unit
        }
    }

    /**
     * The state as it stands, with the failure written on it.
     *
     * A refused action leaves the list alone: the rows stay where they are and the reason is drawn
     * above them. Reloading here instead was the bug - the reload overwrote the failure with the
     * server's list, so a refused pin looked like a tap that did nothing.
     */
    private fun withNotice(message: String): ChatListUiState {
        state = when (val current = state) {
            is ChatListUiState.Ready -> current.copy(notice = message)
            is ChatListUiState.Empty -> ChatListUiState.Ready(emptyList(), message)
            else -> current
        }
        return state
    }

    /**
     * Mutes, archives or pins a conversation, then reads the list back.
     *
     * The marker a person sees comes from the server's row on the next load, never from a local flag
     * flipped here: mute survives a restart, and a flag in memory would not.
     *
     * The answer's own echo is discarded on purpose. The route answers 200 with the conversation's
     * three flags, and writing them from that response would make this screen a second place that
     * decides what the row says - so there is one path here, not two: send, then read.
     */
    suspend fun setSettings(
        conversationId: String,
        muted: Boolean? = null,
        archived: Boolean? = null,
        pinned: Boolean? = null,
    ): ChatListUiState {
        return when (val result = api.setSettings(conversationId, muted, archived, pinned)) {
            is DataResult.Failure -> withNotice(ChatFormat.loadErrorLabel(result.error))
            is DataResult.Success -> load()
        }
    }

    /** Marks a conversation unread again, which the server does by moving the read cursor back one. */
    suspend fun markUnread(conversationId: String): ChatListUiState {
        return when (val result = api.markUnread(conversationId)) {
            is DataResult.Failure -> withNotice(ChatFormat.loadErrorLabel(result.error))
            is DataResult.Success -> load()
        }
    }

    /**
     * Removes the conversation for this account only. The messages stay and the other person still
     * sees the thread; the next message that arrives puts it back in the list.
     */
    suspend fun delete(conversationId: String): ChatListUiState {
        return when (val result = api.deleteConversation(conversationId)) {
            is DataResult.Failure -> withNotice(ChatFormat.loadErrorLabel(result.error))
            is DataResult.Success -> load()
        }
    }

    /**
     * The archived section: the same rows, from the list the default one leaves out.
     *
     * It answers the same sealed state the list does, so a network failure is drawn as a failure.
     * The previous version turned every failure into an empty list, which the screen printed as
     * "مفيش محادثات مؤرشفة" - telling the person their archive was empty when it had not been read.
     */
    suspend fun loadArchived(): ChatListUiState = when (val result = api.archivedConversations()) {
        is DataResult.Success -> {
            val rows = result.value.items.map { ChatFormat.row(it, zone) }
            if (rows.isEmpty()) ChatListUiState.Empty else ChatListUiState.Ready(rows)
        }
        is DataResult.Failure -> ChatListUiState.Failed(result.error)
    }
}

/**
 * One conversation's work: loading it, sending into it, retrying a send that failed, receiving
 * what the realtime socket pushes, and searching inside it.
 *
 * The three rules the API imposes are kept here, not in the screen:
 *
 * - a sent message is ordered by `seq`, which only the server assigns. A message still on its way
 *   has no `seq`, so it is drawn after the newest one the server has, not interleaved by its
 *   device clock.
 * - a retry sends the same `clientId` again, so a message that did arrive cannot become two.
 * - a refused body leaves no bubble behind. A failed *transport* leaves the bubble and a retry;
 *   a body the server validated as empty was never sent, so keeping it would be a claim it was.
 *
 * [myUserId] is the signed-in user's id, which decides which bubbles are the reader's own. It is
 * passed in rather than guessed: a screen that guesses puts the person's own words on the wrong
 * side of their own conversation.
 *
 * [media] is the uploader. It is null only in a wiring that has no backend at all, and a send of a
 * file then says so instead of drawing a bubble that was never going anywhere.
 *
 * [groups] is how the @ list knows who is in the conversation. It is null in a wiring with no
 * groups API, and then a group simply has no member list - typing @ stays plain text rather than
 * offering names this phone cannot read.
 */
class ChatThreadController(
    private val api: ChatApi,
    private val conversationId: String,
    private val myUserId: String,
    private val zone: TimeZone = TimeZone.getDefault(),
    private val newClientId: () -> String = { UUID.randomUUID().toString() },
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val media: MediaApi? = null,
    private val groups: GroupsApi? = null,
) {

    /** A message this app is trying to send: it exists here until the server gives it an id. */
    private data class Pending(
        val clientId: String,
        val body: String,
        val createdAtMillis: Long,
        val state: ChatBubbleState,
        val kind: String = ChatApi.TYPE_TEXT,
        val localBytes: ByteArray? = null,
        val durationMs: Long? = null,
        /** Set once the file is on the server, so a retry sends the message without uploading again. */
        val mediaId: String? = null,
        /** The message this one answers, kept so a retry still carries the reply. */
        val replyToMessageId: String? = null,
        /** The members this message names, kept so a retry still carries the mentions. */
        val mentions: List<MessageMention> = emptyList(),
    )

    private var conversation: Conversation? = null
    private val sent = LinkedHashMap<String, Message>()
    private val pending = mutableListOf<Pending>()
    private var nextCursor: String? = null

    /** The highest seq the other side is known to have read, from the realtime channel only. */
    private var peerReadSeq: Long = 0L

    /** When the other side's typing indicator goes quiet on its own. */
    private var typingUntil: Long = 0L

    /** Messages received here and not yet reported as delivered, so the sender can be told. */
    private val awaitingDelivery = LinkedHashSet<String>()

    var state: ChatThreadUiState = ChatThreadUiState(conversationId = conversationId)
        private set

    /** Loads the newest page and the conversation's own header. */
    suspend fun load(): ChatThreadUiState {
        state = state.copy(loading = true, error = null, sendError = null)

        when (val page = api.messages(conversationId)) {
            is DataResult.Failure -> return fail(page.error)
            is DataResult.Success -> {
                sent.clear()
                awaitingDelivery.clear()
                page.value.items.forEach { message ->
                    sent[message.id] = message
                    // A message this phone now holds is delivered, and the sender is entitled to
                    // know it. The report goes out after the header below, once per load.
                    if (message.senderId.isNotEmpty() && message.senderId != myUserId) {
                        awaitingDelivery += message.id
                    }
                }
                nextCursor = page.value.nextCursor
            }
        }
        when (val header = api.conversation(conversationId)) {
            is DataResult.Failure -> return fail(header.error)
            is DataResult.Success -> conversation = header.value
        }
        val header = conversation
        state = state.copy(
            title = header?.let { ChatFormat.title(it) }.orEmpty(),
            isGroup = header?.isGroup == true,
            members = membersOf(header),
            canPost = header?.canPost ?: true,
            pins = header?.pins.orEmpty(),
            // Pinning is the same right as editing the group's info; in a direct chat both people
            // may, and the server is the one that decides either way.
            canPin = header?.let { it.groupPermissions?.canEditInfo ?: true } ?: false,
        )

        // Opening a conversation is reading it, so the read position moves to the newest message we
        // were shown. The position is the server's: the app never keeps a count of its own. A
        // failure here is not shown, because it changes nothing on this screen - the unread count
        // simply stays where the server has it.
        markReadUpToNewest()
        markDelivered()

        publish()
        return state
    }

    /** The next older page, for a conversation that is longer than one screen. */
    suspend fun loadOlder(): ChatThreadUiState {
        val cursor = nextCursor ?: return state
        if (state.loadingOlder) return state
        state = state.copy(loadingOlder = true)
        when (val page = api.messages(conversationId, cursor)) {
            is DataResult.Success -> {
                page.value.items.forEach { message ->
                    sent[message.id] = message
                    if (message.senderId.isNotEmpty() && message.senderId != myUserId) {
                        awaitingDelivery += message.id
                    }
                }
                nextCursor = page.value.nextCursor
                state = state.copy(loadingOlder = false)
            }
            is DataResult.Failure -> state = state.copy(
                loadingOlder = false,
                sendError = ChatFormat.loadErrorLabel(page.error),
            )
        }
        publish()
        return state
    }

    /**
     * Who is in this conversation, for the @ list.
     *
     * Read from the groups endpoint, which is the route that lists a group's members (there is no
     * `/conversations/{id}/members`: it answers 404). The conversation body carries the same people,
     * so it is the fallback - a list of the members the server already sent beats no list at all.
     */
    private suspend fun membersOf(header: Conversation?): List<ChatMember> {
        if (header == null || !header.isGroup) return emptyList()
        val groupId = header.groupId
        val listing = groups
        if (groupId != null && listing != null) {
            val listed = mutableListOf<ChatMember>()
            var cursor: String? = null
            var pages = 0
            while (pages < MEMBER_PAGE_LIMIT) {
                when (val page = listing.members(groupId, cursor)) {
                    is DataResult.Failure -> break
                    is DataResult.Success -> {
                        page.value.items.forEach { member ->
                            listed += ChatMember(member.userId, member.displayName, member.avatarUrl)
                        }
                        cursor = page.value.nextCursor
                    }
                }
                pages++
                if (cursor == null) break
            }
            if (listed.isNotEmpty()) {
                // The reader is not somebody they can mention, so they are not in the list.
                return listed.distinctBy { it.userId }.filter { it.userId != myUserId }
            }
        }
        return header.members.filter { it.userId != myUserId }
    }

    /** The composer's text. Kept across a failed send so the words are not lost. */
    fun updateDraft(text: String): ChatThreadUiState {
        state = state.copy(
            draft = text,
            sendError = null,
            // The @ list follows the text: it opens on a bare @ and narrows as the name is typed.
            mentionQuery = if (state.isGroup) ChatMentions.query(text) else null,
            // A name taken out of the text is not a mention any more, so its id must not travel.
            pendingMentions = ChatMentions.stillInBody(text, state.pendingMentions),
        )
        return state
    }

    /**
     * Picks a member from the @ list.
     *
     * The name goes into the text where the @ token was, and the member's id stays with the message
     * until it is sent. The list closes because the inserted name ends with a space, which is the
     * same rule that closes it when somebody types one.
     */
    fun pickMention(userId: String): ChatThreadUiState {
        val member = state.members.firstOrNull { it.userId == userId } ?: return state
        val text = ChatMentions.insert(state.draft, member)
        updateDraft(text)
        state = state.copy(
            pendingMentions = (state.pendingMentions + ChatMentions.mentionOf(member)).distinctBy { it.userId },
        )
        return state
    }

    /**
     * Sends what is in the composer.
     *
     * A whitespace-only body is sent rather than filtered here: the contract refuses it, and a
     * client that silently drops it teaches the person nothing about why nothing happened.
     */
    suspend fun send(replyToMessageId: String? = null): ChatThreadUiState {
        val body = state.draft
        if (body.isEmpty() || state.sending) return state
        // The composer is disabled when the server says this person may not post, but a send that
        // still fires - a queued tap, a retry - must not reach the server to be refused either.
        if (!state.canPost) return state
        return dispatch(
            clientId = newClientId(),
            body = body,
            replyToMessageId = replyToMessageId,
            mentions = ChatMentions.stillInBody(body, state.pendingMentions),
        )
    }

    /**
     * Pins a message, or replaces its pin with a fresh seven-day one.
     *
     * The banner is read back from the server after the call rather than patched here: the pin's
     * expiry and the server's idea of "live" are the server's to say.
     */
    suspend fun pin(messageId: String, durationSeconds: Int? = null): ChatThreadUiState {
        if (state.pinBusy) return state
        state = state.copy(pinBusy = true)
        val result = api.pin(conversationId, messageId, durationSeconds)
        state = state.copy(pinBusy = false)
        return when (result) {
            is DataResult.Success -> refreshPins()
            is DataResult.Failure -> state.copy(sendError = pinFailureText(result.error))
        }
    }

    suspend fun unpin(messageId: String): ChatThreadUiState {
        if (state.pinBusy) return state
        state = state.copy(pinBusy = true)
        val result = api.unpin(conversationId, messageId)
        state = state.copy(pinBusy = false)
        return when (result) {
            is DataResult.Success -> refreshPins()
            is DataResult.Failure -> state.copy(sendError = pinFailureText(result.error))
        }
    }

    /** True when a pin arrived over the socket and the banner has to be read back to show it. */
    var pinsNeedRefresh: Boolean = false
        private set

    /** Reads the pins back after a socket event, and clears the flag. */
    suspend fun refreshPinsFromServer(): ChatThreadUiState {
        pinsNeedRefresh = false
        return refreshPins()
    }

    private suspend fun refreshPins(): ChatThreadUiState {
        val header = api.conversation(conversationId)
        if (header is DataResult.Success) {
            state = state.copy(pins = header.value.pins, sendError = null)
        }
        return state
    }

    private fun pinFailureText(error: DataError): String = when (error) {
        is DataError.Conflict -> "المجموعة فيها ٤ مثبتات. شيل واحد الأول."
        is DataError.Forbidden -> "المالك أو المشرف بس اللي يثبت في المجموعة"
        is DataError.NotFound -> "الرسالة دي مش موجودة خلاص"
        else -> ChatFormat.loadErrorLabel(error)
    }

    /** Sends a failed bubble again, with the client id it was first given. */
    suspend fun retry(clientId: String): ChatThreadUiState {
        val failed = pending.firstOrNull { it.clientId == clientId } ?: return state
        if (failed.state == ChatBubbleState.Sending) return state
        if (failed.kind == ChatApi.TYPE_TEXT) {
            return dispatch(
                clientId = clientId,
                body = failed.body,
                replyToMessageId = failed.replyToMessageId,
                mentions = failed.mentions,
            )
        }
        // A file that failed on the wire is retried from the bytes still held for it; one that
        // failed after the upload reuses the media id, so the same picture is not stored twice.
        val bytes = failed.localBytes ?: return state
        val mime = MediaTypes.sniff(bytes) ?: return state
        pending[pending.indexOfFirst { it.clientId == clientId }] = failed.copy(state = ChatBubbleState.Sending)
        state = state.copy(sendError = null)
        publish()
        return deliver(clientId, failed.kind, bytes, mime, failed.durationMs)
    }

    private suspend fun dispatch(
        clientId: String,
        body: String,
        replyToMessageId: String? = null,
        mentions: List<MessageMention> = emptyList(),
    ): ChatThreadUiState {
        val index = pending.indexOfFirst { it.clientId == clientId }
        if (index >= 0) {
            pending[index] = pending[index].copy(state = ChatBubbleState.Sending)
        } else {
            pending += Pending(
                clientId = clientId,
                body = body,
                createdAtMillis = clock(),
                state = ChatBubbleState.Sending,
                replyToMessageId = replyToMessageId,
                mentions = mentions,
            )
        }
        state = state.copy(draft = "", sendError = null, mentionQuery = null, pendingMentions = emptyList())
        publish()

        val inFlight = pending.firstOrNull { it.clientId == clientId }
        when (val result = api.send(conversationId, clientId, body, inFlight?.replyToMessageId, inFlight?.mentions.orEmpty())) {
            is DataResult.Success -> {
                pending.removeAll { it.clientId == clientId }
                sent[result.value.id] = result.value
                state = state.copy(sendError = null)
            }
            is DataResult.Failure -> {
                if (result.error is DataError.Validation) {
                    // Never sent, so no bubble may stay behind: it would claim the message exists.
                    pending.removeAll { it.clientId == clientId }
                    state = state.copy(
                        draft = body,
                        sendError = ChatFormat.sendErrorLabel(result.error),
                        pendingMentions = mentions,
                    )
                } else {
                    val failedIndex = pending.indexOfFirst { it.clientId == clientId }
                    if (failedIndex >= 0) {
                        pending[failedIndex] = pending[failedIndex].copy(state = ChatBubbleState.Failed)
                    }
                    state = state.copy(sendError = ChatFormat.sendErrorLabel(result.error))
                }
            }
        }
        publish()
        return state
    }

    // --- media -------------------------------------------------------------------------------

    /**
     * Sends a picture.
     *
     * The bytes are checked against the same rules the server applies before anything is uploaded,
     * so a file that could never be accepted costs no data. A file the server refuses for its own
     * reason is reported with that reason.
     */
    suspend fun sendImage(
        bytes: ByteArray,
        fileName: String = "image.jpg",
        viewOnce: Boolean = false,
    ): ChatThreadUiState {
        // The type is the file's, not a constant: a video sent as TYPE_IMAGE was the reason the app
        // could display video and view-once and never send either. A once-message is a type of its
        // own on the server - it is sealed at upload and reads back as image_once/video_once - so
        // the view-once switch changes the type rather than adding a flag.
        val video = VIDEO_SUFFIXES.any { fileName.lowercase().endsWith(it) }
        val kind = when {
            video && viewOnce -> ChatApi.TYPE_VIDEO_ONCE
            video -> ChatApi.TYPE_VIDEO
            viewOnce -> ChatApi.TYPE_IMAGE_ONCE
            else -> ChatApi.TYPE_IMAGE
        }
        return sendMediaFile(kind = kind, bytes = bytes, fileName = fileName, durationMs = null)
    }

    /** Sends a voice note, with the length its recording actually had. */
    suspend fun sendVoice(bytes: ByteArray, durationMs: Long): ChatThreadUiState =
        sendMediaFile(kind = ChatApi.TYPE_VOICE, bytes = bytes, fileName = "voice.m4a", durationMs = durationMs)

    /** Sends a sticker. A sticker is an image the other side draws without a bubble around it. */
    suspend fun sendSticker(bytes: ByteArray, fileName: String = "sticker.png"): ChatThreadUiState =
        sendMediaFile(kind = ChatApi.TYPE_STICKER, bytes = bytes, fileName = fileName, durationMs = null)

    private suspend fun sendMediaFile(
        kind: String,
        bytes: ByteArray,
        fileName: String,
        durationMs: Long?,
    ): ChatThreadUiState {
        if (state.sending) return state
        if (media == null) {
            state = state.copy(sendError = ChatFormat.MEDIA_NOT_AVAILABLE)
            return state
        }
        val mime = MediaTypes.sniff(bytes)
        if (mime == null || MediaTypes.check(kind, bytes) != null) {
            state = state.copy(sendError = ChatFormat.MEDIA_REJECTED)
            return state
        }
        val clientId = newClientId()
        pending += Pending(
            clientId = clientId,
            body = "",
            createdAtMillis = clock(),
            state = ChatBubbleState.Sending,
            kind = kind,
            localBytes = bytes,
            durationMs = durationMs,
        )
        state = state.copy(sendError = null)
        publish()
        return deliver(clientId, kind, bytes, mime, durationMs)
    }

    private suspend fun deliver(
        clientId: String,
        kind: String,
        bytes: ByteArray,
        mime: String,
        durationMs: Long?,
    ): ChatThreadUiState {
        val uploader = media
        if (uploader == null) {
            markFailed(clientId, ChatFormat.MEDIA_NOT_AVAILABLE)
            return state
        }
        val index = pending.indexOfFirst { it.clientId == clientId }
        if (index < 0) return state

        var mediaId = pending[index].mediaId
        if (mediaId == null) {
            val fileName = when (kind) {
                ChatApi.TYPE_VOICE -> "voice.m4a"
                ChatApi.TYPE_STICKER -> "sticker.png"
                else -> "image.jpg"
            }
            when (val upload = uploader.upload(kind, mime, fileName, bytes)) {
                is DataResult.Failure -> {
                    markFailed(clientId, ChatFormat.mediaErrorLabel(upload.error))
                    return state
                }
                is DataResult.Success -> {
                    mediaId = upload.value.id
                    val at = pending.indexOfFirst { it.clientId == clientId }
                    if (at >= 0) pending[at] = pending[at].copy(mediaId = mediaId)
                }
            }
        }

        when (val result = api.sendMedia(conversationId, clientId, kind, mediaId, durationMs = durationMs)) {
            is DataResult.Success -> {
                pending.removeAll { it.clientId == clientId }
                sent[result.value.id] = result.value
                state = state.copy(sendError = null)
            }
            is DataResult.Failure -> {
                if (result.error is DataError.Validation) {
                    // The server refused the message itself; the file is on the server but no
                    // message points at it, so no bubble may stay behind claiming one does.
                    pending.removeAll { it.clientId == clientId }
                    state = state.copy(sendError = ChatFormat.mediaErrorLabel(result.error))
                } else {
                    markFailed(clientId, ChatFormat.mediaErrorLabel(result.error))
                }
            }
        }
        publish()
        return state
    }

    private fun markFailed(clientId: String, label: String) {
        val index = pending.indexOfFirst { it.clientId == clientId }
        if (index >= 0) pending[index] = pending[index].copy(state = ChatBubbleState.Failed)
        state = state.copy(sendError = label)
        publish()
    }

    // --- realtime ----------------------------------------------------------------------------

    /**
     * Applies one event from the socket to this conversation.
     *
     * Every event is additive or a correction of something already on screen; none of them can
     * remove a message the server holds, and a message that arrives twice (over the socket and in
     * the answer to a send) is stored by id, so it can only appear once.
     */
    fun onEvent(event: ChatEvent): ChatThreadUiState {
        when (event) {
            is ChatEvent.NewMessage -> {
                val message = event.message
                if (message.conversationId == conversationId) {
                    sent[message.id] = message
                    if (message.senderId != myUserId) {
                        awaitingDelivery += message.id
                        typingUntil = 0L
                    }
                }
            }

            is ChatEvent.ReadReceipt -> {
                if (event.conversationId == conversationId && event.userId != myUserId) {
                    peerReadSeq = maxOf(peerReadSeq, event.upToSeq)
                }
            }

            is ChatEvent.MessageDeleted -> {
                if (event.conversationId == conversationId) {
                    sent[event.messageId]?.let { message ->
                        sent[event.messageId] = message.copy(body = null, deletedAt = isoNow())
                    }
                }
            }

            is ChatEvent.Pins -> {
                if (event.conversationId == conversationId) {
                    if (!event.pinned) {
                        // An unpin needs no expiry to apply: the row leaves the banner now.
                        state = state.copy(
                            pins = state.pins.filterNot { it.message.id == event.messageId },
                        )
                    } else {
                        // A pin does: the event has no `expires_at`, so the banner is read back.
                        pinsNeedRefresh = true
                    }
                }
            }

            is ChatEvent.Typing -> {
                if (event.conversationId == conversationId && event.userId != myUserId) {
                    typingUntil = if (event.typing) clock() + TYPING_WINDOW_MILLIS else 0L
                }
            }

            else -> Unit
        }
        publish()
        return state
    }

    /** Drops the typing indicator once its window has passed. */
    fun expireTyping(): ChatThreadUiState {
        if (typingUntil != 0L && clock() >= typingUntil) typingUntil = 0L
        publish()
        return state
    }

    /** Moves this device's read position to the newest message it is showing. */
    suspend fun markReadUpToNewest(): ChatThreadUiState {
        val newest = sent.values.maxOfOrNull { it.seq } ?: 0L
        val known = conversation?.myLastReadSeq ?: 0L
        if (newest > known) {
            if (api.markRead(conversationId, newest) is DataResult.Success) {
                conversation = conversation?.copy(myLastReadSeq = newest)
            }
        }
        return state
    }

    /**
     * Tells the server which messages this device now holds.
     *
     * It is the sender's only evidence that a message reached the other phone, and the service
     * stores one receipt per message per person, so reporting the same id twice is harmless.
     */
    suspend fun markDelivered(): ChatThreadUiState {
        val ids = awaitingDelivery.toList()
        if (ids.isEmpty()) return state
        if (api.markDelivered(conversationId, ids) is DataResult.Success) {
            awaitingDelivery.removeAll(ids.toSet())
        }
        return state
    }

    // --- search ------------------------------------------------------------------------------

    fun openSearch(): ChatThreadUiState {
        state = state.copy(search = ChatSearchUiState(open = true))
        return state
    }

    fun closeSearch(): ChatThreadUiState {
        state = state.copy(search = ChatSearchUiState())
        return state
    }

    fun updateSearchQuery(text: String): ChatThreadUiState {
        state = state.copy(search = state.search.copy(query = text, error = null))
        return state
    }

    /**
     * Searches inside this conversation, newest match first.
     *
     * The query is the server's to match; this only decides when it is worth asking. One character
     * is answered with an empty result and no request, which is the same answer the contract gives.
     */
    suspend fun search(): ChatThreadUiState {
        val query = state.search.trimmed
        if (query.length < 2) {
            state = state.copy(search = state.search.copy(hits = emptyList(), loading = false, error = null))
            return state
        }
        state = state.copy(search = state.search.copy(loading = true, error = null))
        state = when (val result = api.search(conversationId, query)) {
            is DataResult.Success -> state.copy(
                search = state.search.copy(
                    loading = false,
                    hits = result.value.items.map { ChatFormat.searchHit(it, myUserId, query, zone) },
                ),
            )
            is DataResult.Failure -> state.copy(
                search = state.search.copy(loading = false, error = result.error),
            )
        }
        return state
    }

    /**
     * Deletes one of my own messages, for both sides.
     *
     * Only a message the server already stored can be deleted: a pending one has no id yet, and
     * someone else's is not mine to remove. The server keeps the row and marks it deleted, so the
     * other phone sees it gone rather than the conversation quietly disagreeing with itself.
     */
    suspend fun delete(messageId: String): ChatThreadUiState {
        val bubble = state.bubbles.firstOrNull { it.key == messageId } ?: return state
        if (!bubble.mine || bubble.clientId != null || bubble.deleted) return state
        return when (val result = api.deleteMessage(messageId)) {
            is DataResult.Success -> load()
            is DataResult.Failure -> fail(result.error)
        }
    }

    /**
     * Puts one emoji on a message, or takes this account's off when it is already there.
     *
     * One reaction per person per message: the server replaces a second one rather than stacking it,
     * so the screen reads the thread back instead of guessing what the row should say.
     */
    /**
     * Stars or unstars one message. A star is private, so nothing here redraws the other side: the
     * server answers for this account only, and the thread is reloaded so the row shows the state
     * the server kept rather than the state this screen hoped for.
     */
    suspend fun setStar(messageId: String, starred: Boolean): ChatThreadUiState {
        return when (val result = api.setStar(messageId, starred)) {
            is DataResult.Success -> load()
            is DataResult.Failure -> fail(result.error)
        }
    }

    /** Files a report about a message. A duplicate answer is success: the report exists either way. */
    suspend fun reportMessage(messageId: String, targetUserId: String, reason: String): ChatThreadUiState {
        return when (val result = api.report(targetUserId, "message", messageId, reason)) {
            is DataResult.Success -> state.copy(sendError = null)
            is DataResult.Failure -> fail(result.error)
        }
    }

    suspend fun react(messageId: String, emoji: String): ChatThreadUiState {
        val bubble = state.bubbles.firstOrNull { it.key == messageId } ?: return state
        val mine = bubble.reactions.firstOrNull { it.mine && it.emoji == emoji }
        val result = if (mine != null) api.clearReaction(messageId) else api.setReaction(messageId, emoji)
        return when (result) {
            is DataResult.Success -> load()
            is DataResult.Failure -> fail(result.error)
        }
    }

    private fun fail(error: DataError): ChatThreadUiState {
        state = state.copy(error = error)
        publish()
        return state
    }

    private fun publish() {
        val sentBubbles = sent.values
            .sortedByDescending { it.seq }
            .map { it.toBubble(myUserId, zone, peerReadSeq) }
        val pendingBubbles = pending.asReversed().map { it.toBubble(zone) }
        // A reply quotes a message this phone already holds: the server returns the id it answers,
        // not the text of it, so the quote is resolved here rather than fetched again.
        val byId = (sentBubbles + pendingBubbles).associateBy { it.key }
        val quoted = sentBubbles.map { bubble ->
            val parent = bubble.replyToMessageId?.let { byId[it] }
            if (parent == null) bubble else bubble.copy(
                quotedSender = if (parent.mine) ChatFormat.YOU else parent.senderName,
                quotedText = parent.body,
            )
        }
        state = state.copy(
            loading = false,
            bubbles = pendingBubbles + quoted,
            sending = pending.any { it.state == ChatBubbleState.Sending },
            hasOlder = nextCursor != null,
            peerReadSeq = peerReadSeq,
            peerTyping = typingUntil != 0L && clock() < typingUntil,
        )
    }

    /**
     * A message's mentions, ready for the bubble.
     *
     * A mention whose name the server did not keep falls back to the name this phone has for that
     * member, so a message sent by an older build - or by a future one that sends ids only - still
     * marks the right word. A mention nobody here can name is dropped from the marking rather than
     * marked in the wrong place.
     */
    private fun bubbleMentions(mentions: List<MessageMention>): List<BubbleMention> =
        mentions.mapNotNull { mention ->
            val name = mention.name.ifBlank {
                state.members.firstOrNull { it.userId == mention.userId }?.name.orEmpty()
            }
            if (name.isEmpty()) null else BubbleMention(name, mention.userId == myUserId)
        }

    private fun Message.toBubble(myUserId: String, zone: TimeZone, peerReadSeq: Long): ChatBubble {
        val mine = myUserId.isNotEmpty() && senderId == myUserId
        return ChatBubble(
            key = id,
            clientId = null,
            body = ChatFormat.bubbleText(type, body),
            deleted = deletedAt != null,
            mine = mine,
            senderName = senderName,
            senderDeleted = senderDeleted,
            timeLabel = ChatFormat.timeLabel(createdAt, zone),
            sentAtMillis = ChatFormat.millisOf(createdAt) ?: 0L,
            state = ChatBubbleState.Sent,
            kind = type,
            mediaUrl = media?.url,
            localBytes = null,
            durationMs = durationMs,
            // Only a message the server has stored has a seq to compare with a read position, and
            // only a receipt the other phone caused can say it was read.
            receipt = if (mine && peerReadSeq > 0 && seq <= peerReadSeq) BubbleReceipt.Read else BubbleReceipt.Sent,
            starred = starred,
            senderId = senderId,
            viewOnce = viewOnce,
            replyToMessageId = replyToMessageId,
            reactions = reactions,
            mentions = bubbleMentions(mentions),
            cardTitle = if (type == "card") ChatFormat.cardTitle(cardTitle, cardDesign) else null,
            systemLine = if (type == "system") ChatFormat.systemLine(system) else null,
            expiryLabel = ChatFormat.expiryLabel(expiresAt, clock(), zone),
        )
    }

    private fun Pending.toBubble(zone: TimeZone): ChatBubble = ChatBubble(
        key = clientId,
        clientId = clientId,
        body = body,
        deleted = false,
        mine = true,
        senderName = ChatFormat.YOU,
        senderDeleted = false,
        timeLabel = ChatFormat.timeLabelFromMillis(createdAtMillis, zone),
        sentAtMillis = createdAtMillis,
        state = state,
        kind = kind,
        mediaUrl = null,
        localBytes = localBytes,
        durationMs = durationMs,
        receipt = BubbleReceipt.Sent,
        replyToMessageId = replyToMessageId,
        mentions = bubbleMentions(mentions),
    )

    private fun isoNow(): String {
        val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        format.timeZone = TimeZone.getTimeZone("UTC")
        return format.format(Date(clock()))
    }

    companion object {
        /** How long "جارٍ الكتابة..." stays on screen after a typing event, with no repeat. */
        const val TYPING_WINDOW_MILLIS = 4_000L

        /** The video containers the picker can hand back on Android. */
        val VIDEO_SUFFIXES = listOf(".mp4", ".mov", ".3gp", ".webm", ".mkv", ".m4v")

        /**
         * How many pages of members the @ list reads.
         *
         * A picker is a convenience, not a roster: ten pages of the contract's page size is far
         * more than a group has, and it stops a loop rather than paging a group forever.
         */
        private const val MEMBER_PAGE_LIMIT = 10
    }
}
