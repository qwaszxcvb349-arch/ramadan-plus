package com.ramadanplus.ui.friends

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ramadanplus.data.api.AccountsApi
import com.ramadanplus.data.api.FriendsApi
import com.ramadanplus.data.model.PublicUser
import com.ramadanplus.data.model.ReportReason
import com.ramadanplus.data.model.Conversation
import com.ramadanplus.data.model.FriendsShareType
import com.ramadanplus.ui.deeds.DeedsStore
import com.ramadanplus.ui.deeds.WorshipController
import com.ramadanplus.core.quran.MushafAssets
import com.ramadanplus.data.json.JsonValue
import com.ramadanplus.ui.nav.AppDeps
import com.ramadanplus.ui.quran.ReadingProgressStore
import java.util.TimeZone
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * What the friends screens draw, and nothing else.
 *
 * [view] holds the three server lists, [busy] names the row whose action is in flight so its
 * buttons can be disabled rather than tapped twice, and [messageAr] is the one line under the
 * heading: a confirmation, or the real reason something failed.
 */
data class FriendsScreenState(
    val view: FriendsView = FriendsView(),
    val loading: Boolean = true,
    val busy: String? = null,
    val messageAr: String? = null,
    val messageIsError: Boolean = false,
    val shareLoading: Boolean = false,
    val shareConversations: List<Conversation> = emptyList(),
    val shareDialogMessageAr: String? = null,
)

/**
 * The friends screen's view model: the controller's calls, on the main thread's scope, with the
 * last good lists kept on screen while the next answer arrives.
 *
 * It holds no rules. The rules - what a failure means, what happens to the three lists after an
 * accept - live in [FriendsController] and its Arabic copy, which are tested without a device.
 */
