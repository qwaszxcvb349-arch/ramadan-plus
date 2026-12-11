package com.ramadanplus.ui.chat

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.AccountsApi
import com.ramadanplus.data.api.ChatApi
import com.ramadanplus.ui.nav.AppDeps
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Holds the conversation list across a configuration change and loads it off the main thread.
 *
 * The work itself is in [ChatListController], which has no Android in it and is where the tests
 * point; this class owns the coroutine scope and the flow the screen collects.
 */
class ChatListViewModel(private val controller: ChatListController) : ViewModel() {

    private val _state = MutableStateFlow(controller.state)
    val state: StateFlow<ChatListUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch { _state.value = controller.load() }
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            ChatListViewModel(ChatListController(AppDeps.data(context).chat)) as T
    }
}

/**
 * Holds one conversation: its messages, the composer, and a send that failed and can be retried.
 *
 * The signed-in user's id is read from the session before the thread is built, because the id is
 * what decides which bubbles are the reader's own. If it cannot be read, the screen says so rather
 * than drawing the person's own words on the other side.
 */
class ChatThreadViewModel(
    private val chat: ChatApi,
    private val accounts: AccountsApi,
    private val conversationId: String,
) : ViewModel() {

    private val _state = MutableStateFlow(ChatThreadUiState(conversationId = conversationId))
    val state: StateFlow<ChatThreadUiState> = _state.asStateFlow()

    private var controller: ChatThreadController? = null

    init {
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
                        ?: ChatThreadController(chat, conversationId, me.value.user.id).also { controller = it }
                    _state.value = ready.load()
                }
            }
        }
    }

    fun onDraftChange(text: String) {
        _state.value = controller?.updateDraft(text) ?: _state.value
    }

    fun send() {
        val active = controller ?: return
        if (!_state.value.canSend) return
        viewModelScope.launch { _state.value = active.send() }
    }

    fun retry(clientId: String) {
        val active = controller ?: return
        viewModelScope.launch { _state.value = active.retry(clientId) }
    }

    fun loadOlder() {
        val active = controller ?: return
        viewModelScope.launch { _state.value = active.loadOlder() }
    }

    class Factory(
        private val context: Context,
        private val conversationId: String,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val data = AppDeps.data(context)
            return ChatThreadViewModel(data.chat, data.accounts, conversationId) as T
        }
    }
}
