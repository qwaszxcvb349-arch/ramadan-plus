package com.ramadanplus.ui.calls

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.calls.CallLinkState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Everything the call screens draw, in one value. */
data class CallsUiState(
    val loadingHistory: Boolean = true,
    val history: List<CallInfo> = emptyList(),
    val historyFailed: String? = null,
    /** §٢٥ C1: the segmented control, الكل or الفائتة. */
    val missedOnly: Boolean = false,
    val message: String? = null,
    val messageIsError: Boolean = false,
    /** The call the call screen is showing, exactly as the server last described it. */
    val active: CallInfo? = null,
    val elapsedSeconds: Long = 0,
    val details: CallInfo? = null,
    val detailsLoading: Boolean = false,
    val detailsFailed: String? = null,
    /**
     * Whether the ringing channel is up. Null means nothing reported yet, which is different from
     * down: a build with no socket says nothing rather than claiming calls cannot ring.
     */
    val socketOpen: Boolean? = null,
    /** The last SDP/ICE frame for the call on screen. Stored so the media half can consume it. */
    val lastSignal: CallEvent.Signalled? = null,
) {
    /** §٢٥ C3: the rows under the current segment. */
    val shown: List<CallInfo>
        get() = if (missedOnly) history.filter { it.directionWord == CallDirection.Missed } else history

    val missedCount: Int get() = history.count { it.directionWord == CallDirection.Missed }

    val inCall: Boolean get() = active != null
}

/**
 * The calls tab, the in-call screen and the details screen, wired to a [CallsGateway].
 *
 * The rule this class keeps: nothing here is optimistic. A call exists only after `POST /calls`
 * answered with a Call, it is answered only when the server says `answered`, it ends with the
 * server's own `end_reason`, and it is missed only when the server flips it to `missed` at 45s. The
 * timer counts from the server's `answered_at`, so a call that never connected has no timer to show.
 *
 * Events arrive from the socket through [CallsGateway.events]; nothing here polls a call's state.
 * [refreshActive] exists for one case the contract asks for: the ringing screen reads the call once
 * on open, because the socket can deliver the ring and then drop.
 */