class FriendsViewModel(
    private val friends: FriendsApi,
    private val accounts: AccountsApi,
    private val context: Context,
) : ViewModel() {

    private val controller = FriendsController(friends)
    private val _state = MutableStateFlow(FriendsScreenState())
    val state: StateFlow<FriendsScreenState> = _state.asStateFlow()

    /** Search results for the add field, from `accounts.searchUsers`, never a local filter. */
    private val _search = MutableStateFlow<List<PublicUser>>(emptyList())
    val search: StateFlow<List<PublicUser>> = _search.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        _state.value = _state.value.copy(loading = true)
        viewModelScope.launch {
            apply(controller.load())
        }
    }

    fun search(query: String) {
        val trimmed = query.trim()
        if (trimmed.length < 2) {
            _search.value = emptyList()
            return
        }
        viewModelScope.launch {
            _search.value = (accounts.searchUsers(trimmed) as? com.ramadanplus.data.DataResult.Success)
                ?.value?.items.orEmpty()
        }
    }

    fun addByUsername(username: String, message: String? = null) =
        act("add") { controller.add(username, AddKind.USERNAME, message) }

    fun addByCode(code: String, message: String? = null) =
        act("add") { controller.add(code, AddKind.FRIEND_CODE, message) }

    fun addByUserId(userId: String) = act("add:$userId") { controller.add(userId, AddKind.USER_ID) }

    fun accept(requestId: String, onAccepted: (String?) -> Unit = {}) = viewModelScope.launch {
        _state.value = _state.value.copy(busy = requestId)
        val update = controller.accept(requestId)
        apply(update)
        if (!update.failed) onAccepted(update.conversationId)
    }

    fun decline(requestId: String) = act(requestId) { controller.decline(requestId) }

    fun remove(userId: String, displayName: String) = act(userId) { controller.remove(userId, displayName) }

    fun block(userId: String, displayName: String) = act("block:$userId") { controller.block(userId, displayName) }

    fun unblock(userId: String, displayName: String) = act("unblock:$userId") { controller.unblock(userId, displayName) }

    fun reportUser(userId: String, reason: ReportReason, note: String?) {
        viewModelScope.launch {
            _state.value = _state.value.copy(busy = "report:$userId")
            when (val result = controller.reportUser(userId, reason, note)) {
                is com.ramadanplus.data.DataResult.Success -> _state.value = _state.value.copy(
                    busy = null, messageAr = "وصل بلاغك. شكرًا لمساعدتنا على حماية المجتمع.", messageIsError = false,
                )
                is com.ramadanplus.data.DataResult.Failure -> _state.value = _state.value.copy(
                    busy = null, messageAr = actionProblemAr(result.error), messageIsError = true,
                )
            }
        }
    }

    fun openSharePicker() {
        viewModelScope.launch {
            _state.value = _state.value.copy(shareLoading = true, shareDialogMessageAr = null)
            when (val result = controller.shareConversations()) {
                is com.ramadanplus.data.DataResult.Success -> _state.value = _state.value.copy(
                    shareLoading = false, shareConversations = result.value,
                    shareDialogMessageAr = if (result.value.isEmpty()) "لا توجد لديك محادثة فردية بعد. ابدأ محادثة أولًا ثم شارك." else null,
                )
                is com.ramadanplus.data.DataResult.Failure -> _state.value = _state.value.copy(
                    shareLoading = false, shareConversations = emptyList(), shareDialogMessageAr = loadProblemAr(result.error),
                )
            }
        }
    }

    fun shareTo(conversationId: String, type: FriendsShareType, body: String, metadata: Map<String, JsonValue>) {
        viewModelScope.launch {
            _state.value = _state.value.copy(busy = "share:$conversationId", shareDialogMessageAr = null)
            when (val result = controller.share(conversationId, type, body, metadata)) {
                is com.ramadanplus.data.DataResult.Success -> _state.value = _state.value.copy(
                    busy = null, messageAr = "أُرسلت المشاركة في المحادثة التي اخترتها.", messageIsError = false,
                    shareConversations = emptyList(),
                )
                is com.ramadanplus.data.DataResult.Failure -> _state.value = _state.value.copy(
                    busy = null, messageAr = actionProblemAr(result.error), messageIsError = true,
                )
            }
        }
    }

    fun shareAchievement(conversationId: String) {
        viewModelScope.launch {
            val account = accounts.me()
            val badges = (account as? com.ramadanplus.data.DataResult.Success)?.value?.user?.badgesCount
            if (badges == null) {
                _state.value = _state.value.copy(messageAr = "تعذّر تحميل إنجازاتك. حاول مرة أخرى.", messageIsError = true)
                return@launch
            }
            val now = System.currentTimeMillis()
            val summary = WorshipController(DeedsStore(context)).state(now, TimeZone.getDefault().getOffset(now))
            val body = "مستواي ${arabicFigures(summary.level)}، مجموع نقاطي ${arabicFigures(summary.totalPoints)}، وأوسمتي ${arabicFigures(badges)}"
            shareTo(conversationId, FriendsShareType.ACHIEVEMENT, body, mapOf(
                "level" to JsonValue.Num(summary.level.toDouble()),
                "points" to JsonValue.Num(summary.totalPoints.toDouble()),
                "badges_count" to JsonValue.Num(badges.toDouble()),
            ))
        }
    }

    fun shareKhatma(conversationId: String) {
        viewModelScope.launch {
            val progress = ReadingProgressStore(context)
            val pagesRead = progress.visitedPages().size
            val total = MushafAssets.pages(context).pageCount
            val body = "تقدم ختمتي: ${arabicFigures(pagesRead)} من ${arabicFigures(total)} صفحة"
            val last = progress.lastPosition()
            shareTo(conversationId, FriendsShareType.KHATMA, body, buildMap {
                put("pages_read", JsonValue.Num(pagesRead.toDouble()))
                put("total_pages", JsonValue.Num(total.toDouble()))
                last?.let {
                    put("surah", JsonValue.Num(it.surah.toDouble()))
                    put("ayah", JsonValue.Num(it.ayah.toDouble()))
                }
            })
        }
    }

    fun closeSharePicker() {
        _state.value = _state.value.copy(shareConversations = emptyList(), shareDialogMessageAr = null, shareLoading = false)
    }

    private fun act(key: String, action: suspend () -> FriendsUpdate) {
        viewModelScope.launch {
            _state.value = _state.value.copy(busy = key)
            apply(action())
        }
    }

    private fun apply(update: FriendsUpdate) {
        _state.value = _state.value.copy(
            view = _state.value.view.after(update),
            loading = false,
            busy = null,
            messageAr = update.messageAr ?: update.view.problemAr,
            messageIsError = update.failed,
        )
        if (!update.failed) _search.value = emptyList()
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val data = AppDeps.data(context)
            return FriendsViewModel(data.friends, data.accounts, context.applicationContext) as T
        }
    }
}

/** One person's public profile, from `accounts.user(userId)`. */
data class UserProfileState(
    val user: PublicUser? = null,
    val loading: Boolean = true,
    val messageAr: String? = null,
    val busy: Boolean = false,
)

class UserProfileViewModel(
    private val accounts: AccountsApi,
    private val friends: FriendsApi,
    private val userId: String,
) : ViewModel() {

    private val _state = MutableStateFlow(UserProfileState())
    val state: StateFlow<UserProfileState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        _state.value = _state.value.copy(loading = true, messageAr = null)
        viewModelScope.launch {
            val result = accounts.user(userId)
            _state.value = when (result) {
                is com.ramadanplus.data.DataResult.Success ->
                    UserProfileState(user = result.value, loading = false)
                is com.ramadanplus.data.DataResult.Failure ->
                    UserProfileState(loading = false, messageAr = loadProblemAr(result.error))
            }
        }
    }

    /** Sends a request from the profile, and says so only if the server answered success. */
    fun addFriend() {
        _state.value = _state.value.copy(busy = true)
        viewModelScope.launch {
            val update = FriendsController(friends).add(userId, AddKind.USER_ID)
            val friend = update.view.friends.firstOrNull { it.id == userId }
            _state.value = _state.value.copy(
                busy = false,
                messageAr = update.messageAr ?: update.view.problemAr,
                user = friend ?: _state.value.user,
            )
            if (!update.failed) load()
        }
    }

    class Factory(private val context: Context, private val userId: String) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val data = AppDeps.data(context)
            return UserProfileViewModel(data.accounts, data.friends, userId) as T
        }
    }
}
