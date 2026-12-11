package com.ramadanplus.ui.gifts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ramadanplus.data.RamadanPlusData
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * The gifts list: both inboxes, the tab, and the thank action.
 *
 * The server is the only source of these lists, so the screen never edits them locally beyond the
 * thank flag it has just set; a refresh asks again.
 */
class GiftsViewModel(private val controller: GiftsController) : ViewModel() {

    private val _state = MutableStateFlow(GiftsState())
    val state: StateFlow<GiftsState> = _state.asStateFlow()

    /** The gifts thanked in this session. The contract keeps no such field, so it is not persisted. */
    private val thankedIds = mutableSetOf<String>()
    private var tab = GiftsTab.Received

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _state.value = controller.load(tab, thankedIds, _state.value)
        }
    }

    fun selectTab(next: GiftsTab) {
        tab = next
        _state.value = _state.value.copy(tab = next)
    }

    fun thank(giftId: String) {
        viewModelScope.launch {
            val next = controller.thank(giftId, _state.value)
            if (next.receivedRows.any { it.id == giftId && it.thanked }) thankedIds += giftId
            _state.value = next
        }
    }

    class Factory(private val data: RamadanPlusData) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            GiftsViewModel(GiftsController(data.gifts)) as T
    }
}

/**
 * The send screen: the catalogue, the pick and the optional line.
 *
 * The recipient is fixed by the route, so this screen has no friend picker and never reads the
 * friends list: who the person is belongs to the friends feature.
 */
class GiftSendViewModel(private val controller: GiftsController) : ViewModel() {

    private val _state = MutableStateFlow(GiftSendState())
    val state: StateFlow<GiftSendState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _state.value = controller.loadCatalogue(_state.value)
        }
    }

    fun select(giftId: String) {
        _state.value = _state.value.copy(selectedGiftId = giftId, sendErrorAr = null)
    }

    fun setMessage(text: String) {
        _state.value = _state.value.copy(message = text)
    }

    fun send(toUserId: String) {
        val current = _state.value
        if (!current.canSend) return
        _state.value = current.copy(sending = true, sendErrorAr = null)
        viewModelScope.launch {
            when (val outcome = controller.send(toUserId, current.selectedGiftId.orEmpty(), current.message)) {
                is SendOutcome.Sent -> _state.value = _state.value.copy(sending = false, sent = true)
                is SendOutcome.Failed ->
                    _state.value = _state.value.copy(sending = false, sendErrorAr = outcome.errorAr)
            }
        }
    }

    class Factory(private val data: RamadanPlusData) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            GiftSendViewModel(GiftsController(data.gifts)) as T
    }
}
