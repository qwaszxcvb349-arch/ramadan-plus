package com.ramadanplus.ui.chat

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.ChatApi
import com.ramadanplus.ui.nav.AppDeps
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Where the "open a chat with this person" screen is: asking, resolved, or refused. */
sealed interface ChatWithUserState {

    data object Resolving : ChatWithUserState

    /** The server named the conversation. This is the only state that may navigate. */
    data class Resolved(val conversationId: String) : ChatWithUserState

    data class Failed(val error: DataError) : ChatWithUserState
}

/**
 * Resolves the direct conversation with a person.
 *
 * This is a thin wrapper on purpose: the idempotency belongs to the server's
 * `POST /conversations/direct`, which answers the same conversation for the same pair of people
 * every time. Nothing is created here and nothing is cached, so there is no second source of truth
 * that could disagree with the server about which conversation two people share.
 *
 * A non-friend comes back `forbidden` from the contract, and that refusal is shown rather than
 * turned into an empty thread.
 */
class ChatWithUserController(
    private val chat: ChatApi,
    private val userId: String,
) {

    suspend fun resolve(): ChatWithUserState = when (val result = chat.directConversation(userId)) {
        is DataResult.Success -> ChatWithUserState.Resolved(result.value.id)
        is DataResult.Failure -> ChatWithUserState.Failed(result.error)
    }
}

/**
 * The state holder for [ChatWithUserScreen].
 *
 * [resolve] is retried from the screen's own button, so a failure that was the network's can be
 * tried again without leaving the screen.
 */
class ChatWithUserViewModel(
    private val chat: ChatApi,
    private val userId: String,
) : ViewModel() {

    private val controller = ChatWithUserController(chat, userId)

    private val _state = MutableStateFlow<ChatWithUserState>(ChatWithUserState.Resolving)
    val state: StateFlow<ChatWithUserState> = _state.asStateFlow()

    init {
        retry()
    }

    fun retry() {
        _state.value = ChatWithUserState.Resolving
        viewModelScope.launch { _state.value = controller.resolve() }
    }

    class Factory(
        private val context: Context,
        private val userId: String,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            ChatWithUserViewModel(AppDeps.data(context).chat, userId) as T
    }
}
