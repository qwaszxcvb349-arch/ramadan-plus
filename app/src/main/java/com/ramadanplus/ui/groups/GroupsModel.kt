package com.ramadanplus.ui.groups

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.GroupsApi
import com.ramadanplus.data.model.Group
import com.ramadanplus.data.model.GroupMember
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * What the groups list screen shows, and the calls behind it.
 *
 * A plain state holder rather than a ViewModel, because it takes its [CoroutineScope] as a
 * parameter: a JVM test can then drive the real [GroupsApi] against the in-memory backend with no
 * Android main dispatcher, and the screen keeps one instance across recompositions with `remember`.
 *
 * Every failure becomes one Arabic line here. The server's message is English on purpose and never
 * reaches the UI, and `not_configured` is drawn as itself rather than as an empty list - an empty
 * list would read as "you have no groups", which would be a lie.
 */
class GroupsListModel(
    private val api: GroupsApi,
    private val scope: CoroutineScope,
) {

    var loading by mutableStateOf(false)
        private set

    var busy by mutableStateOf(false)
        private set

    var groups by mutableStateOf<List<Group>>(emptyList())
        private set

    var notice by mutableStateOf<String?>(null)
        private set

    var noticeIsError by mutableStateOf(false)
        private set

    /** Set once a group was created, so its join code can be shown before the person moves on. */
    var created by mutableStateOf<Group?>(null)
        private set

    fun refresh() {
        scope.launch {
            loading = true
            when (val result = api.mine()) {
                is DataResult.Success -> {
                    groups = result.value.items.sortedBy { it.name }
                    clearNotice()
                }
                is DataResult.Failure -> showError(result.error)
            }
            loading = false
        }
    }

    fun create(name: String, description: String?) {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) {
            showMessage("اكتب اسم المجموعة", isError = true)
            return
        }
        if (busy) return
        scope.launch {
            busy = true
            val about = description?.trim()?.takeIf { it.isNotEmpty() }
            when (val result = api.create(trimmedName, about)) {
                is DataResult.Success -> {
                    created = result.value
                    clearNotice()
                    refresh()
                }
                is DataResult.Failure -> showError(result.error)
            }
            busy = false
        }
    }

    fun join(rawCode: String, onJoined: (Group) -> Unit) {
        val problem = GroupsFormat.joinCodeProblem(rawCode)
        if (problem != null) {
            // Nothing is sent for a code that cannot be one: the server would answer `not_found`
            // and the person would be told the code is wrong when it was never typed.
            showMessage(problem, isError = true)
            return
        }
        if (busy) return
        val code = GroupsFormat.normalizeJoinCode(rawCode)
        scope.launch {
            busy = true
            when (val result = api.join(code)) {
                is DataResult.Success -> {
                    clearNotice()
                    refresh()
                    onJoined(result.value)
                }
                is DataResult.Failure -> showMessage(joinFailureText(result.error), isError = true)
            }
            busy = false
        }
    }

    fun closeCreated() {
        created = null
    }

    fun showMessage(text: String, isError: Boolean) {
        notice = text
        noticeIsError = isError
    }

    fun clearNotice() {
        notice = null
        noticeIsError = false
    }

    private fun showError(error: DataError) = showMessage(GroupsFormat.errorText(error), isError = true)

    companion object {

        /** `join` answers `conflict` for a second join and `not_found` for a code that is not one. */
        fun joinFailureText(error: DataError): String = when (error) {
            is DataError.Conflict -> "أنت عضو في المجموعة دي بالفعل"
            is DataError.NotFound -> "الكود مش صحيح، راجع الحروف"
            else -> GroupsFormat.errorText(error)
        }
    }
}

/**
 * One group: its members, its join code, and the way out.
 *
 * The owner cannot leave - the contract says `conflict`, the in-memory service says `forbidden` -
 * so both are read the same way and the button is not offered to an owner at all. This version has
 * no ownership transfer and no delete endpoint, so the screen says exactly that instead of offering
 * a button that could only fail.
 */
class GroupDetailModel(
    private val api: GroupsApi,
    private val scope: CoroutineScope,
    private val groupId: String,
) {

    var loading by mutableStateOf(false)
        private set

    var busy by mutableStateOf(false)
        private set

    var group by mutableStateOf<Group?>(null)
        private set

    var members by mutableStateOf<List<GroupMember>>(emptyList())
        private set

    var notice by mutableStateOf<String?>(null)
        private set

    var noticeIsError by mutableStateOf(false)
        private set

    /** True once the person has left, so the screen says so instead of showing a stale group. */
    var left by mutableStateOf(false)
        private set

    val isOwner: Boolean get() = group?.myRole == "owner"

    fun load() {
        scope.launch {
            loading = true
            when (val result = api.group(groupId)) {
                is DataResult.Success -> {
                    group = result.value
                    clearNotice()
                    loadMembers()
                }
                is DataResult.Failure -> showError(result.error)
            }
            loading = false
        }
    }

    private fun loadMembers() {
        scope.launch {
            when (val result = api.members(groupId)) {
                is DataResult.Success -> members = GroupsFormat.sortMembers(result.value.items)
                is DataResult.Failure -> showError(result.error)
            }
        }
    }

    fun leave() {
        if (busy) return
        val current = group
        if (current != null && current.myRole == "owner") {
            showMessage(
                "أنت مالك المجموعة: انقل الملكية أو احذف المجموعة قبل ما تغادر. " +
                    "الإصدار ده لسه مش فيه نقل ملكية ولا حذف.",
                isError = true,
            )
            return
        }
        scope.launch {
            busy = true
            when (val result = api.leave(groupId)) {
                is DataResult.Success -> {
                    left = true
                    clearNotice()
                }
                is DataResult.Failure -> showMessage(leaveFailureText(result.error), isError = true)
            }
            busy = false
        }
    }

    fun showMessage(text: String, isError: Boolean) {
        notice = text
        noticeIsError = isError
    }

    fun clearNotice() {
        notice = null
        noticeIsError = false
    }

    private fun showError(error: DataError) = showMessage(GroupsFormat.errorText(error), isError = true)

    companion object {

        fun leaveFailureText(error: DataError): String = when (error) {
            is DataError.Forbidden, is DataError.Conflict ->
                "مينفعش تغادر مجموعة أنت مالكها: انقل الملكية أو احذفها الأول"
            else -> GroupsFormat.errorText(error)
        }
    }
}
