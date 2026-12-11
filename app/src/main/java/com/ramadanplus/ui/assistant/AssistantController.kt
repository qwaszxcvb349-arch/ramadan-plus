package com.ramadanplus.ui.assistant

import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.AssistantApi
import com.ramadanplus.data.model.AssistantAnswer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * What the assistant screen shows. Four states, and none of them is a blank screen or a spinner
 * that never stops: idle before the first question, asking while one is in flight, answered when
 * the server replies, failed with a message the person can act on.
 */
sealed interface AssistantUiState {

    /** Nothing asked yet. The screen offers the box and an example of what it can answer. */
    data object Idle : AssistantUiState

    /** A question is in flight. The ask button is disabled and the previous answer is gone. */
    data object Asking : AssistantUiState

    /** The server answered: the Arabic text, its sources, its confidence and its disclaimer. */
    data class Answered(val answer: AssistantAnswer) : AssistantUiState

    /**
     * The call failed. [message] is Arabic and says what happened. When the server sent a
     * user-facing Arabic message (the assistant being unavailable, the daily cap being reached) it
     * is that message word for word; otherwise it is the app's own copy for the failure.
     * [canRetry] is false only when asking again cannot help, and the screen then draws no retry
     * button at all rather than a button that does nothing.
     */
    data class Failed(val message: String, val canRetry: Boolean) : AssistantUiState
}

/**
 * The assistant screen's logic, with no Android in it: the screen renders [state], and every
 * decision about what to say lives here where a JVM test can check it.
 *
 * The server owns the answer, the disclaimer, the confidence and the Arabic message it sends when
 * it cannot answer. The app invents none of them.
 */
class AssistantController(
    private val assistant: AssistantApi,
    private val scope: CoroutineScope,
    private val screen: String? = null,
) {

    private val _state = MutableStateFlow<AssistantUiState>(AssistantUiState.Idle)
    val state: StateFlow<AssistantUiState> = _state.asStateFlow()

    /** What is typed in the box. Held here so a rotation does not throw away a long question. */
    private val _draft = MutableStateFlow("")
    val draft: StateFlow<String> = _draft.asStateFlow()

    /** The last question that was actually sent, so a retry repeats it and not an empty box. */
    private var lastQuestion: String = ""

    val lastAskedQuestion: String get() = lastQuestion

    fun editDraft(text: String) {
        _draft.value = text
    }

    /** Asks what is in the box. A blank box is refused with a sentence, not with a silent no-op. */
    fun ask() = ask(_draft.value)

    fun ask(question: String) {
        val text = question.trim()
        if (text.isEmpty()) {
            _state.value = AssistantUiState.Failed(EMPTY_QUESTION, canRetry = false)
            return
        }
        lastQuestion = text
        _state.value = AssistantUiState.Asking
        scope.launch {
            _state.value = when (val result = assistant.ask(text, screen = screen)) {
                is DataResult.Success -> AssistantUiState.Answered(result.value)
                is DataResult.Failure -> failure(result.error)
            }
        }
    }

    /** Asks the same question again. Does nothing when nothing was ever asked. */
    fun retry() {
        if (lastQuestion.isNotEmpty()) ask(lastQuestion)
    }

    fun clear() {
        _state.value = AssistantUiState.Idle
    }

    private fun failure(error: DataError): AssistantUiState = when (error) {
        // The server's own Arabic text, shown as it sent it.
        is DataError.AssistantUnavailable ->
            failed(serverArabicOrNull(error.message) ?: UNAVAILABLE, canRetry = true)

        // The cap the backend enforces: its message when it sent one in Arabic, and the wait it
        // asked for when it did not.
        is DataError.RateLimited -> failed(
            serverArabicOrNull(error.message) ?: waitMessage(error.retryAfterSeconds),
            canRetry = true,
        )

        is DataError.Unauthorized, is DataError.TokenExpired -> failed(SIGNED_OUT, canRetry = false)

        // The honest state until the build stream wires the server: a sentence with a reason,
        // never an empty panel and never a retry button that cannot help.
        is DataError.NotConfigured -> failed(NO_SERVER, canRetry = false)

        is DataError.Transport -> failed(NO_CONNECTION, canRetry = true)

        is DataError.Malformed -> failed(UNREADABLE_ANSWER, canRetry = true)

        is DataError.Validation -> failed(EMPTY_QUESTION, canRetry = false)

        is DataError.Server ->
            if (error.statusCode == 429) {
                failed(serverArabicOrNull(error.message) ?: WAIT_A_WHILE, canRetry = true)
            } else {
                failed(serverArabicOrNull(error.message) ?: SERVER_ERROR, canRetry = true)
            }

        is DataError.Forbidden, is DataError.NotFound, is DataError.Conflict ->
            failed(serverArabicOrNull(error.message) ?: SERVER_ERROR, canRetry = false)
    }

    private fun failed(message: String, canRetry: Boolean) = AssistantUiState.Failed(message, canRetry)

    companion object {
        const val EMPTY_QUESTION = "اكتب سؤالك أولاً."
        const val NO_CONNECTION = "تعذّر الوصول إلى الخادم. تحقّق من اتصالك ثم أعد المحاولة."
        const val NO_SERVER = "لم يُضبط عنوان الخادم بعد، فلا يمكن للمساعد أن يجيب الآن."
        const val SIGNED_OUT = "انتهت الجلسة. سجّل الدخول من جديد لتسأل المساعد."
        const val UNAVAILABLE = "المساعد غير متاح الآن. أعد المحاولة بعد قليل."
        const val UNREADABLE_ANSWER = "وصل رد لم نتمكّن من قراءته. أعد المحاولة."
        const val SERVER_ERROR = "حدث خطأ عند الخادم. أعد المحاولة."
        const val WAIT_A_WHILE = "بلغت الحد المسموح من الأسئلة. أعد المحاولة لاحقاً."

        /** The wait the server asked for, in the app's own words, when it sent no Arabic text. */
        fun waitMessage(seconds: Int): String = when {
            seconds <= 0 -> WAIT_A_WHILE
            seconds < 60 -> "بلغت الحد المسموح من الأسئلة. أعد المحاولة بعد $seconds ثانية."
            else -> "بلغت الحد المسموح من الأسئلة. أعد المحاولة بعد ${(seconds + 59) / 60} دقيقة."
        }
    }
}
