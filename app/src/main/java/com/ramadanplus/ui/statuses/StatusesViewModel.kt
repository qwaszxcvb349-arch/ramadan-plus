package com.ramadanplus.ui.statuses

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.MediaApi
import com.ramadanplus.data.api.ServerStatus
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
) {
    val myTray: StatusAuthor? get() = trays.firstOrNull { it.user.id == myUserId }
    val watchingNow: ServerStatus? get() = watchingStatuses.getOrNull(index)
    val others: List<StatusAuthor> get() = trays.filterNot { it.user.id == myUserId }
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
            is DataError.Validation -> "السيرفر رفض الحالة: ${error.reason}"
            is DataError.Unauthorized, is DataError.TokenExpired -> "محتاج تسجّل دخول تاني."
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
        ) = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                StatusesViewModel(statuses, media, myUserIdProvider) as T
        }
    }
}
