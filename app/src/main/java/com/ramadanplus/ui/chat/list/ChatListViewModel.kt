package com.ramadanplus.ui.chat.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ramadanplus.data.api.ChatApi
import kotlinx.coroutines.flow.StateFlow

/**
 * Holds the list's controller for the life of the screen.
 *
 * The controller survives rotation with the view model, so the rows, the filter and the counts are
 * not reloaded every time the phone turns. The factory takes the API and the store rather than
 * reaching for a context, which keeps the screen free to pass the app's own wiring in.
 */
class ChatListViewModel(
    chat: ChatApi,
    filters: ChatFilterStore,
) : ViewModel() {

    private val controller = ChatListController(
        chat = chat,
        filters = filters,
        scope = viewModelScope,
    )

    val state: StateFlow<ChatListUiState> = controller.state

    val filter: ChatFilter get() = controller.filter

    init {
        controller.refresh()
    }

    fun refresh() = controller.refresh()

    fun selectFilter(filter: ChatFilter) = controller.selectFilter(filter)

    fun perform(action: ChatAction, row: ChatRow) = controller.perform(action, row)

    fun clearNotice() = controller.clearNotice()

    class Factory(
        private val chat: ChatApi,
        private val filters: ChatFilterStore,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = ChatListViewModel(chat, filters) as T
    }
}
