package com.ramadanplus.ui.invite

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.AccountsApi
import com.ramadanplus.data.api.FriendsApi
import com.ramadanplus.data.api.GroupsApi
import com.ramadanplus.data.model.Group
import com.ramadanplus.data.model.PublicUser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * What each of the four screens holds while it is open.
 *
 * Plain classes rather than view models, the same choice `CommunitiesStore` makes: they need no
 * session, no factory and no lifecycle of their own, and the screens that build them are their only
 * owners. Each one keeps "still reading", "the read failed" and "here is the answer" apart, because
 * an empty list and a failed call are different screens and only one of them is the person's fault.
 */

/**
 * The person's own code, as the identity endpoints describe it.
 *
 * `GET /me/friend-code` is the route the contract names, but `GET /me` already answers the same
 * `friend_code` field, and this screen needs the name and the picture beside it - so it asks once,
 * for the whole profile, instead of twice.
 */
class MyCodeModel(
    private val accounts: AccountsApi,
    private val scope: CoroutineScope,
) {
    var loading by mutableStateOf(true)
        private set
    var failed by mutableStateOf<DataError?>(null)
        private set
    var displayName by mutableStateOf("")
        private set
    var username by mutableStateOf<String?>(null)
        private set
    var avatarUrl by mutableStateOf<String?>(null)
        private set
    var friendCode by mutableStateOf<String?>(null)
        private set

    fun load() {
        scope.launch {
            loading = true
            failed = null
            when (val answer = accounts.me()) {
                is DataResult.Success -> {
                    val user = answer.value.user
                    displayName = user.displayName
                    username = user.username?.takeIf { it.isNotBlank() }
                    avatarUrl = user.avatarUrl
                    friendCode = user.friendCode?.takeIf { it.isNotBlank() }
                    loading = false
                }
                is DataResult.Failure -> {
                    failed = answer.error
                    loading = false
                }
            }
        }
    }
}

/**
 * One group's invitation: its code, the link built from it, and the friends who could be added.
 *
 * The member list is what makes a friend row honest - somebody already in the group is drawn as
 * being in it rather than offered an invite the service would refuse.
 */
class InviteMembersModel(
    private val groups: GroupsApi,
    private val friendsApi: FriendsApi,
    private val groupId: String,
    private val scope: CoroutineScope,
) {
    var loading by mutableStateOf(true)
        private set
    var failed by mutableStateOf<DataError?>(null)
        private set
    var groupName by mutableStateOf("")
        private set
    var joinCode by mutableStateOf<String?>(null)
        private set
    var friends by mutableStateOf<List<PublicUser>>(emptyList())
        private set
    var memberIds by mutableStateOf<Set<String>>(emptySet())
        private set
    var busyIds by mutableStateOf<Set<String>>(emptySet())
        private set
    var invitedIds by mutableStateOf<Set<String>>(emptySet())
        private set

    /**
     * The people the service answered a `201` for without creating an invite.
     *
     * It drops an invite to somebody it does not count as a friend and answers `201` anyway, so this
     * is its own state and not an error: the row has to say nothing was sent rather than show the
     * word "sent" over an invite that does not exist.
     */
    var droppedIds by mutableStateOf<Set<String>>(emptySet())
        private set

    /** The last refusal, shown as a line above the list and cleared by the next attempt. */
    var actionError by mutableStateOf<DataError?>(null)
        private set

    /** The friends who are not in the group, so every row on the list can be acted on. */
    val invitable: List<PublicUser> get() = friends.filter { it.id !in memberIds }

    val inviteLink: String? get() = InviteFormat.inviteLink(joinCode)

    fun load() {
        scope.launch {
            loading = true
            failed = null
            when (val answer = groups.group(groupId)) {
                is DataResult.Success -> {
                    groupName = answer.value.name
                    joinCode = answer.value.joinCode?.takeIf { it.isNotBlank() }
                }
                is DataResult.Failure -> {
                    failed = answer.error
                    loading = false
                    return@launch
                }
            }
            // The roster and the friend list are read after the group because the roster is what
            // says which friends are already in: without it every row would offer a second invite.
            when (val roster = groups.members(groupId)) {
                is DataResult.Success -> memberIds = roster.value.items.map { it.userId }.toSet()
                is DataResult.Failure -> actionError = roster.error
            }
            when (val list = friendsApi.friends()) {
                is DataResult.Success -> friends = list.value.items
                is DataResult.Failure -> actionError = list.error
            }
            loading = false
        }
    }

    fun invite(userId: String) {
        if (userId in busyIds || userId in invitedIds) return
        scope.launch {
            busyIds = busyIds + userId
            actionError = null
            when (val answer = groups.invite(groupId, listOf(userId))) {
                // A 201 with an empty list means the service invited nobody: it drops an invite to
                // somebody it does not consider a friend without raising an error, so a success is
                // only a success when a name comes back in it.
                is DataResult.Success -> if (answer.value.sent) {
                    invitedIds = invitedIds + userId
                } else {
                    droppedIds = droppedIds + userId
                }
                is DataResult.Failure -> actionError = answer.error
            }
            busyIds = busyIds - userId
        }
    }

    fun clearError() {
        actionError = null
    }
}

/**
 * The groups a person could add to a community: the ones they own or admin.
 *
 * `GET /groups` answers the caller's groups with `my_role`, so the filter is the server's own answer
 * rather than a guess. Only the first page is read: the service pages at fifty, and a person who
 * manages more groups than that will see the first page, which is a limit worth saying out loud in
 * the report rather than pretending the list is whole.
 */
class AddGroupsModel(
    private val api: GroupsApi,
    private val scope: CoroutineScope,
) {
    var loading by mutableStateOf(true)
        private set
    var failed by mutableStateOf<DataError?>(null)
        private set
    var managed by mutableStateOf<List<Group>>(emptyList())
        private set
    var selection by mutableStateOf<Set<String>>(emptySet())
        private set

    fun load() {
        scope.launch {
            loading = true
            failed = null
            when (val answer = api.mine()) {
                is DataResult.Success -> managed = answer.value.items.filter { it.isManagedByMe() }
                is DataResult.Failure -> failed = answer.error
            }
            loading = false
        }
    }

    fun toggle(groupId: String) {
        selection = if (groupId in selection) selection - groupId else selection + groupId
    }

    fun clear() {
        selection = emptySet()
    }

    companion object {
        /** §37 G2: the reference's counter reads "٠/١٠٠", so a community holds a hundred groups. */
        const val LIMIT = 100
    }
}

/** §37 G3: the reference lists the groups you administer, which is owner or admin. */
private fun Group.isManagedByMe(): Boolean = myRole == "owner" || myRole == "admin"
