package com.ramadanplus.ui.assistant

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ramadanplus.data.api.AssistantApi
import com.ramadanplus.ui.nav.AppDeps
import kotlinx.coroutines.flow.StateFlow

/**
 * Holds the assistant's state for as long as the screen is on the back stack, so a rotation does
 * not lose a question that is already in flight or an answer already on screen. All the decisions
 * are in [AssistantController], which is plain Kotlin and has its own tests.
 *
 * The assistant is reached through [AppDeps], never by constructing a client or a URL here: that is
 * the navigation contract's rule, and it is what keeps one session and one wiring in the process.
 */
class AssistantViewModel(assistant: AssistantApi) : ViewModel() {

    private val controller = AssistantController(assistant, viewModelScope)

    val state: StateFlow<AssistantUiState> = controller.state
    val draft: StateFlow<String> = controller.draft

    fun editDraft(text: String) = controller.editDraft(text)
    fun ask() = controller.ask()
    fun retry() = controller.retry()

    /** The registration's factory: the real wiring, one per process, from [AppDeps]. */
    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            AssistantViewModel(AppDeps.data(context).assistant) as T
    }

    /** The same screen over a given interface, for a preview or a test with the in-memory backend. */
    class ForApi(private val assistant: AssistantApi) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            AssistantViewModel(assistant) as T
    }
}
