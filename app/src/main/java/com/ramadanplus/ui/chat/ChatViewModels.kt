package com.ramadanplus.ui.chat

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.AccountsApi
import com.ramadanplus.data.api.ChatApi
import com.ramadanplus.data.api.GroupsApi
import com.ramadanplus.data.api.MediaApi
import com.ramadanplus.data.chat.ChatEvent
import com.ramadanplus.ui.nav.AppDeps
import kotlinx.coroutines.delay
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Holds the conversation list across a configuration change and loads it off the main thread.
 *
 * The work itself is in [ChatListController], which has no Android in it and is where the tests
 * point; this class owns the coroutine scope and the flow the screen collects.
 */
class ChatListViewModel(
    private val controller: ChatListController,
    private val searcher: ChatAllSearchController,
    private val accounts: AccountsApi,
) : ViewModel() {

    private val _state = MutableStateFlow(controller.state)
    val state: StateFlow<ChatListUiState> = _state.asStateFlow()

    /**
     * A group changed on another phone, so the conversation row that carries its name is stale.
     *
     * The list is read again rather than patched: the row's title, its members and whether this
     * account is still in the group all come from the same call.
     */
    private val realtime: (ChatEvent) -> Unit = { event ->
        when (event) {
            // A message, a deletion or a read arrives for a row this list is already drawing: the
            // row is patched rather than the list reloaded, so nothing flickers and nothing is lost.
            is ChatEvent.NewMessage,
            is ChatEvent.MessageDeleted,
            is ChatEvent.ReadReceipt,
            -> viewModelScope.launch { _state.value = controller.onEvent(event) }
            is ChatEvent.GroupUpdate -> refresh()
            else -> Unit
        }
    }

    init {
        ChatRealtimeHub.addListener(realtime)
        refresh()
    }

    override fun onCleared() {
        ChatRealtimeHub.removeListener(realtime)
        super.onCleared()
    }

    fun refresh() {
        viewModelScope.launch { _state.value = controller.load() }
    }

    /**
     * The search box on the list, which searches every conversation rather than the one that
     * happens to be open. The signed-in id is read here because the hits label the person's own
     * messages "أنت" rather than with their name.
     */
    private val _search = MutableStateFlow<ChatAllSearchUiState>(ChatAllSearchUiState.Idle)
    val search: StateFlow<ChatAllSearchUiState> = _search.asStateFlow()

    /** The search in flight, so a new keystroke cancels the one it replaced. */
    private var searchJob: Job? = null

    /**
     * Searches every conversation for what has been typed so far.
     *
     * The box calls this on every keystroke, and the search is twenty round trips: without the
     * cancel, the answer to "خ" can land after the answer to "ختمة" and replace it, which shows
     * results for a query the person has already finished typing. The loading state goes up before
     * the first call so a slow connection reads as working rather than as frozen.
     */
    fun searchAll(query: String) {
        val trimmed = query.trim()
        searchJob?.cancel()
        if (trimmed.length < ChatSearchAll.MIN_QUERY) {
            _search.value = ChatAllSearchUiState.TooShort
            return
        }
        searchJob = viewModelScope.launch {
            _search.value = ChatAllSearchUiState.Loading
            val myUserId = (accounts.me() as? DataResult.Success)?.value?.user?.id.orEmpty()
            val answer = searcher.search(trimmed, myUserId)
            // A cancelled search may still come back with an answer; it must not replace a newer one.
            if (isActive) _search.value = answer
        }
    }

    /** The next page of the same search, appended under the conversations already shown. */
    fun searchMore() {
        val current = _search.value as? ChatAllSearchUiState.Ready ?: return
        searchJob?.cancel()
        // No Loading here: the person is reading the page they have, and blanking it to load more
        // of the same search is the flicker this screen avoids everywhere else.
        searchJob = viewModelScope.launch {
            val myUserId = (accounts.me() as? DataResult.Success)?.value?.user?.id.orEmpty()
            val answer = searcher.more(current, myUserId)
            if (isActive) _search.value = answer
        }
    }

    fun clearSearch() {
        searchJob?.cancel()
        _search.value = ChatAllSearchUiState.Idle
    }

    /**
     * The archived conversations, read when the person opens that section.
     *
     * Null means the section is closed. When it is open it holds the same sealed state the list
     * does, so an unreadable archive is drawn as a failure rather than as an empty one.
     */
    private val _archived = MutableStateFlow<ChatListUiState?>(null)
    val archived: StateFlow<ChatListUiState?> = _archived.asStateFlow()

    fun toggleArchived() {
        if (_archived.value != null) {
            _archived.value = null
            return
        }
        viewModelScope.launch { _archived.value = controller.loadArchived() }
    }

    /** Re-reads the archived section after an action that can move a row in or out of it. */
    private suspend fun refreshArchivedIfOpen() {
        if (_archived.value != null) _archived.value = controller.loadArchived()
    }

    fun setSettings(conversationId: String, muted: Boolean? = null, archived: Boolean? = null, pinned: Boolean? = null) {
        viewModelScope.launch {
            _state.value = controller.setSettings(conversationId, muted, archived, pinned)
            refreshArchivedIfOpen()
        }
    }

    fun markUnread(conversationId: String) {
        viewModelScope.launch {
            _state.value = controller.markUnread(conversationId)
            refreshArchivedIfOpen()
        }
    }

    fun delete(conversationId: String) {
        viewModelScope.launch {
            _state.value = controller.delete(conversationId)
            refreshArchivedIfOpen()
        }
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val data = AppDeps.data(context)
            return ChatListViewModel(
                controller = ChatListController(data.chat),
                searcher = ChatAllSearchController(data.chat),
                accounts = data.accounts,
            ) as T
        }
    }
}

