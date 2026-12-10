package com.ramadanplus.ui.deeds

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import java.util.TimeZone
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Holds the deeds screen's state and keeps it honest as the clock moves.
 *
 * The controller derives everything from the clock, so this class only has to make sure the screen
 * is redrawn after midnight. It wakes at the next local midnight, and never later than
 * [RECHECK_MILLIS], so a daylight-saving change, a time-zone change or a corrected device clock
 * is picked up within a quarter of an hour instead of showing yesterday until the app restarts.
 */
class DeedsViewModel(private val controller: WorshipController) : ViewModel() {

    private val _state = MutableStateFlow(controller.state(now(), zoneOffsetMillis()))
    val state: StateFlow<WorshipState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            while (true) {
                delay(millisUntilRecheck())
                refresh()
            }
        }
    }

    fun refresh() {
        _state.value = controller.state(now(), zoneOffsetMillis())
    }

    fun toggleDeed() {
        _state.value = controller.toggleDeed(now(), zoneOffsetMillis()).state
    }

    fun requestAnotherDeed() {
        _state.value = controller.requestAnotherDeed(now(), zoneOffsetMillis()).state
    }

    fun setFajr(recorded: Boolean) {
        _state.value = controller.setFajr(now(), zoneOffsetMillis(), recorded).state
    }

    private fun millisUntilRecheck(): Long {
        val now = now()
        val untilMidnight = DayKey.millisUntilNextDay(now, zoneOffsetMillis()) + 1_000L
        return minOf(untilMidnight, RECHECK_MILLIS)
    }

    private fun now(): Long = System.currentTimeMillis()

    private fun zoneOffsetMillis(): Int = TimeZone.getDefault().getOffset(System.currentTimeMillis())

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            DeedsViewModel(
                WorshipController(
                    storage = DeedsStore(context),
                    userId = DeedsStore.localUserId(context),
                ),
            ) as T
    }

    private companion object {
        const val RECHECK_MILLIS = 15L * 60L * 1000L
    }
}
