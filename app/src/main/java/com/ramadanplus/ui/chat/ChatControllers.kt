package com.ramadanplus.ui.chat

import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.ChatApi
import com.ramadanplus.data.model.Conversation
import com.ramadanplus.data.model.Message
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

    suspend fun load(): ChatListUiState {
        state = when (val result = api.conversations()) {
            is DataResult.Success -> {
                val rows = result.value.items.map { ChatFormat.row(it, zone) }
                if (rows.isEmpty()) ChatListUiState.Empty else ChatListUiState.Ready(rows)
            }
            is DataResult.Failure -> ChatListUiState.Failed(result.error)
        }
        return state
    }
}

/**
 * One conversation's work: loading it, sending into it, and retrying a send that failed.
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
 */
class ChatThreadController(
    private val api: ChatApi,
    private val conversationId: String,
    private val myUserId: String,
    private val zone: TimeZone = TimeZone.getDefault(),
    private val newClientId: () -> String = { UUID.randomUUID().toString() },
    private val clock: () -> Long = { System.currentTimeMillis() },
) {

    /** A message this app is trying to send: it exists here until the server gives it an id. */
    private data class Pending(
        val clientId: String,
        val body: String,
        val createdAtMillis: Long,
        val state: ChatBubbleState,
    )

    private var conversation: Conversation? = null
    private val sent = LinkedHashMap<String, Message>()
    private val pending = mutableListOf<Pending>()
    private var nextCursor: String? = null

    var state: ChatThreadUiState = ChatThreadUiState(conversationId = conversationId)
        private set

    /** Loads the newest page and the conversation's own header. */
    suspend fun load(): ChatThreadUiState {
        state = state.copy(loading = true, error = null, sendError = null)

        when (val page = api.messages(conversationId)) {
            is DataResult.Failure -> return fail(page.error)
            is DataResult.Success -> {
                sent.clear()
                page.value.items.forEach { sent[it.id] = it }
                nextCursor = page.value.nextCursor
            }
        }
        when (val header = api.conversation(conversationId)) {
            is DataResult.Failure -> return fail(header.error)
            is DataResult.Success -> conversation = header.value
        }
        state = state.copy(title = conversation?.let { ChatFormat.title(it) }.orEmpty())

        // Opening a conversation is reading it, so the read position moves to the newest message we
        // were shown. The position is the server's: the app never keeps a count of its own. A
        // failure here is not shown, because it changes nothing on this screen - the unread count
        // simply stays where the server has it.
        val newest = sent.values.maxOfOrNull { it.seq } ?: 0L
        if (newest > (conversation?.myLastReadSeq ?: 0L)) {
            api.markRead(conversationId, newest)
        }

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
                page.value.items.forEach { sent[it.id] = it }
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

    /** The composer's text. Kept across a failed send so the words are not lost. */
    fun updateDraft(text: String): ChatThreadUiState {
        state = state.copy(draft = text, sendError = null)
        return state
    }

    /**
     * Sends what is in the composer.
     *
     * A whitespace-only body is sent rather than filtered here: the contract refuses it, and a
     * client that silently drops it teaches the person nothing about why nothing happened.
     */
    suspend fun send(): ChatThreadUiState {
        val body = state.draft
        if (body.isEmpty() || state.sending) return state
        return dispatch(clientId = newClientId(), body = body)
    }

    /** Sends a failed bubble again, with the client id it was first given. */
    suspend fun retry(clientId: String): ChatThreadUiState {
        val failed = pending.firstOrNull { it.clientId == clientId } ?: return state
        if (failed.state == ChatBubbleState.Sending) return state
        return dispatch(clientId = clientId, body = failed.body)
    }

    private suspend fun dispatch(clientId: String, body: String): ChatThreadUiState {
        val index = pending.indexOfFirst { it.clientId == clientId }
        if (index >= 0) {
            pending[index] = pending[index].copy(state = ChatBubbleState.Sending)
        } else {
            pending += Pending(clientId, body, clock(), ChatBubbleState.Sending)
        }
        state = state.copy(draft = "", sendError = null)
        publish()

        when (val result = api.send(conversationId, clientId, body)) {
            is DataResult.Success -> {
                pending.removeAll { it.clientId == clientId }
                sent[result.value.id] = result.value
                state = state.copy(sendError = null)
            }
            is DataResult.Failure -> {
                if (result.error is DataError.Validation) {
                    // Never sent, so no bubble may stay behind: it would claim the message exists.
                    pending.removeAll { it.clientId == clientId }
                    state = state.copy(draft = body, sendError = ChatFormat.sendErrorLabel(result.error))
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

    private fun fail(error: DataError): ChatThreadUiState {
        state = state.copy(error = error)
        publish()
        return state
    }

    private fun publish() {
        val sentBubbles = sent.values
            .sortedByDescending { it.seq }
            .map { it.toBubble(myUserId, zone) }
        val pendingBubbles = pending.asReversed().map { it.toBubble(zone) }
        state = state.copy(
            loading = false,
            bubbles = pendingBubbles + sentBubbles,
            sending = pending.any { it.state == ChatBubbleState.Sending },
            hasOlder = nextCursor != null,
        )
    }

    private fun Message.toBubble(myUserId: String, zone: TimeZone): ChatBubble = ChatBubble(
        key = id,
        clientId = null,
        body = body.orEmpty(),
        deleted = deletedAt != null,
        mine = myUserId.isNotEmpty() && senderId == myUserId,
        senderName = senderName,
        senderDeleted = senderDeleted,
        timeLabel = ChatFormat.timeLabel(createdAt, zone),
        state = ChatBubbleState.Sent,
    )

    private fun Pending.toBubble(zone: TimeZone): ChatBubble = ChatBubble(
        key = clientId,
        clientId = clientId,
        body = body,
        deleted = false,
        mine = true,
        senderName = ChatFormat.YOU,
        senderDeleted = false,
        timeLabel = ChatFormat.timeLabelFromMillis(createdAtMillis, zone),
        state = state,
    )
}
