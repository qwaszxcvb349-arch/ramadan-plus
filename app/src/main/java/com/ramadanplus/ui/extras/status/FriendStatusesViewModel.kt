package com.ramadanplus.ui.extras.status

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.AccountsApi
import com.ramadanplus.data.api.FriendsApi
import com.ramadanplus.data.model.PublicUser
import com.ramadanplus.ui.nav.AppDeps
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** What the statuses screen draws. [messageAr] is the one line under the heading. */
data class StatusScreenState(
    val loading: Boolean = true,
    val myStatus: String? = null,
    val rows: List<StatusRow> = emptyList(),
    val busy: Boolean = false,
    val messageAr: String? = null,
    val messageIsError: Boolean = false,
)

/**
 * The statuses screen's view model: the profile's own line, and the friends' lines.
 *
 * The status *is* the profile's `bio`, written with `PATCH /me` and read back from `GET /friends`,
 * because that is the one free-text line the backend keeps per person. The rules about what may be
 * written live in [FriendStatus], which is tested without a device; this class only calls the API
 * and keeps the last good answer on screen while the next one arrives.
 */
class FriendStatusesViewModel(
    private val accounts: AccountsApi,
    private val friends: FriendsApi,
) : ViewModel() {

    private val _state = MutableStateFlow(StatusScreenState())
    val state: StateFlow<StatusScreenState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        _state.value = _state.value.copy(loading = true, messageAr = null, messageIsError = false)
        viewModelScope.launch {
            val mine = accounts.me()
            val theirs = friends.friends()
            val rows = when (theirs) {
                is DataResult.Success -> theirs.value.items.map { it.toRow() }
                is DataResult.Failure -> emptyList()
            }
            val failure = (mine as? DataResult.Failure)?.error ?: (theirs as? DataResult.Failure)?.error
            _state.value = StatusScreenState(
                loading = false,
                myStatus = (mine as? DataResult.Success)?.value?.user?.bio?.let(FriendStatus::visible),
                rows = FriendStatus.order(rows),
                messageAr = failure?.let { "تعذّر تحميل الحالات: ${it.code}" },
                messageIsError = failure != null,
            )
        }
    }

    /** Writes the line the person typed or tapped. A blank line clears the status. */
    fun save(raw: String) {
        when (val draft = FriendStatus.validate(raw)) {
            is StatusDraft.TooLong -> _state.value = _state.value.copy(
                messageAr = "الحالة أطول من ${draft.limit} حرفًا.",
                messageIsError = true,
            )

            StatusDraft.Clear -> write("")
            is StatusDraft.Ready -> write(draft.text)
        }
    }

    private fun write(text: String) {
        if (_state.value.busy) return
        _state.value = _state.value.copy(busy = true, messageAr = null, messageIsError = false)
        viewModelScope.launch {
            when (val result = accounts.updateProfile(bio = text)) {
                is DataResult.Success -> _state.value = _state.value.copy(
                    busy = false,
                    myStatus = FriendStatus.visible(result.value.bio),
                    messageAr = if (text.isEmpty()) "مُسحت الحالة." else "حُفظت حالتك، ويراها أصدقاؤك.",
                    messageIsError = false,
                )

                is DataResult.Failure -> _state.value = _state.value.copy(
                    busy = false,
                    messageAr = "لم تُحفظ الحالة: ${result.error.code}",
                    messageIsError = true,
                )
            }
        }
    }

    private fun PublicUser.toRow(): StatusRow = StatusRow(
        userId = id,
        displayName = displayName,
        username = username,
        status = FriendStatus.visible(bio),
    )

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            FriendStatusesViewModel(AppDeps.data(context).accounts, AppDeps.data(context).friends) as T
    }
}
