package com.ramadanplus.ui.chat.list

import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.ChatApi
import java.util.TimeZone
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * What the chat list shows.
 *
 * [Ready] and [Empty] both mean "the list loaded"; they differ so the empty state can say why it is
 * empty (a filter with no server support reads differently from a new account). [Failed] is only
 * for a load that never produced rows: once the list has been seen, a refresh that fails keeps the
 * rows on screen with [Ready.offline] set, because throwing away a readable list is worse than
 * showing it a minute old.
 */
sealed interface ChatListUiState {

    data object Loading : ChatListUiState

    data class Ready(
        val rows: List<ChatRow>,
        val counts: ChatListCounts,
        val filter: ChatFilter,
        val offline: Boolean = false,
        val notice: String? = null,
    ) : ChatListUiState

    data class Empty(
        val filter: ChatFilter,
        val reason: String,
        val counts: ChatListCounts,
        val offline: Boolean = false,
        val notice: String? = null,
    ) : ChatListUiState

    data class Failed(val message: String, val canRetry: Boolean = true) : ChatListUiState
}

/**
 * The chat list's logic, held apart from Compose so every state can be tested without a device.
 *
 * It owns three things the screen must not own: which filter is selected (and that it survives a
 * restart), what the counts are, and what a swipe is allowed to do. A swipe with no endpoint is
 * refused here with a sentence, so no caller can turn it into an optimistic lie.
 */
class ChatListController(
    private val chat: ChatApi,
    private val filters: ChatFilterStore,
    private val scope: CoroutineScope,
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val zone: TimeZone = TimeZone.getDefault(),
) {

    private val _state = MutableStateFlow<ChatListUiState>(ChatListUiState.Loading)
    val state: StateFlow<ChatListUiState> = _state.asStateFlow()

    /** The unfiltered rows, as the server last sent them. The filter is applied on top. */
    private var allRows: List<ChatRow> = emptyList()

    private var loadedOnce = false

    /** The filter the list is on. Read from the store so a restart lands where the user left. */
    var filter: ChatFilter = filters.read()
        private set

    /** Loads the list. Safe to call again: it is the retry path and the pull-to-refresh path. */
    fun refresh() {
        if (!loadedOnce) _state.value = ChatListUiState.Loading
        scope.launch {
            when (val result = chat.conversations()) {
                is DataResult.Success -> {
                    allRows = ChatRowMapper.rows(result.value.items, clock(), zone)
                    loadedOnce = true
                    emit()
                }

                is DataResult.Failure -> {
                    if (loadedOnce) {
                        emit(offline = true, notice = offlineNotice(result.error))
                    } else {
                        _state.value = ChatListUiState.Failed(
                            message = failureMessage(result.error),
                            canRetry = true,
                        )
                    }
                }
            }
        }
    }

    /** Switches the tab. Written to the store immediately so a kill does not lose it. */
    fun selectFilter(next: ChatFilter) {
        if (next == filter) return
        filter = next
        filters.write(next)
        emit()
    }

    /**
     * Runs a swipe action on one row.
     *
     * Only [ChatAction.MarkRead] has an endpoint today. Everything else answers with its reason and
     * changes nothing - not the row, not the counts - so the list never shows a change the server
     * did not make.
     */
    fun perform(action: ChatAction, row: ChatRow) {
        val reason = action.unavailableReasonAr
        if (!action.wired || reason != null) {
            emit(notice = reason ?: "الإجراء ده لسه مش متاح.")
            return
        }
        when (action) {
            ChatAction.MarkRead -> markRead(row)
            else -> emit(notice = "الإجراء ده لسه مش متاح.")
        }
    }

    /**
     * Marks a conversation read on the server, then clears the badge locally.
     *
     * The badge is not cleared first: the app does not count unread messages itself, so a local
     * clear that the server refused would be a number the user cannot trust.
     */
    fun markRead(row: ChatRow) {
        if (row.unread == 0) {
            emit(notice = "المحادثة مقروءة بالفعل.")
            return
        }
        scope.launch {
            when (val result = chat.markRead(row.id, row.lastSeq)) {
                is DataResult.Success -> {
                    allRows = allRows.map { if (it.id == row.id) it.copy(unread = 0) else it }
                    emit(notice = null)
                }

                is DataResult.Failure -> emit(notice = failureMessage(result.error))
            }
        }
    }

    /** Dismisses the one-line notice under the filter row. */
    fun clearNotice() = emit(notice = null)

    private fun emit(offline: Boolean = false, notice: String? = null) {
        val counts = ChatListRules.counts(allRows)
        val visible = ChatListRules.filter(allRows, filter)
        _state.value = if (visible.isEmpty()) {
            ChatListUiState.Empty(
                filter = filter,
                reason = ChatListRules.emptyReason(filter),
                counts = counts,
                offline = offline,
                notice = notice,
            )
        } else {
            ChatListUiState.Ready(
                rows = visible,
                counts = counts,
                filter = filter,
                offline = offline,
                notice = notice,
            )
        }
    }

    private fun failureMessage(error: DataError): String = when (error) {
        is DataError.Transport -> "مفيش اتصال بالإنترنت. المحادثات هتظهر أول ما الشبكة ترجع."
        is DataError.Unauthorized, is DataError.TokenExpired -> "الجلسة انتهت. سجّل الدخول تاني."
        is DataError.NotConfigured -> "الخادم مش متظبط في النسخة دي، فمفيش محادثات تتقري."
        is DataError.RateLimited -> "طلبات كتير في وقت قصير. استنى ${ChatListFormat.digits(error.retryAfterSeconds.toString())} ثانية وجرب تاني."
        else -> error.message.ifBlank { "حصلت مشكلة وإحنا بنجيب المحادثات." }
    }

    private fun offlineNotice(error: DataError): String = when (error) {
        is DataError.Transport -> "الشبكة واقعة، ودي آخر نسخة من المحادثات."
        else -> "مش قادرين نحدّث المحادثات دلوقتي، ودي آخر نسخة معانا."
    }
}
