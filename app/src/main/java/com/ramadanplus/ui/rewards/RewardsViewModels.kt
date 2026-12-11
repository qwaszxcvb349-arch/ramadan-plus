package com.ramadanplus.ui.rewards

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ramadanplus.data.RamadanPlusData
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * The rewards hub: the server's points, level and counts, and the choices.
 *
 * Every number on the screen is the server's. A refresh asks again; nothing is added up here, and
 * choosing a title sends the choice to the server and then draws the answer, so a refused choice
 * (one that was not earned) leaves the previous title in place instead of showing the new one.
 */
class RewardsViewModel(private val controller: RewardsController) : ViewModel() {

    private val _state = MutableStateFlow<RewardsUiState>(RewardsUiState.Loading)
    val state: StateFlow<RewardsUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        _state.value = RewardsUiState.Loading
        viewModelScope.launch { _state.value = controller.load() }
    }

    fun chooseTitle(titleId: String?) {
        val current = _state.value
        if (current !is RewardsUiState.Loaded) return
        _state.value = current.copy(savingId = titleId, noticeAr = null, actionErrorAr = null)
        viewModelScope.launch { _state.value = controller.chooseTitle(titleId, _state.value) }
    }

    fun chooseFrame(frameId: String?) {
        val current = _state.value
        if (current !is RewardsUiState.Loaded) return
        _state.value = current.copy(savingId = frameId, noticeAr = null, actionErrorAr = null)
        viewModelScope.launch { _state.value = controller.chooseFrame(frameId, _state.value) }
    }

    class Factory(private val data: RamadanPlusData) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            RewardsViewModel(RewardsController(data.points)) as T
    }
}

/** The points history: the server's ledger, a page at a time. */
class PointsHistoryViewModel(private val controller: PointsHistoryController) : ViewModel() {

    private val _state = MutableStateFlow(PointsHistoryState())
    val state: StateFlow<PointsHistoryState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        _state.value = PointsHistoryState(loading = true)
        viewModelScope.launch { _state.value = controller.load() }
    }

    fun loadMore() {
        viewModelScope.launch { _state.value = controller.loadMore(_state.value) }
    }

    class Factory(private val data: RamadanPlusData) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            PointsHistoryViewModel(PointsHistoryController(data.points)) as T
    }
}
