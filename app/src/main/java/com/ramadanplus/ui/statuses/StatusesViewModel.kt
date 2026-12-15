package com.ramadanplus.ui.statuses

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.MediaApi
import com.ramadanplus.data.api.ServerStatus
import com.ramadanplus.data.api.StatusViewer
import com.ramadanplus.data.api.StatusApi
import com.ramadanplus.data.api.StatusAuthor
import com.ramadanplus.data.media.MediaQuota
import com.ramadanplus.data.media.MediaTypes
import com.ramadanplus.data.net.ServerMessages
import com.ramadanplus.ui.media.AvatarRules
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Everything the statuses screen draws, in one value. */
data class StatusesUiState(
    val loading: Boolean = true,
    val trays: List<StatusAuthor> = emptyList(),
    val myUserId: String? = null,
    val failed: String? = null,
    val busy: Boolean = false,
    val message: String? = null,
    val messageIsError: Boolean = false,
    /** The author whose statuses the viewer is showing, and where in them it is. */
    val watching: StatusAuthor? = null,
    val watchingStatuses: List<ServerStatus> = emptyList(),
    val index: Int = 0,
    /** My own statuses, newest first, for حالتي (§٢٤). */
    val mine: List<ServerStatus> = emptyList(),
    val myIndex: Int = 0,
    /** The account's `status_visibility`: `friends`, `nobody`, or null before it has been read. */
    val visibility: String? = null,
    /**
     * The ids behind `friends_except` and `only`. Empty for `friends` and `nobody`, because the
     * server keeps one list per account and clears it when either of those is set.
     */
    val visibilityList: List<String> = emptyList(),
    /**
     * Who saw the status the sheet is open on, newest view first, exactly as the server returned
     * them. Empty until [openViewers] has an answer, and never filled with anyone the server did
     * not name: a sheet that guessed a viewer would be a lie about a person.
     */
    val viewers: List<StatusViewer> = emptyList(),
    /** Which status the list belongs to, so a second status never inherits the first one's rows. */
    val viewersStatusId: String? = null,
    val viewersLoading: Boolean = false,
    val viewersFailed: String? = null,
    val viewersCursor: String? = null,
    val viewersMore: Boolean = false,
) {
    val myTray: StatusAuthor? get() = trays.firstOrNull { it.user.id == myUserId }
    val watchingNow: ServerStatus? get() = watchingStatuses.getOrNull(index)
    val others: List<StatusAuthor> get() = trays.filterNot { it.user.id == myUserId }
    val myNow: ServerStatus? get() = mine.getOrNull(myIndex)
}

/**
 * الحالات, wired to the server the way the backend published it.
 *
 * The server owns everything that decides what people see: the 24-hour window, expiry, the
 * 30-posts-an-hour limit, and who may look at whose statuses. The phone asks, draws, and marks what
 * it has opened as seen. There is no local copy of somebody else's status: a friend's status exists
 * here only because the server returned it.
 */