/**
 * Holds one conversation: its messages, the composer, media, the realtime stream and the search.
 *
 * The signed-in user's id is read from the session before the thread is built, because the id is
 * what decides which bubbles are the reader's own. If it cannot be read, the screen says so rather
 * than drawing the person's own words on the other side.
 *
 * While this view model is alive it is the screen the notification path knows about: a message in
 * the conversation being read does not buzz, because it is already on screen.
 */
/** One place a message can be forwarded to. */
data class ForwardTarget(val conversationId: String, val title: String)

class ChatThreadViewModel(
    private val chat: ChatApi,
    private val accounts: AccountsApi,
    private val media: MediaApi,
    private val conversationId: String,
    private val groups: GroupsApi? = null,
    private val recorder: VoiceNoteRecorder? = null,
    private val player: VoiceNotePlayer? = null,
) : ViewModel() {

    private val _state = MutableStateFlow(ChatThreadUiState(conversationId = conversationId))
    val state: StateFlow<ChatThreadUiState> = _state.asStateFlow()

    private val _recording = MutableStateFlow(false)
    val recording: StateFlow<Boolean> = _recording.asStateFlow()

    private val _playingKey = MutableStateFlow<String?>(null)
    val playingKey: StateFlow<String?> = _playingKey.asStateFlow()

    private var controller: ChatThreadController? = null

    private val realtime: (ChatEvent) -> Unit = { event ->
        controller?.let { active ->
            _state.value = active.onEvent(event)
            when (event) {
                is ChatEvent.NewMessage -> viewModelScope.launch {
                    active.markDelivered()
                    active.markReadUpToNewest()
                }
                is ChatEvent.Typing -> expireTypingLater()
                is ChatEvent.Pins -> viewModelScope.launch {
                    if (active.pinsNeedRefresh) _state.value = active.refreshPinsFromServer()
                }
                else -> Unit
            }
        }
    }

    init {
        MessageNotifier.openConversationId = conversationId
        ChatRealtimeHub.addListener(realtime)
        reload()
    }

    fun reload() {
        viewModelScope.launch {
            val me = accounts.me()
            when (me) {
                is DataResult.Failure -> _state.value = ChatThreadUiState(
                    conversationId = conversationId,
                    loading = false,
                    error = me.error,
                )
                is DataResult.Success -> {
                    val ready = controller
                        ?: ChatThreadController(
                            api = chat,
                            conversationId = conversationId,
                            myUserId = me.value.user.id,
                            media = media,
                            groups = groups,
                        ).also { controller = it }
                    _state.value = ready.load()
                }
            }
        }
    }

    fun onDraftChange(text: String) {
        _state.value = controller?.updateDraft(text) ?: _state.value
    }

    /** Picks a member from the @ list: their name into the text, their id onto the message. */
    fun pickMention(userId: String) {
        _state.value = controller?.pickMention(userId) ?: _state.value
    }

    /**
     * Where a forward can go: every conversation except this one.
     *
     * Read fresh when the person asks, because a conversation created a minute ago should be in the
     * list and a cached one would not be.
     */
    private val _forwardTargets = MutableStateFlow<List<ForwardTarget>?>(null)
    val forwardTargets: StateFlow<List<ForwardTarget>?> = _forwardTargets.asStateFlow()

    fun loadForwardTargets() {
        viewModelScope.launch {
            _forwardTargets.value = when (val result = chat.conversations()) {
                is DataResult.Success -> result.value.items
                    .filter { it.id != conversationId }
                    .map { conversation ->
                        ForwardTarget(
                            conversationId = conversation.id,
                            title = conversation.peer?.displayName
                                ?: conversation.groupName
                                ?: "محادثة",
                        )
                    }
                is DataResult.Failure -> emptyList()
            }
        }
    }

    fun cancelForward() {
        _forwardTargets.value = null
    }

    /** Sends a message's text into another conversation, as a forward. */
    fun forward(body: String, targetConversationId: String) {
        viewModelScope.launch {
            chat.send(targetConversationId, java.util.UUID.randomUUID().toString(), body)
            _forwardTargets.value = null
        }
    }

    /** Puts an emoji on a message, or takes mine off when it is already there. */
    fun react(messageId: String, emoji: String) {
        val active = controller ?: return
        viewModelScope.launch { _state.value = active.react(messageId, emoji) }
    }

    /** Stars a message, or takes the star off. Private to this account. */
    fun setStar(messageId: String, starred: Boolean) {
        val active = controller ?: return
        viewModelScope.launch { _state.value = active.setStar(messageId, starred) }
    }

    /** Reports someone else's message. The reason is one of the server's own codes. */
    fun reportMessage(messageId: String, targetUserId: String, reason: String) {
        val active = controller ?: return
        viewModelScope.launch { _state.value = active.reportMessage(messageId, targetUserId, reason) }
    }

    /** Pins a message to the conversation's banner, or takes the pin down. */
    fun pin(messageId: String) {
        val active = controller ?: return
        viewModelScope.launch { _state.value = active.pin(messageId) }
    }

    fun unpin(messageId: String) {
        val active = controller ?: return
        viewModelScope.launch { _state.value = active.unpin(messageId) }
    }

    /** Deletes one of my own messages from the thread, for both sides. */
    fun delete(messageId: String) {
        val active = controller ?: return
        viewModelScope.launch { _state.value = active.delete(messageId) }
    }

    fun send() {
        val active = controller ?: return
        if (!_state.value.canSend) return
        viewModelScope.launch { _state.value = active.send() }
    }

    /** Sends the draft as a reply to one message, which the server stores by id. */
    fun sendReply(messageId: String) {
        val active = controller ?: return
        if (!_state.value.canSend) return
        viewModelScope.launch { _state.value = active.send(replyToMessageId = messageId) }
    }

    fun retry(clientId: String) {
        val active = controller ?: return
        viewModelScope.launch { _state.value = active.retry(clientId) }
    }

    fun loadOlder() {
        val active = controller ?: return
        viewModelScope.launch { _state.value = active.loadOlder() }
    }

    /** The bytes of a picture or a recording, read with the session's own header. */
    suspend fun loadMedia(url: String): DataResult<ByteArray> = media.download(url)

    fun sendImage(bytes: ByteArray, fileName: String, viewOnce: Boolean = false) {
        val active = controller ?: return
        viewModelScope.launch { _state.value = active.sendImage(bytes, fileName, viewOnce) }
    }

    /** Sends one of the app's own bundled stickers. */
    fun sendSticker(context: Context, sticker: String) {
        val active = controller ?: return
        val bytes = runCatching {
            context.assets.open(StickerCatalogue.assetPath(sticker)).use { it.readBytes() }
        }.getOrNull() ?: return
        viewModelScope.launch {
            _state.value = active.sendSticker(bytes, StickerCatalogue.fileName(sticker))
        }
    }

    /** Starts or stops the microphone. Nothing is sent until a recording is stopped. */
    fun toggleRecording() {
        val active = controller ?: return
        val recorder = recorder ?: return
        if (recorder.isRecording) {
            val recorded = recorder.stop()
            _recording.value = false
            if (recorded != null) {
                viewModelScope.launch { _state.value = active.sendVoice(recorded.bytes, recorded.durationMs) }
            }
            return
        }
        _recording.value = recorder.start()
    }

    /** §1.4's speed pill's value. One note plays at a time, so one speed is enough. */
    private val _voiceSpeed = androidx.compose.runtime.mutableStateOf(1f)
    val voiceSpeed: Float get() = _voiceSpeed.value

    /** The next of §1.4's three speeds, applied to the note being heard. */
    fun cycleVoiceSpeed() {
        val next = com.ramadanplus.ui.chat.VoicePlayback.next(_voiceSpeed.value)
        _voiceSpeed.value = next
        player?.setSpeed(next)
    }

    /** Where the note being heard has reached, for the row's played bars. */
    fun voiceProgress(): Float = player?.progress() ?: 0f

    /** Plays a voice note, or stops the one already playing. */
    fun playVoice(bubble: ChatBubble) {
        val player = player ?: return
        if (player.playingKey == bubble.key) {
            player.stop()
            _playingKey.value = null
            return
        }
        val local = bubble.localBytes
        if (local != null) {
            if (player.play(bubble.key, local) { _playingKey.value = null }) {
                player.setSpeed(_voiceSpeed.value)
                _playingKey.value = bubble.key
            }
            return
        }
        val url = bubble.mediaUrl ?: return
        viewModelScope.launch {
            val bytes = media.download(url)
            if (bytes is DataResult.Success) {
                if (player.play(bubble.key, bytes.value) { _playingKey.value = null }) {
                    player.setSpeed(_voiceSpeed.value)
                    _playingKey.value = bubble.key
                }
            }
        }
    }

    fun openSearch() {
        _state.value = controller?.openSearch() ?: _state.value
    }

    fun closeSearch() {
        _state.value = controller?.closeSearch() ?: _state.value
    }

    fun onSearchQueryChange(text: String) {
        _state.value = controller?.updateSearchQuery(text) ?: _state.value
    }

    fun submitSearch() {
        val active = controller ?: return
        viewModelScope.launch { _state.value = active.search() }
    }

    private fun expireTypingLater() {
        viewModelScope.launch {
            delay(ChatThreadController.TYPING_WINDOW_MILLIS + 100)
            val active = controller ?: return@launch
            _state.value = active.expireTyping()
        }
    }

    override fun onCleared() {
        ChatRealtimeHub.removeListener(realtime)
        if (MessageNotifier.openConversationId == conversationId) MessageNotifier.openConversationId = null
        recorder?.cancel()
        player?.stop()
        super.onCleared()
    }

    class Factory(
        private val context: Context,
        private val conversationId: String,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val data = AppDeps.data(context)
            return ChatThreadViewModel(
                chat = data.chat,
                accounts = data.accounts,
                media = AppDeps.media(context),
                conversationId = conversationId,
                groups = data.groups,
                recorder = VoiceNoteRecorder(context),
                player = VoiceNotePlayer(context),
            ) as T
        }
    }
}
