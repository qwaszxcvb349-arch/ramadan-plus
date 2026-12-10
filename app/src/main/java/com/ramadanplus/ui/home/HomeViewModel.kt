package com.ramadanplus.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import java.util.TimeZone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Builds the home state off the main thread: reading the progress store touches disk and the page
 * division comes out of the APK's assets.
 *
 * A refresh keeps the last state on screen and replaces it when the new one is ready, so coming back
 * to the tab does not flash an empty screen.
 */
class HomeViewModel(
    private val sources: HomeSources,
    private val zone: TimeZone = TimeZone.getDefault(),
    private val clock: () -> Long = { System.currentTimeMillis() },
) : ViewModel() {

    private val _state = MutableStateFlow<HomeUiState>(HomeUiState.Loading)
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val ready = withContext(Dispatchers.IO) {
                HomeUiState.Ready(HomeStateBuilder.build(clock(), zone, sources))
            }
            _state.value = ready
        }
    }

    class Factory(private val sources: HomeSources) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = HomeViewModel(sources) as T
    }
}