class StatusesViewModel(
    private val statuses: StatusApi,
    private val media: MediaApi,
    /**
     * Who I am, asked once. The feed marks nothing as mine - the server does not say which tray is
     * the caller's - so the screen needs this to draw "حالتك" apart from everybody else's circle.
     * It is a function rather than the accounts API so the view model stays testable without one.
     */
    private val myUserIdProvider: suspend () -> String?,
    /**
     * The account's status audience, read through the sync call. A function for the same reason as
     * [myUserIdProvider]: the view model stays testable without an accounts API.
     */
    private val visibilityProvider: suspend () -> String? = { null },
    /**
     * The ids behind `friends_except` and `only`, read with the mode.
     *
     * A mode whose list has not been read yet is drawn without its entries rather than with a guess:
     * the picker opens on what the server last confirmed, never on what the screen remembers.
     */
    private val visibilityListProvider: suspend () -> List<String> = { emptyList() },
    /**
     * `PATCH /me/settings` for the audience row, as the data layer exposes it.
     *
     * A function rather than the `SyncApi` itself so the view model keeps no dependency on the http
     * layer, and so a build without the write path leaves the row read-only instead of failing at
     * the call site. The values are the server's own (`friends`, `nobody`), never a translated label.
     */
    private val visibilityWriter: suspend (String, List<String>) -> DataResult<Unit> = { _, _ ->
        DataResult.Failure(DataError.NotConfigured("PATCH /me/settings"))
    },
) : ViewModel() {

    private val _state = MutableStateFlow(StatusesUiState())
    val state: StateFlow<StatusesUiState> = _state.asStateFlow()

    fun load() {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, failed = null)
            val me = _state.value.myUserId ?: runCatching { myUserIdProvider() }.getOrNull()
            when (val answer = statuses.feed()) {
                is DataResult.Success -> _state.value = _state.value.copy(
                    loading = false,
                    trays = answer.value,
                    myUserId = me,
                )
                is DataResult.Failure -> _state.value = _state.value.copy(
                    loading = false,
                    failed = sentenceFor(answer.error)
                        ?: "مش قادر أجيب الحالات دلوقتي. جرّب تاني.",
                )
            }
            // The composer shows the audience and lets it be changed from this screen too, so the
            // value is read here rather than only on my-status. A failed read leaves it null and the
            // composer says so with a «…» instead of guessing a value the server never sent.
            if (_state.value.visibility == null) {
                val visibility = runCatching { visibilityProvider() }.getOrNull()
                val list = runCatching { visibilityListProvider() }.getOrDefault(emptyList())
                if (visibility != null) {
                    _state.value = _state.value.copy(visibility = visibility, visibilityList = list)
                }
            }
        }
    }

    /**
     * حالتي: my own statuses, newest first, plus the account's audience.
     *
     * `GET /statuses/{my_user_id}` is the same endpoint a friend's page uses, so nothing here is a
     * private shape; it answers my statuses and the server's own `seen_count` for each of them.
     */
    fun loadMine() {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, failed = null)
            val me = _state.value.myUserId ?: runCatching { myUserIdProvider() }.getOrNull()
            if (me == null) {
                _state.value = _state.value.copy(
                    loading = false,
                    failed = "مش قادر أعرف حسابك دلوقتي. سجّل دخول وجرّب تاني.",
                )
                return@launch
            }
            when (val answer = statuses.author(me)) {
                is DataResult.Success -> {
                    val visibility = runCatching { visibilityProvider() }.getOrNull()
                    val list = runCatching { visibilityListProvider() }.getOrDefault(emptyList())
                    _state.value = _state.value.copy(
                        loading = false,
                        myUserId = me,
                        visibilityList = list,
                        mine = answer.value.reversed(),
                        myIndex = 0,
                        visibility = visibility,
                    )
                }
                is DataResult.Failure -> _state.value = _state.value.copy(
                    loading = false,
                    myUserId = me,
                    failed = sentenceFor(answer.error) ?: "مش قادر أجيب حالتك دلوقتي. جرّب تاني.",
                )
            }
        }
    }

    /**
     * Opens the seen-by sheet on one of my statuses and asks the server who saw it.
     *
     * Owner only: the route answers 404 for a status that is not mine or has expired, and the sheet
     * says that instead of drawing an empty list that would read as "nobody looked".
     */
    fun openViewers(statusId: String) {
        _state.value = _state.value.copy(
            viewersStatusId = statusId,
            viewers = emptyList(),
            viewersFailed = null,
            viewersCursor = null,
            viewersMore = false,
            viewersLoading = true,
        )
        viewModelScope.launch {
            when (val answer = statuses.viewers(statusId)) {
                is DataResult.Success -> _state.value = _state.value.copy(
                    viewers = answer.value.items,
                    viewersCursor = answer.value.nextCursor,
                    viewersMore = answer.value.nextCursor != null,
                    viewersLoading = false,
                )
                is DataResult.Failure -> _state.value = _state.value.copy(
                    viewersLoading = false,
                    viewersFailed = sentenceFor(answer.error)
                        ?: "مش قادر أجيب اللي شافوا دلوقتي. جرّب تاني.",
                )
            }
        }
    }

    /** The next page of the same list, appended: a view that arrives later belongs at the top. */
    fun loadMoreViewers() {
        val state = _state.value
        val statusId = state.viewersStatusId ?: return
        val cursor = state.viewersCursor ?: return
        if (state.viewersLoading) return
        _state.value = state.copy(viewersLoading = true)
        viewModelScope.launch {
            when (val answer = statuses.viewers(statusId, cursor = cursor)) {
                is DataResult.Success -> _state.value = _state.value.copy(
                    viewers = _state.value.viewers + answer.value.items,
                    viewersCursor = answer.value.nextCursor,
                    viewersMore = answer.value.nextCursor != null,
                    viewersLoading = false,
                )
                is DataResult.Failure -> _state.value = _state.value.copy(
                    viewersLoading = false,
                    // Paging stops on a failure. The sheet asks for the next page when the last rows
                    // come into view, so a list that keeps its cursor after a refusal would ask
                    // again on every frame - a loop against the server that the person never
                    // started and cannot stop.
                    viewersMore = false,
                    viewersFailed = sentenceFor(answer.error) ?: "مش قادر أكمل القايمة دلوقتي.",
                )
            }
        }
    }

    /** Closes the sheet and forgets its rows, so the next status starts clean. */
    fun closeViewers() {
        _state.value = _state.value.copy(
            viewers = emptyList(),
            viewersStatusId = null,
            viewersFailed = null,
            viewersCursor = null,
            viewersMore = false,
            viewersLoading = false,
        )
    }

    /**
     * Changes who may see my statuses: `friends` or `nobody`, the two values `PATCH /me/settings`
     * accepts. The screen only shows the new value once the server has taken it; a refusal leaves
     * the old one on screen with the server's own reason under it.
     */
    fun setVisibility(value: String, list: List<String> = emptyList()) {
        // The list is part of the change, not a second call: the server replaces it whole, so a mode
        // saved without its list would clear the list the previous mode left behind.
        if (value == _state.value.visibility && list == _state.value.visibilityList) return
        viewModelScope.launch {
            _state.value = _state.value.copy(busy = true, message = null)
            when (val answer = visibilityWriter(value, list)) {
                is DataResult.Success -> _state.value = _state.value.copy(
                    busy = false,
                    visibility = value,
                    visibilityList = list,
                    message = when (value) {
                        "nobody" -> "حالتك بقت لنفسك بس."
                        "only" -> "حالتك بقت للناس اللي اخترتهم بس."
                        "friends_except" -> "حالتك بقت لأصدقائك ما عدا اللي اخترتهم."
                        else -> "حالتك بقت لأصدقائك."
                    },
                    messageIsError = false,
                )
                is DataResult.Failure -> _state.value = _state.value.copy(
                    busy = false,
                    message = sentenceFor(answer.error) ?: "مش قادر أغيّر الجمهور دلوقتي.",
                    messageIsError = true,
                )
            }
        }
    }

    fun myNext() {
        val state = _state.value
        if (state.myIndex < state.mine.lastIndex) _state.value = state.copy(myIndex = state.myIndex + 1)
    }

    fun myPrevious() {
        val state = _state.value
        if (state.myIndex > 0) _state.value = state.copy(myIndex = state.myIndex - 1)
    }

    /** Deletes one of my statuses by id, from حالتي rather than from the viewer. */
    fun delete(statusId: String) {
        viewModelScope.launch {
            _state.value = _state.value.copy(busy = true)
            when (val answer = statuses.delete(statusId)) {
                is DataResult.Success -> {
                    _state.value = _state.value.copy(
                        busy = false,
                        message = "الحالة اتشالت.",
                        messageIsError = false,
                    )
                    loadMine()
                    load()
                }
                is DataResult.Failure -> _state.value = _state.value.copy(
                    busy = false,
                    message = sentenceFor(answer.error) ?: "مش قادر أشيل الحالة دلوقتي.",
                    messageIsError = true,
                )
            }
        }
    }

    /** Opens one author: their statuses, oldest first, and the first one marked seen. */
    fun open(author: StatusAuthor) {
        viewModelScope.launch {
            _state.value = _state.value.copy(busy = true, message = null)
            when (val answer = statuses.author(author.user.id)) {
                is DataResult.Success -> {
                    val list = answer.value
                    _state.value = _state.value.copy(
                        busy = false,
                        watching = author,
                        watchingStatuses = list,
                        index = 0,
                    )
                    val first = list.firstOrNull()
                    if (first != null) markSeen(first.id)
                }
                is DataResult.Failure -> _state.value = _state.value.copy(
                    busy = false,
                    message = sentenceFor(answer.error) ?: "مش قادر أفتح الحالة دي.",
                    messageIsError = true,
                )
            }
        }
    }

    fun next() {
        val state = _state.value
        if (state.index < state.watchingStatuses.lastIndex) {
            _state.value = state.copy(index = state.index + 1)
            val next = state.watchingStatuses.getOrNull(state.index + 1)
            if (next != null) viewModelScope.launch { markSeen(next.id) }
        } else {
            close()
        }
    }

    fun previous() {
        val state = _state.value
        if (state.index > 0) _state.value = state.copy(index = state.index - 1)
    }

    fun close() = run { _state.value = _state.value.copy(watching = null, watchingStatuses = emptyList(), index = 0) }

    fun postText(text: String) {
        val body = text.trim()
        if (body.isEmpty()) {
            _state.value = _state.value.copy(message = "اكتب حاجة الأول.", messageIsError = true)
            return
        }
        viewModelScope.launch {
            _state.value = _state.value.copy(busy = true, message = null)
            when (val answer = statuses.postText(body)) {
                is DataResult.Success -> {
                    _state.value = _state.value.copy(
                        busy = false,
                        message = "حالتك اتنشرت. هتفضل ٢٤ ساعة.",
                        messageIsError = false,
                    )
                    load()
                }
                is DataResult.Failure -> _state.value = _state.value.copy(
                    busy = false,
                    message = sentenceFor(answer.error) ?: "مش قادر أنشر الحالة دلوقتي.",
                    messageIsError = true,
                )
            }
        }
    }

    /** A picture status: upload with `purpose=status`, then post its media id. */
    fun postImage(bytes: ByteArray, declaredMime: String?) {
        AvatarRules.problem(bytes, declaredMime)?.let { problem ->
            _state.value = _state.value.copy(message = problem, messageIsError = true)
            return
        }
        viewModelScope.launch {
            _state.value = _state.value.copy(busy = true, message = null)
            val uploaded = when (
                val answer = media.upload(
                    kind = MediaTypes.IMAGE,
                    mimeType = MediaTypes.sniff(bytes) ?: "image/jpeg",
                    fileName = AvatarRules.fileNameFor(bytes),
                    bytes = bytes,
                    purpose = PURPOSE_STATUS,
                )
            ) {
                is DataResult.Success -> answer.value
                is DataResult.Failure -> {
                    _state.value = _state.value.copy(
                        busy = false,
                        message = sentenceFor(answer.error) ?: "مش قادر أرفع الصورة دلوقتي.",
                        messageIsError = true,
                    )
                    return@launch
                }
            }
            when (val posted = statuses.postImage(uploaded.id)) {
                is DataResult.Success -> {
                    _state.value = _state.value.copy(
                        busy = false,
                        message = "حالتك اتنشرت. هتفضل ٢٤ ساعة.",
                        messageIsError = false,
                    )
                    load()
                }
                is DataResult.Failure -> {
                    // The picture is uploaded but not posted: delete it so a refused status does
                    // not sit in the account's quota for a day.
                    media.delete(uploaded.id)
                    _state.value = _state.value.copy(
                        busy = false,
                        message = sentenceFor(posted.error) ?: "مش قادر أنشر الحالة دلوقتي.",
                        messageIsError = true,
                    )
                }
            }
        }
    }

    /** Deletes the status being watched. The picture goes with it, so the quota comes back. */
    fun deleteWatched() {
        val current = _state.value.watchingNow ?: return
        viewModelScope.launch {
            _state.value = _state.value.copy(busy = true)
            when (val answer = statuses.delete(current.id)) {
                is DataResult.Success -> {
                    _state.value = _state.value.copy(
                        busy = false,
                        watching = null,
                        watchingStatuses = emptyList(),
                        index = 0,
                        message = "الحالة اتشالت.",
                        messageIsError = false,
                    )
                    load()
                }
                is DataResult.Failure -> _state.value = _state.value.copy(
                    busy = false,
                    message = sentenceFor(answer.error) ?: "مش قادر أشيل الحالة دلوقتي.",
                    messageIsError = true,
                )
            }
        }
    }

    private suspend fun markSeen(statusId: String) {
        statuses.markSeen(statusId)
        // The ring is the server's unseen_count, so it is re-read rather than decremented here.
        (statuses.feed() as? DataResult.Success)?.let { answer ->
            _state.value = _state.value.copy(trays = answer.value)
        }
    }

    /**
     * The server's own refusal in words, when it wrote one worth showing.
     *
     * A rate limit and a full account are things a person can act on; "something went wrong" is not.
     */
    private fun sentenceFor(error: DataError): String? {
        MediaQuota.arabicFor(error)?.let { return it }
        ServerMessages.arabicFor(error)?.let { return it }
        return when (error) {
            is DataError.RateLimited -> "نشرت حالات كتير في وقت قصير. جرّب بعد شوية."
            // §34: the reason is a wire code and stays Latin; isolating it keeps the Arabic
            // sentence around it from reordering.
            is DataError.Validation -> "السيرفر رفض الحالة: \u2066" + error.reason + "\u2069"
            is DataError.Unauthorized, is DataError.TokenExpired -> "لسه مفيش حساب على الموبايل ده. اعمل حساب برقمك وهتفتح المحادثات."
            is DataError.NotFound -> "الحالة دي مش موجودة خلاص."
            else -> null
        }
    }

    companion object {
        const val PURPOSE_STATUS = "status"

        fun factory(
            statuses: StatusApi,
            media: MediaApi,
            myUserIdProvider: suspend () -> String?,
            visibilityProvider: suspend () -> String? = { null },
            visibilityListProvider: suspend () -> List<String> = { emptyList() },
            visibilityWriter: suspend (String, List<String>) -> DataResult<Unit> = { _, _ ->
                DataResult.Failure(DataError.NotConfigured("PATCH /me/settings"))
            },
        ) = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                StatusesViewModel(
                    statuses,
                    media,
                    myUserIdProvider,
                    visibilityProvider,
                    visibilityListProvider,
                    visibilityWriter,
                ) as T
        }
    }
}
