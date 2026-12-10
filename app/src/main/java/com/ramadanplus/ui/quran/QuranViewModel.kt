package com.ramadanplus.ui.quran

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ramadanplus.core.quran.QuranRepository
import com.ramadanplus.core.quran.Surah
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface QuranUiState {
    data object Loading : QuranUiState
    data class Ready(val surahs: List<Surah>) : QuranUiState
    data class Failed(val message: String) : QuranUiState
}

class QuranViewModel(private val repository: QuranRepository) : ViewModel() {

    private val _state = MutableStateFlow<QuranUiState>(QuranUiState.Loading)
    val state: StateFlow<QuranUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _state.value = try {
                val surahs = withContext(Dispatchers.IO) { repository.surahs() }
                QuranUiState.Ready(surahs)
            } catch (error: Exception) {
                // A missing or corrupt bundled text is a build problem, and it is reported as one
                // rather than hidden behind an empty list.
                QuranUiState.Failed(error.message ?: "تعذر تحميل نص المصحف")
            }
        }
    }

    class Factory(private val repository: QuranRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            QuranViewModel(repository) as T
    }
}