class CallsViewModel(
    private val gateway: CallsGateway,
    /**
     * Resolves a person to the direct conversation a call is rung on.
     *
     * `POST /calls` names a conversation and the server resolves the other participant, so a person
     * with no conversation cannot be rung. The screen supplies this from the chat client.
     */
    private val conversationFor: suspend (userId: String) -> DataResult<String> = {
        DataResult.Failure(DataError.NotConfigured("GET /conversations/direct"))
    },
    /** The signed-in user's id, so a call with myself is refused before it leaves the phone. */
    private val myUserIdProvider: suspend () -> String? = { null },
) : ViewModel() {

    private val _state = MutableStateFlow(CallsUiState())
    val state: StateFlow<CallsUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            gateway.events().collect { event -> apply(event) }
        }
        // The socket's own state, so a screen can say when a call cannot arrive. A gateway with no
        // socket reports nothing, and nothing is left as null rather than turned into a warning.
        viewModelScope.launch {
            gateway.link().collect { link ->
                _state.value = _state.value.copy(socketOpen = link == CallLinkState.Open)
            }
        }
    }

    /** Starts the socket again: back from the background, or after a network came back. */
    fun resumeRealtime() {
        gateway.resume()
    }

    fun loadHistory() {
        viewModelScope.launch {
            _state.value = _state.value.copy(loadingHistory = true, historyFailed = null)
            when (val answer = gateway.history()) {
                is DataResult.Success -> _state.value = _state.value.copy(
                    loadingHistory = false,
                    history = answer.value.items,
                )
                is DataResult.Failure -> _state.value = _state.value.copy(
                    loadingHistory = false,
                    historyFailed = sentenceFor(answer.error),
                )
            }
        }
    }

    fun setMissedOnly(missedOnly: Boolean) {
        _state.value = _state.value.copy(missedOnly = missedOnly)
    }

    /** §٣٥: tap a person, ring their conversation. */
    fun callPerson(userId: String, name: String, video: Boolean) {
        viewModelScope.launch {
            val me = runCatching { myUserIdProvider() }.getOrNull()
            if (me != null && me == userId) {
                _state.value = _state.value.copy(message = "مش هتقدر تتصل بنفسك.", messageIsError = true)
                return@launch
            }
            _state.value = _state.value.copy(message = null)
            when (val conversation = conversationFor(userId)) {
                is DataResult.Success -> ring(conversation.value, video)
                is DataResult.Failure -> _state.value = _state.value.copy(
                    message = sentenceFor(conversation.error),
                    messageIsError = true,
                )
            }
        }
    }

    /** §٣٥ S1's «التالي»: rings a conversation that has more than two people. The server answers 422. */
    fun callConversation(conversationId: String, video: Boolean) {
        viewModelScope.launch {
            _state.value = _state.value.copy(message = null)
            ring(conversationId, video)
        }
    }

    private suspend fun ring(conversationId: String, video: Boolean) {
        when (val answer = gateway.start(conversationId, video)) {
            is DataResult.Success -> _state.value = _state.value.copy(
                active = answer.value,
                elapsedSeconds = 0,
                message = null,
            )
            is DataResult.Failure -> _state.value = _state.value.copy(
                message = sentenceFor(answer.error),
                messageIsError = true,
            )
        }
    }

    /**
     * The ringing screen reads the call once when it opens.
     *
     * The contract says so plainly: the socket may deliver the ring and then drop, and a screen that
     * trusts only the socket would sit on a call that has already ended. This is a single read, not
     * a poll.
     */
    fun refreshActive() {
        val active = _state.value.active ?: return
        viewModelScope.launch {
            when (val answer = gateway.call(active.id)) {
                is DataResult.Success -> adopt(answer.value)
                is DataResult.Failure -> Unit
            }
        }
    }

    fun answer() {
        val active = _state.value.active ?: return
        viewModelScope.launch {
            when (val answer = gateway.answer(active.id)) {
                is DataResult.Success -> adopt(answer.value)
                is DataResult.Failure -> _state.value = _state.value.copy(
                    message = sentenceFor(answer.error),
                    messageIsError = true,
                )
            }
        }
    }

    fun decline() {
        val active = _state.value.active ?: return
        viewModelScope.launch {
            when (val answer = gateway.decline(active.id)) {
                is DataResult.Success -> adopt(answer.value)
                is DataResult.Failure -> _state.value = _state.value.copy(
                    message = sentenceFor(answer.error),
                    messageIsError = true,
                )
            }
        }
    }

    /** Hangs up a call that was answered. A call still ringing is declined, not ended. */
    fun hangUp() {
        val active = _state.value.active ?: return
        if (active.isRinging) {
            decline()
            return
        }
        viewModelScope.launch {
            when (val answer = gateway.end(active.id)) {
                is DataResult.Success -> {
                    adopt(answer.value)
                    loadHistory()
                }
                is DataResult.Failure -> _state.value = _state.value.copy(
                    message = sentenceFor(answer.error),
                    messageIsError = true,
                )
            }
        }
    }

    /** The clock on the in-call screen: the server's `answered_at` is the only start it counts from. */
    fun tick(nowMillis: Long = System.currentTimeMillis()) {
        val active = _state.value.active ?: return
        if (!active.isAnswered) return
        val answeredAt = CallsFormat.isoMillis(active.answeredAt) ?: return
        val elapsed = ((nowMillis - answeredAt) / 1000L).coerceAtLeast(0L)
        if (elapsed != _state.value.elapsedSeconds) {
            _state.value = _state.value.copy(elapsedSeconds = elapsed)
        }
    }

    /** Leaves the call screen once the call is over. The record stays in the history. */
    fun closeActive() {
        _state.value = _state.value.copy(active = null, elapsedSeconds = 0, message = null)
    }

    fun loadDetails(callId: String) {
        viewModelScope.launch {
            _state.value = _state.value.copy(detailsLoading = true, detailsFailed = null, details = null)
            when (val answer = gateway.call(callId)) {
                is DataResult.Success -> _state.value = _state.value.copy(
                    detailsLoading = false,
                    details = answer.value,
                )
                is DataResult.Failure -> _state.value = _state.value.copy(
                    detailsLoading = false,
                    detailsFailed = sentenceFor(answer.error),
                )
            }
        }
    }

    fun clearMessage() {
        _state.value = _state.value.copy(message = null, messageIsError = false)
    }

    /** Takes the server's description of the call, and starts the timer only if it says answered. */
    private fun adopt(call: CallInfo) {
        val elapsed = if (call.isAnswered) {
            val answeredAt = CallsFormat.isoMillis(call.answeredAt)
            if (answeredAt == null) {
                0L
            } else {
                ((System.currentTimeMillis() - answeredAt) / 1000L).coerceAtLeast(0L)
            }
        } else {
            0L
        }
        _state.value = _state.value.copy(active = call, elapsedSeconds = elapsed)
    }

    private fun apply(event: CallEvent) {
        when (event) {
            is CallEvent.Ringing -> {
                // A ring for a call already on screen is the same call; a ring for a different call
                // while one is up is the server's business, not a second screen's.
                if (_state.value.active == null || _state.value.active?.id == event.call.id) {
                    adopt(event.call)
                }
            }
            is CallEvent.Answered -> if (matches(event.call.id)) adopt(event.call)
            is CallEvent.Declined -> if (matches(event.call.id)) {
                adopt(event.call)
                loadHistory()
            }
            is CallEvent.Ended -> if (matches(event.call.id)) {
                adopt(event.call)
                loadHistory()
            }
            is CallEvent.Missed -> {
                if (matches(event.call.id)) adopt(event.call)
                loadHistory()
            }
            is CallEvent.Signalled -> {
                // Routed to the call in progress and nowhere else: a signal for a call that is not
                // on screen belongs to a call this client is not showing, and keeping it would be a
                // frame waiting to be applied to the wrong call.
                if (matches(event.callId)) {
                    _state.value = _state.value.copy(lastSignal = event)
                }
            }
            is CallEvent.Relayed -> Unit
        }
    }

    private fun matches(callId: String): Boolean = _state.value.active?.id == callId

    /**
     * The server's refusal in words a person can act on.
     *
     * The contract names its refusals (`call_already_in_progress`, `calls_not_supported_in_groups`,
     * `call_not_ringing`, `call_not_active`, `relay_too_soon`), so the sentence is chosen from the
     * code and not from the status number: a 409 means three different things here.
     */
    private fun sentenceFor(error: DataError): String {
        val code = when (error) {
            is DataError.Conflict -> error.reason
            is DataError.Validation -> error.reason
            is DataError.Forbidden -> error.reason
            is DataError.Server -> error.serverCode
            else -> ""
        }
        return when {
            error is DataError.NotConfigured -> "المكالمات مش موصولة بالسيرفر في النسخة دي."
            code.contains("already_in_progress") -> "فيه مكالمة شغالة بالفعل. اقفلها الأول."
            code.contains("not_supported_in_groups") -> "المكالمات الجماعية مش مدعومة على السيرفر لسه."
            code.contains("not_ringing") -> "المكالمة دي مش بترن خلاص."
            code.contains("not_active") -> "المكالمة دي خلصت."
            code.contains("relay_too_soon") -> "الريلاه اتبعت بسرعة زيادة، استنى شوية."
            error is DataError.Forbidden -> "مش مسموح لك تعمل ده في المكالمة دي."
            error is DataError.NotFound -> "المكالمة دي مش موجودة."
            error is DataError.RateLimited -> "مكالمات كتير في وقت قصير. جرّب بعد شوية."
            error is DataError.Unauthorized || error is DataError.TokenExpired -> "لسه مفيش حساب على الموبايل ده. اعمل حساب برقمك وهتفتح المحادثات."
            error is DataError.Transport -> "مفيش اتصال بالسيرفر دلوقتي."
            // §34b: a number in an Arabic sentence is Arabic-Indic, and it is isolated so the
            // parenthesis cannot jump to the wrong end of the line in a right-to-left paragraph.
            error is DataError.Server ->
                "السيرفر رد بخطأ (\u2066" + CallsFormat.arabic(error.statusCode) + "\u2069). جرّب تاني."
            error is DataError.Malformed -> "رد السيرفر مش مفهوم."
            else -> "المكالمة مش متاحة دلوقتي."
        }
    }

    companion object {
        fun factory(
            gateway: CallsGateway = NotConnectedCalls,
            conversationFor: suspend (String) -> DataResult<String> = {
                DataResult.Failure(DataError.NotConfigured("GET /conversations/direct"))
            },
            myUserIdProvider: suspend () -> String? = { null },
        ) = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                CallsViewModel(gateway, conversationFor, myUserIdProvider) as T
        }
    }
}
