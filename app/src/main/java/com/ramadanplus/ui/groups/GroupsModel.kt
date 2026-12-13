package com.ramadanplus.ui.groups

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.core.design.ArabicText
import com.ramadanplus.data.api.ChatApi
import com.ramadanplus.data.api.FriendsApi
import com.ramadanplus.data.api.GroupsApi
import com.ramadanplus.data.api.MediaApi
import com.ramadanplus.data.model.Group
import com.ramadanplus.data.model.JoinOutcome
import com.ramadanplus.data.model.JoinRequest
import com.ramadanplus.data.model.GroupChallenge
import com.ramadanplus.data.model.GroupKhatma
import com.ramadanplus.data.model.AdminRights
import com.ramadanplus.data.model.GroupMember
import com.ramadanplus.data.model.GroupReminder
import com.ramadanplus.data.model.GroupStanding
import com.ramadanplus.data.model.PublicUser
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
    /** Only needed to put a picture on a group the moment it is created; null in the JVM tests. */
    private val media: MediaApi? = null,
    /**
     * The people a new group can be started with.
     *
     * Null in a test that does not open the picker, for the same reason [media] is: a groups test
     * should not have to stand up a friends fake to read a member count.
     */
    private val friendsApi: FriendsApi? = null,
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

    /** The friends the picker offers. Empty until [loadFriends] answers. */
    var friends by mutableStateOf<List<PublicUser>>(emptyList())
        private set

    /** True once the friends have been read, so an empty list reads as "nobody" not "not loaded". */
    var friendsLoaded by mutableStateOf(false)
        private set

    var friendsLoading by mutableStateOf(false)
        private set

    /** What the picker's search field holds. The list it leaves is [visibleFriends]. */
    var friendsQuery by mutableStateOf("")

    /** The friends as the search field leaves them: everyone while the field is empty. */
    val visibleFriends: List<PublicUser>
        get() = GroupsFormat.filterPeople(friends, friendsQuery)

    /**
     * Reads the people a new group can be started with.
     *
     * Only friends: the service refuses an invite to anyone else, so a picker that listed strangers
     * would be a list of names that cannot be added.
     */
    fun loadFriends() {
        val source = friendsApi ?: return
        if (friendsLoading) return
        scope.launch {
            friendsLoading = true
            when (val result = source.friends()) {
                is DataResult.Success -> {
                    friends = result.value.items
                    friendsLoaded = true
                    clearNotice()
                }
                is DataResult.Failure -> {
                    // A refused read leaves the list unread, never empty.
                    friendsLoaded = false
                    showError(result.error)
                }
            }
            friendsLoading = false
        }
    }

    /**
     * A group changed somewhere else: the list row is stale until it is read again.
     *
     * The list is the one place that holds every group, so this is where a rename, a new member
     * count or a group the person was removed from is picked up even when the group screen was
     * never opened.
     */
    fun onGroupUpdate() {
        refresh()
    }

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

    /**
     * Creates a group, with its picture if one was chosen before the button was pressed.
     *
     * The prompt asks for a group made with a name, a picture and a join code in one step. The
     * picture used to be settable only from the group's own screen afterwards, so a person who made
     * three groups had three identical rows until they went into each one. The upload runs after the
     * group exists because the server keys the picture to a group id; a picture that fails leaves the
     * group created and says so, which is the honest order - the group is real either way.
     */
    fun create(
        name: String,
        description: String?,
        avatarBytes: ByteArray? = null,
        avatarMime: String? = null,
        /**
         * The people chosen in the picker, invited once the group exists.
         *
         * The service creates a group from its name alone, so the chosen members are a second call
         * made as soon as there is a group id to send it to. A failed invite leaves the group
         * created and says so: the group is real either way, and pretending otherwise would have
         * the person make it again.
         */
        inviteUserIds: List<String> = emptyList(),
    ) {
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
                    var line: String? = null
                    var failed = false
                    if (avatarBytes != null) {
                        val uploader = media
                        val saved = if (uploader == null) {
                            false
                        } else {
                            when (uploadGroupAvatar(uploader, api, result.value.id, avatarBytes, avatarMime, null)) {
                                is DataResult.Success -> true
                                is DataResult.Failure -> false
                            }
                        }
                        line = if (saved) {
                            "المجموعة اتأنشت وصورتها اتحفظت."
                        } else {
                            "المجموعة اتأنشت، بس الصورة مش اتحفظت. تقدر تحطها من جوه المجموعة."
                        }
                        failed = !saved
                    }
                    val wanted = inviteUserIds.distinct()
                    if (wanted.isNotEmpty()) {
                        val inviteLine = when (val invited = api.invite(result.value.id, wanted)) {
                            is DataResult.Success -> {
                                val sent = invited.value.created.size
                                if (sent == 0) {
                                    failed = true
                                    "المجموعة اتعملت، بس الدعوات ما اتبعتتش. الخدمة بتبعت دعوة للأصدقاء بس."
                                } else {
                                    "المجموعة اتعملت واتبعتت " + ArabicText.digits(sent) + " دعوة."
                                }
                            }
                            is DataResult.Failure -> {
                                failed = true
                                "المجموعة اتعملت، بس الدعوات ما اتبعتتش: " +
                                    GroupDetailModel.inviteFailureText(invited.error)
                            }
                        }
                        line = if (line == null) inviteLine else line + " " + inviteLine
                    }
                    if (line != null) showMessage(line, failed)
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
                is DataResult.Success -> when (val outcome = result.value) {
                    is JoinOutcome.Joined -> {
                        clearNotice()
                        refresh()
                        onJoined(outcome.group)
                    }
                    // The group files requests, so nothing was joined: say the request is waiting
                    // instead of opening a group the person is not in yet.
                    is JoinOutcome.Pending -> showMessage(
                        "طلبك وصل. المجموعة دي بتوافق على الطلبات، فهيستنى موافقتهم.",
                        isError = false,
                    )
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
    /**
     * Only the invite picker reads this, and only to list the people who can be invited at all.
     * Null in a test that does not exercise invites, so a groups test never needs a friends fake.
     */
    private val friends: FriendsApi? = null,
    /** Only the group picture reads this; null in a test that does not exercise pictures. */
    private val media: MediaApi? = null,
    /**
     * Only the notifications row reads this, and only to read and flip this account's mute on the
     * group's conversation. Null in a test that does not exercise it.
     */
    private val chat: ChatApi? = null,
) {

    var loading by mutableStateOf(false)
        private set

    var busy by mutableStateOf(false)
        private set

    var group by mutableStateOf<Group?>(null)
        private set

    var members by mutableStateOf<List<GroupMember>>(emptyList())
        private set

    /** Who is waiting to be let in, oldest first. Empty until [loadJoinRequests] answers. */
    var joinRequests by mutableStateOf<List<JoinRequest>>(emptyList())
        private set

    /** True once the queue has been read, so an empty list reads as "nobody" not "not loaded". */
    var joinRequestsLoaded by mutableStateOf(false)
        private set

    var requestsBusy by mutableStateOf(false)
        private set

    /** What the member search field holds. The roster it leaves is [visibleMembers]. */
    var memberQuery by mutableStateOf("")

    /** The roster as the search field leaves it: everyone while the field is empty. */
    val visibleMembers: List<GroupMember>
        get() = GroupsFormat.filterMembers(members, memberQuery)

    var notice by mutableStateOf<String?>(null)
        private set

    var noticeIsError by mutableStateOf(false)
        private set

    /** True once the person has left, so the screen says so instead of showing a stale group. */
    var left by mutableStateOf(false)
        private set

    /**
     * True when somebody else took this person out of the group.
     *
     * It is not the same fact as [left]: leaving is something they did, being removed is something
     * that happened to them, and a screen that says "غادرت المجموعة" to someone who was removed is
     * telling them they made a choice they did not make.
     */
    var removed by mutableStateOf(false)
        private set

    /** True once the owner deleted the group: the screen says so and the group is gone. */
    var deleted by mutableStateOf(false)
        private set

    /** The shared board, as the server ordered it. */
    var standings by mutableStateOf<List<GroupStanding>>(emptyList())
        private set

    /** The group's challenges. Empty is also what a service without the list route answers. */
    var challenges by mutableStateOf<List<GroupChallenge>>(emptyList())
        private set

    /** The challenge whose participant progress is open, if any. */
    var openChallenge by mutableStateOf<GroupChallenge?>(null)
        private set

    /** The group's khatma, or null when nobody started one. */
    var khatma by mutableStateOf<GroupKhatma?>(null)
        private set

    /** Reminders set from this phone in this session; the service has no list route for them. */
    var reminders by mutableStateOf<List<GroupReminder>>(emptyList())
        private set

    /** The friends who can be invited, loaded when the invite picker opens. */
    var invitable by mutableStateOf<List<PublicUser>>(emptyList())
        private set

    /** True once the invite list has been read, so an empty list reads as "nobody" not "not read". */
    var invitableLoaded by mutableStateOf(false)
        private set

    var loadingInvitable by mutableStateOf(false)
        private set

    val isOwner: Boolean get() = group?.myRole == "owner"

    /** An owner or an admin: the two roles the server lets run the group's shared things. */
    val canManage: Boolean get() = group?.myRole == "owner" || group?.myRole == "admin"

    /** True while a group picture is uploading, so the buttons do not fire twice. */
    var avatarBusy by mutableStateOf(false)
        private set

    /**
     * May this caller edit the group's info, the way the server decides it?
     *
     * The owner always may; an admin may while holding can_edit_info; a plain member may while the
     * group's members_can_edit_info is on. The screen draws the controls from this rather than from
     * the role, because with the switches on by default a member really can edit the info and a
     * control hidden from them would be the app disagreeing with its own server.
     */
    val canEditInfo: Boolean
        get() = group?.let { g ->
            when (g.myRole) {
                "owner" -> true
                "admin" -> g.myPermissions?.canEditInfo ?: true
                else -> g.membersCanEditInfo
            }
        } == true

    /**
     * May this caller see and answer the join queue, by the same rule the server enforces.
     *
     * The server resolves the precedence and this only reads it: owner, an admin whose rights say
     * can_add_members, or a member while the group's members_can_add_members switch is on.
     */
    val canApproveJoinRequests: Boolean
        get() = group?.let { g ->
            when (g.myRole) {
                "owner" -> true
                "admin" -> g.myPermissions?.canAddMembers ?: true
                else -> g.membersCanAddMembers
            }
        } == true

    /**
     * What a `group.update` event from another phone means for this screen.
     *
     * The event carries no rendered text, so nothing is drawn from it: each kind names the part of
     * the group that changed and that part is read again. A kind this build does not know is
     * dropped, because the database is the record and the next load has it anyway.
     *
     * `member_left` is the one that can be about this person. The model does not know its own user
     * id, so it does not guess from the payload: it reloads, and a `not_found` answer is the
     * server saying this account is no longer a member. That is the same answer whether the person
     * was removed or left on another device, and it is the state the screen has to draw.
     */
    fun onGroupUpdate(kind: String, userId: String?) {
        when (kind) {
            "renamed" -> load()
            "member_joined" -> {
                loadMembers()
                // The count on the group row moved too, and so did the roster the switch screen reads.
                load()
            }
            "member_left" -> {
                scope.launch {
                    when (val result = api.group(groupId)) {
                        is DataResult.Success -> {
                            group = result.value
                            loadMembers()
                        }
                        is DataResult.Failure ->
                            // No longer a member: the group is not readable, so it is not drawn.
                            if (result.error is DataError.NotFound) removedFromGroup() else showError(result.error)
                    }
                }
            }
            "challenge_created" -> loadChallenges()
            "khatma_started" -> loadKhatma()
            else -> Unit
        }
    }

    /** This account is no longer in the group: stop drawing it, and say so. */
    private fun removedFromGroup() {
        removed = true
        members = emptyList()
        joinRequests = emptyList()
        joinRequestsLoaded = false
        clearNotice()
    }

    fun loadJoinRequests() {
        if (!canApproveJoinRequests) return
        scope.launch {
            requestsBusy = true
            when (val result = api.joinRequests(groupId)) {
                is DataResult.Success -> {
                    joinRequests = result.value
                    joinRequestsLoaded = true
                }
                is DataResult.Failure -> {
                    // A refused read leaves the queue unread, never empty: an empty queue and a
                    // queue nobody could read are different facts.
                    joinRequestsLoaded = false
                    showMessage(requestsFailureText(result.error), isError = true)
                }
            }
            requestsBusy = false
        }
    }

    fun approveRequest(request: JoinRequest) =
        answerRequest(request, refreshGroup = true) { api.approveJoinRequest(groupId, request.id) }

    fun rejectRequest(request: JoinRequest) =
        answerRequest(request, refreshGroup = false) { api.rejectJoinRequest(groupId, request.id) }

    private fun answerRequest(
        request: JoinRequest,
        refreshGroup: Boolean,
        call: suspend () -> DataResult<Unit>,
    ) {
        if (requestsBusy) return
        scope.launch {
            requestsBusy = true
            when (val result = call()) {
                is DataResult.Success -> {
                    clearNotice()
                    // The row goes as soon as the server has answered it, so the same request is
                    // never answered twice from a stale list.
                    joinRequests = joinRequests.filterNot { it.id == request.id }
                    // The member count on the group row moved, so it is read again. `load` is the
                    // detail screen's own reload; nothing here assumes a second method exists.
                    if (refreshGroup) load()
                    loadJoinRequests()
                }
                is DataResult.Failure -> showMessage(requestsFailureText(result.error), isError = true)
            }
            requestsBusy = false
        }
    }

    private fun requestsFailureText(error: DataError): String = when (error) {
        is DataError.Conflict -> "الطلب ده اترد عليه خلاص، حدّث القايمة"
        is DataError.Forbidden -> "مالكش صلاحية الموافقة على الطلبات"
        is DataError.NotFound -> "الطلب مش موجود، يمكن صاحبه سحبه"
        else -> GroupsFormat.errorText(error)
    }

    /** May this caller add people, by the same rule the server enforces. */
    val canAddMembers: Boolean
        get() = group?.let { g ->
            when (g.myRole) {
                "owner" -> true
                "admin" -> g.myPermissions?.canAddMembers ?: true
                else -> g.membersCanAddMembers
            }
        } == true

    /**
     * May this caller rotate the invite code, the same way the server decides it.
     *
     * The switch defaults off, which is the one default that differs: the link stays an admin thing
     * until the owner opens it up, exactly as it is in WhatsApp.
     */
    val canUseInviteLink: Boolean
        get() = group?.let { g ->
            when (g.myRole) {
                "owner" -> true
                "admin" -> g.myPermissions?.canInviteByLink ?: true
                else -> g.membersCanInviteByLink
            }
        } == true

    /**
     * The switches are the owner's, or an admin's who holds can_edit_info.
     *
     * A plain member never gets them, even when members_can_edit_info is on: the server refuses
     * that with a 403 of its own, and a control that can only fail is not drawn.
     */
    val canChangeSwitches: Boolean
        get() = group?.let { it.myRole == "owner" || (it.myRole == "admin" && (it.myPermissions?.canEditInfo ?: true)) } == true

    /** True while a switch is being written, so a second tap cannot race the first. */
    var switchesBusy by mutableStateOf(false)
        private set

    /** Writes one member switch. The screen reads the group back from the server's answer. */
    fun setMemberSwitch(
        send: Boolean? = null,
        editInfo: Boolean? = null,
        addMembers: Boolean? = null,
        inviteByLink: Boolean? = null,
    ) {
        if (!canChangeSwitches) {
            showMessage("مالكش صلاحية تغيير صلاحيات المجموعة", isError = true)
            return
        }
        scope.launch {
            switchesBusy = true
            when (val result = api.setMemberSwitches(groupId, send, editInfo, addMembers, inviteByLink)) {
                is DataResult.Success -> group = result.value
                is DataResult.Failure -> showMessage(switchesFailureText(result.error), isError = true)
            }
            switchesBusy = false
        }
    }

    /**
     * Sets the group's disappearing-message timer.
     *
     * Gated on the right the server checks - the owner, or an admin with can_edit_info - and not on
     * the switch-changing right: turning a timer on is editing the group's info, not its rules about
     * who may post. Only the four accepted values are ever sent.
     */
    fun setDisappearing(seconds: Int) {
        if (!canEditInfo) {
            showMessage("مالكش صلاحية تعديل معلومات المجموعة", isError = true)
            return
        }
        scope.launch {
            switchesBusy = true
            when (val result = api.setDisappearing(groupId, seconds)) {
                is DataResult.Success -> group = result.value
                is DataResult.Failure -> showMessage(switchesFailureText(result.error), isError = true)
            }
            switchesBusy = false
        }
    }

    /**
     * Turns the join queue on or off.
     *
     * Not one of the four member switches: it is the group's own rule about how people get in, so it
     * is offered to whoever may change the group's settings and never to a plain member.
     */
    fun setJoinRequests(enabled: Boolean) {
        if (!canChangeSwitches) {
            showMessage("مالكش صلاحية تغيير إعدادات المجموعة", isError = true)
            return
        }
        scope.launch {
            switchesBusy = true
            when (val result = api.setJoinRequests(groupId, enabled)) {
                is DataResult.Success -> group = result.value
                is DataResult.Failure -> showMessage(switchesFailureText(result.error), isError = true)
            }
            switchesBusy = false
        }
    }

    /** The owner gives one admin their four rights, or takes them away. */
    fun setAdminRights(member: GroupMember, rights: AdminRights) {
        if (!isOwner) {
            showMessage("المالك بس هو اللي بيحدد صلاحيات المشرفين", isError = true)
            return
        }
        scope.launch {
            switchesBusy = true
            when (val result = api.setMemberRole(groupId, member.userId, "admin", rights)) {
                is DataResult.Success -> {
                    // Read back for the same reason: what the server stored is the truth, and this
                    // copy could differ from it the moment the two disagree.
                    loadMembers()
                }
                is DataResult.Failure -> showMessage(switchesFailureText(result.error), isError = true)
            }
            switchesBusy = false
        }
    }

    /** True while the join code is being rotated, so the button does not fire twice. */
    var resetBusy by mutableStateOf(false)
        private set

    /**
     * Rotates the group's join code. The old code stops working the moment the service answers, so
     * the screen confirms first and the notice says what happened afterwards.
     */
    fun resetJoinCode() {
        if (!canManage) {
            showMessage("مالكش صلاحية تغيير كود الانضمام", isError = true)
            return
        }
        scope.launch {
            resetBusy = true
            when (val result = api.resetInviteCode(groupId)) {
                is DataResult.Success -> {
                    group = group?.copy(joinCode = result.value.joinCode)
                    showMessage("الكود القديم بقى مش شغّال. الكود الجديد جاهز.", isError = false)
                }
                is DataResult.Failure -> showMessage(resetCodeFailureText(result.error), isError = true)
            }
            resetBusy = false
        }
    }

    /** True while a description change is in flight, so the button does not fire twice. */
    var descriptionBusy by mutableStateOf(false)
        private set

    /**
     * Sets the group's description, or clears it when the field is left empty.
     *
     * The call goes out on the route the name uses, carrying the `description` key the create call
     * already posts. A stale role must not be able to write, so the server's refusal is read and
     * repeated rather than assumed away by the screen having drawn the control.
     */
    fun saveDescription(text: String) {
        val current = group ?: return
        if (!canManage) {
            showMessage("مالكش صلاحية تغيير وصف المجموعة", isError = true)
            return
        }
        // Empty means "remove it", which the contract spells as an empty string.
        val wanted = text.trim()
        if (wanted.length > DESCRIPTION_MAX) {
            showMessage("الوصف أطول من $DESCRIPTION_MAX حرف.", isError = true)
            return
        }
        if (wanted == current.description.orEmpty()) return
        scope.launch {
            descriptionBusy = true
            when (val result = api.setDescription(groupId, wanted)) {
                is DataResult.Success -> {
                    group = result.value
                    showMessage(
                        if (wanted.isEmpty()) "وصف المجموعة اتشال." else "وصف المجموعة اتحدّث.",
                        isError = false,
                    )
                }
                is DataResult.Failure -> showMessage(descriptionFailureText(result.error), isError = true)
            }
            descriptionBusy = false
        }
    }

    /**
     * Sets the group's picture, in the order that cannot lose the old one: upload, patch the id in,
     * then delete the old file. The server refuses this for anyone but an owner or an admin, and the
     * screen only draws the control for them - the refusal is still read, because the server is the
     * authority and a stale role must not be able to overwrite anything.
     */
    fun changeAvatar(bytes: ByteArray, declaredMime: String?) {
        if (media == null) return
        com.ramadanplus.ui.media.AvatarRules.problem(bytes, declaredMime)?.let { problem ->
            showMessage(problem, isError = true)
            return
        }
        scope.launch {
            avatarBusy = true
            val saved = uploadAndSetAvatar(groupId, bytes, declaredMime, previousUrl = group?.avatarUrl)
            avatarBusy = false
            if (saved) showMessage("صورة المجموعة اتغيرت.", isError = false)
        }
    }

    /**
     * Uploads the bytes, sets them on the group, then deletes the file they replace.
     *
     * The order matters: uploading first and patching the id in means a failed upload leaves the old
     * picture in place, and the delete only runs once the server has accepted the new one. Used both
     * when a picture is chosen while creating a group and when it is changed later, so the two paths
     * cannot behave differently.
     */
    private suspend fun uploadAndSetAvatar(
        forGroupId: String,
        bytes: ByteArray,
        declaredMime: String?,
        previousUrl: String?,
    ): Boolean {
        val uploader = media ?: return false
        com.ramadanplus.ui.media.AvatarRules.problem(bytes, declaredMime)?.let { problem ->
            showMessage(problem, isError = true)
            return false
        }
        return when (val saved = uploadGroupAvatar(uploader, api, forGroupId, bytes, declaredMime, previousUrl)) {
            is DataResult.Success -> {
                if (forGroupId == groupId) group = saved.value
                true
            }
            is DataResult.Failure -> {
                showMessage(
                    com.ramadanplus.data.media.MediaQuota.arabicFor(saved.error)
                        ?: "مش قادر أحفظ صورة المجموعة. جرّب تاني.",
                    isError = true,
                )
                false
            }
        }
    }

    /** Removes the group's picture, then the file behind it. */
    fun removeAvatar() {
        val uploader = media ?: return
        val previous = com.ramadanplus.ui.media.mediaIdFromUrl(group?.avatarUrl)
        scope.launch {
            avatarBusy = true
            when (val saved = api.setAvatar(groupId, null)) {
                is DataResult.Success -> {
                    group = saved.value
                    avatarBusy = false
                    showMessage("صورة المجموعة اتشالت.", isError = false)
                    previous?.let { uploader.delete(it) }
                }
                is DataResult.Failure -> {
                    avatarBusy = false
                    showMessage("مش قادر أشيل صورة المجموعة. جرّب تاني.", isError = true)
                }
            }
        }
    }

    // --- notifications, and the group's name ---------------------------------------------

    /** This account's mute on the group's conversation, as the chat settings have it. */
    var muted by mutableStateOf(false)
        private set

    /** True once the mute was read, so the switch is not drawn as "off" before anybody knows. */
    var notificationsLoaded by mutableStateOf(false)
        private set

    var notificationsBusy by mutableStateOf(false)
        private set

    /**
     * Reads the group conversation's mute.
     *
     * The mute lives on the conversation, not on the group, because the chat owns it - so this reads
     * the conversation the group carries rather than inventing a second place to store it. A refused
     * read leaves [notificationsLoaded] false and the row says nothing it does not know.
     */
    fun loadNotifications() {
        val source = chat ?: return
        val conversationId = group?.conversationId
        if (conversationId.isNullOrBlank() || notificationsLoaded || notificationsBusy) return
        scope.launch {
            notificationsBusy = true
            when (val result = source.conversation(conversationId)) {
                is DataResult.Success -> {
                    muted = result.value.muted
                    notificationsLoaded = true
                }
                is DataResult.Failure -> Unit
            }
            notificationsBusy = false
        }
    }

    /** Flips the group conversation's mute. The answer is the server's, not the tap's. */
    // Not `setMuted`: the `muted` property already generates that JVM setter, and the two clash.
    fun changeMuted(on: Boolean) {
        val source = chat ?: return
        val conversationId = group?.conversationId ?: return
        if (notificationsBusy) return
        scope.launch {
            notificationsBusy = true
            when (val result = source.setSettings(conversationId, muted = on)) {
                is DataResult.Success -> {
                    muted = result.value.muted
                    notificationsLoaded = true
                }
                is DataResult.Failure -> showMessage(notificationsFailureText(result.error), isError = true)
            }
            notificationsBusy = false
        }
    }

    var renameBusy by mutableStateOf(false)
        private set

    /**
     * Renames the group. The server's answer is read back rather than patched in, for the same
     * reason every other write here is: the row the server stores is the truth.
     */
    fun rename(newName: String) {
        val wanted = newName.trim()
        if (wanted.isEmpty()) {
            showMessage("اكتب اسم المجموعة", isError = true)
            return
        }
        if (wanted.length > NAME_MAX) {
            showMessage("الاسم أطول من $NAME_MAX حرف.", isError = true)
            return
        }
        if (wanted == group?.name) return
        if (!canEditInfo) {
            showMessage("مالكش صلاحية تعديل معلومات المجموعة", isError = true)
            return
        }
        if (renameBusy) return
        scope.launch {
            renameBusy = true
            when (val result = api.rename(groupId, wanted)) {
                is DataResult.Success -> {
                    group = result.value
                    showMessage("اسم المجموعة اتغيّر.", isError = false)
                }
                is DataResult.Failure -> showMessage(renameFailureText(result.error), isError = true)
            }
            renameBusy = false
        }
    }

    fun load() {
        scope.launch {
            loading = true
            when (val result = api.group(groupId)) {
                is DataResult.Success -> {
                    group = result.value
                    clearNotice()
                    loadNotifications()
                    loadMembers()
                    loadBoard()
                    loadChallenges()
                    loadKhatma()
                    loadJoinRequests()
                }
                is DataResult.Failure -> showError(result.error)
            }
            loading = false
        }
    }

    fun reload() {
        load()
    }

    fun loadBoard() {
        scope.launch {
            when (val result = api.leaderboard(groupId)) {
                is DataResult.Success -> standings = result.value
                is DataResult.Failure -> showError(result.error)
            }
        }
    }

    fun loadChallenges() {
        scope.launch {
            when (val result = api.challenges(groupId)) {
                is DataResult.Success -> challenges = result.value
                // A service without the list route answers 404. That is "no challenges here",
                // not an error line on a screen that otherwise loaded fine.
                is DataResult.Failure -> challenges = if (result.error is DataError.NotFound) emptyList() else challenges
            }
        }
    }

    fun loadKhatma() {
        scope.launch {
            when (val result = api.khatma(groupId)) {
                is DataResult.Success -> khatma = result.value
                is DataResult.Failure -> showError(result.error)
            }
        }
    }

    /**
     * The owner deletes the group. There is no transfer endpoint, so this is the only way out for
     * an owner who does not want the group any more, and the screen asks before it is called.
     */
    fun deleteGroup(onDeleted: () -> Unit = {}) {
        if (busy) return
        if (!isOwner) {
            showMessage("المالك بس هو اللي يقدر يحذف المجموعة", isError = true)
            return
        }
        scope.launch {
            busy = true
            when (val result = api.delete(groupId)) {
                is DataResult.Success -> {
                    deleted = true
                    group = null
                    members = emptyList()
                    standings = emptyList()
                    challenges = emptyList()
                    khatma = null
                    clearNotice()
                    onDeleted()
                }
                is DataResult.Failure -> showMessage(deleteFailureText(result.error), isError = true)
            }
            busy = false
        }
    }

    /** Owner or admin removes somebody else. The owner is never removable, and neither is an admin to an admin. */
    fun kick(member: GroupMember) {
        if (busy) return
        val myRole = group?.myRole
        if (myRole != "owner" && myRole != "admin") {
            showMessage("مالكش صلاحية تشيل حد من المجموعة", isError = true)
            return
        }
        if (member.role == "owner") {
            showMessage("مينفعش تشيل مالك المجموعة", isError = true)
            return
        }
        if (member.role == "admin" && myRole != "owner") {
            showMessage("المشرف مينفعش يشيل مشرف تاني؛ المالك بس", isError = true)
            return
        }
        scope.launch {
            busy = true
            when (val result = api.kick(groupId, member.userId)) {
                is DataResult.Success -> {
                    members = members.filterNot { it.userId == member.userId }
                    group = group?.copy(memberCount = members.size)
                    clearNotice()
                    loadBoard()
                }
                is DataResult.Failure -> showMessage(kickFailureText(result.error), isError = true)
            }
            busy = false
        }
    }

    /** The owner makes somebody an admin, or takes the admin role away again. */
    fun setRole(member: GroupMember, role: String) {
        if (busy) return
        if (!isOwner) {
            showMessage("المالك بس هو اللي يغيّر الأدوار", isError = true)
            return
        }
        if (member.role == "owner") {
            showMessage("دور المالك مش بيتغيّر", isError = true)
            return
        }
        if (role != "admin" && role != "member") return
        scope.launch {
            busy = true
            when (val result = api.setMemberRole(groupId, member.userId, role)) {
                is DataResult.Success -> {
                    // The roster is read again rather than patched: a promotion that named no rights
                    // grants all four on the server, and copying only the role here would leave the
                    // new admin showing no rights at all.
                    clearNotice()
                    loadMembers()
                }
                is DataResult.Failure -> showMessage(GroupsFormat.errorText(result.error), isError = true)
            }
            busy = false
        }
    }

    fun loadInvitable() {
        val source = friends ?: return
        if (loadingInvitable) return
        scope.launch {
            loadingInvitable = true
            when (val result = source.friends()) {
                is DataResult.Success -> {
                    val inGroup = members.map { it.userId }.toSet()
                    invitable = result.value.items.filterNot { it.id in inGroup }
                    invitableLoaded = true
                }
                is DataResult.Failure -> {
                    invitableLoaded = false
                    showMessage(GroupsFormat.errorText(result.error), isError = true)
                }
            }
            loadingInvitable = false
        }
    }

    /**
     * Invites the chosen friends. The service is all-or-nothing: a `201` means every named person
     * was invited, so a success with an empty list is the only case that has to be reported as
     * "not sent", and it is reported as that rather than as a success.
     */
    fun invite(userIds: List<String>) {
        if (busy) return
        val wanted = userIds.distinct()
        if (wanted.isEmpty()) {
            showMessage("اختار صديق واحد على الأقل", isError = true)
            return
        }
        scope.launch {
            busy = true
            when (val result = api.invite(groupId, wanted)) {
                is DataResult.Success -> {
                    val sent = result.value.created.size
                    showMessage(
                        if (sent == 0) {
                            "الدعوة ما اتبعتتش. الخدمة بتبعت دعوة للأصدقاء بس."
                        } else {
                            "اتبعتت الدعوة لـ ${ArabicText.digits(sent)} من اختيارك."
                        },
                        isError = sent == 0,
                    )
                }
                is DataResult.Failure -> showMessage(inviteFailureText(result.error), isError = true)
            }
            busy = false
        }
    }

    fun createChallenge(title: String, targetType: String, targetValue: Int, days: Int) {
        if (busy) return
        val cleanTitle = title.trim()
        if (cleanTitle.length < 2) {
            showMessage("اكتب اسم التحدي (حرفين على الأقل)", isError = true)
            return
        }
        if (targetValue < 1) {
            showMessage("حدّد هدف أكبر من صفر", isError = true)
            return
        }
        val span = days.coerceIn(1, 30)
        scope.launch {
            busy = true
            val startsAt = GroupsFormat.isoNow()
            val endsAt = GroupsFormat.isoInDays(span)
            when (val result = api.createChallenge(groupId, cleanTitle, null, targetType, targetValue, startsAt, endsAt)) {
                is DataResult.Success -> {
                    challenges = challenges + result.value
                    clearNotice()
                }
                is DataResult.Failure -> showMessage(challengeFailureText(result.error), isError = true)
            }
            busy = false
        }
    }

    fun joinChallenge(challenge: GroupChallenge) {
        if (busy) return
        scope.launch {
            busy = true
            when (val result = api.joinChallenge(challenge.id)) {
                is DataResult.Success -> {
                    clearNotice()
                    openChallenge(challenge)
                    loadChallenges()
                }
                is DataResult.Failure -> showMessage(GroupsFormat.errorText(result.error), isError = true)
            }
            busy = false
        }
    }

    fun openChallenge(challenge: GroupChallenge) {
        scope.launch {
            when (val result = api.challenge(challenge.id)) {
                is DataResult.Success -> openChallenge = result.value
                is DataResult.Failure -> showMessage(GroupsFormat.errorText(result.error), isError = true)
            }
        }
    }

    fun closeChallenge() {
        openChallenge = null
    }

    fun startKhatma() {
        if (busy) return
        if (!canManage) {
            showMessage("المالك أو المشرف هو اللي يبدأ الختمة", isError = true)
            return
        }
        scope.launch {
            busy = true
            when (val result = api.startKhatma(groupId)) {
                is DataResult.Success -> {
                    khatma = result.value
                    clearNotice()
                }
                is DataResult.Failure -> showMessage(GroupsFormat.errorText(result.error), isError = true)
            }
            busy = false
        }
    }

    fun reportPages(pages: Int) {
        if (busy) return
        if (pages < 0) {
            showMessage("عدد الصفحات مش بيبقى بالسالب", isError = true)
            return
        }
        scope.launch {
            busy = true
            when (val result = api.reportKhatmaPages(groupId, pages)) {
                is DataResult.Success -> {
                    khatma = result.value
                    clearNotice()
                }
                is DataResult.Failure -> showMessage(GroupsFormat.errorText(result.error), isError = true)
            }
            busy = false
        }
    }

    fun remind(text: String, hoursAhead: Int, daily: Boolean = false) {
        if (busy) return
        if (!canManage) {
            showMessage("المالك أو المشرف هو اللي يكتب تذكير للمجموعة", isError = true)
            return
        }
        val clean = text.trim()
        if (clean.isEmpty()) {
            showMessage("اكتب نص التذكير", isError = true)
            return
        }
        val hours = hoursAhead.coerceIn(1, 72)
        scope.launch {
            busy = true
            val rule = if (daily) GroupReminder.DAILY else GroupReminder.ONCE
            when (val result = api.remind(groupId, clean, GroupsFormat.isoInHours(hours), rule)) {
                is DataResult.Success -> {
                    reminders = reminders + result.value
                    clearNotice()
                }
                is DataResult.Failure -> showMessage(GroupsFormat.errorText(result.error), isError = true)
            }
            busy = false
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

        /** The service caps a group description at 300 characters and refuses anything longer. */
        const val DESCRIPTION_MAX = 300

        /** Skin §27 N5 and the service both cap a group's name at 100 characters. */
        const val NAME_MAX = 100

        fun renameFailureText(error: DataError): String = when (error) {
            is DataError.Forbidden -> "المالك أو المشرف هو اللي يغيّر اسم المجموعة"
            is DataError.NotFound -> "المجموعة مش موجودة أصلاً"
            is DataError.Validation -> "الخدمة ما قبلتش الاسم بالشكل ده"
            else -> GroupsFormat.errorText(error)
        }

        fun notificationsFailureText(error: DataError): String = when (error) {
            is DataError.NotConfigured -> "إشعارات المجموعة محتاجة السيرفر، والنسخة دي مش متظبطة عليه"
            else -> GroupsFormat.errorText(error)
        }

        fun leaveFailureText(error: DataError): String = when (error) {
            is DataError.Forbidden, is DataError.Conflict ->
                "مينفعش تغادر مجموعة أنت مالكها: انقل الملكية أو احذفها الأول"
            else -> GroupsFormat.errorText(error)
        }

        fun switchesFailureText(error: DataError): String = when (error) {
            is DataError.Forbidden -> "المالك أو المشرف هو اللي يغيّر صلاحيات المجموعة"
            is DataError.NotFound -> "المجموعة مش موجودة أصلاً"
            is DataError.Validation -> "الخدمة ما قبلتش الصلاحية بالشكل ده"
            else -> GroupsFormat.errorText(error)
        }

        fun resetCodeFailureText(error: DataError): String = when (error) {
            is DataError.Forbidden -> "المالك أو المشرف هو اللي يغيّر كود الانضمام"
            is DataError.NotFound -> "المجموعة مش موجودة أصلاً"
            else -> GroupsFormat.errorText(error)
        }

        fun descriptionFailureText(error: DataError): String = when (error) {
            is DataError.Forbidden -> "المالك أو المشرف هو اللي يعدّل وصف المجموعة"
            is DataError.NotFound -> "المجموعة مش موجودة أصلاً"
            is DataError.Validation -> "الخدمة ما قبلتش الوصف بالشكل ده"
            else -> GroupsFormat.errorText(error)
        }

        fun deleteFailureText(error: DataError): String = when (error) {
            is DataError.Forbidden -> "المالك بس هو اللي يقدر يحذف المجموعة"
            is DataError.NotFound -> "المجموعة مش موجودة أصلاً"
            else -> GroupsFormat.errorText(error)
        }

        fun kickFailureText(error: DataError): String = when (error) {
            is DataError.Forbidden -> "مينفعش تشيل العضو ده: المالك مش بيتشال، والمشرف بيشيله المالك بس"
            is DataError.NotFound -> "العضو ده مش في المجموعة"
            else -> GroupsFormat.errorText(error)
        }

        fun inviteFailureText(error: DataError): String = when (error) {
            is DataError.Forbidden -> "الأصدقاء بس اللي ينفع تدعوهم للمجموعة"
            is DataError.Conflict -> "واحد من اللي اخترتهم عضو بالفعل أو عنده دعوة معلقة"
            is DataError.Validation -> "اختار صديق واحد على الأقل"
            else -> GroupsFormat.errorText(error)
        }

        fun challengeFailureText(error: DataError): String = when (error) {
            is DataError.Forbidden -> "المالك أو المشرف هو اللي يبدأ تحدّي"
            is DataError.Validation -> "راجع اسم التحدي وهدفه"
            else -> GroupsFormat.errorText(error)
        }
    }
}

/**
 * Uploads a picture and sets it on a group, deleting the file it replaces.
 *
 * One function for the two places a group picture comes from - the create form and the group's own
 * screen - so the order (upload, patch, then delete) and the cleanup on failure cannot drift apart.
 * A failed upload leaves the old picture alone; a failed patch deletes the file it just uploaded so
 * nothing is orphaned.
 */
internal suspend fun uploadGroupAvatar(
    media: MediaApi,
    api: GroupsApi,
    groupId: String,
    bytes: ByteArray,
    declaredMime: String?,
    previousUrl: String?,
): DataResult<Group> {
    val uploaded = when (
        val answer = media.upload(
            kind = com.ramadanplus.data.media.MediaTypes.IMAGE,
            mimeType = com.ramadanplus.data.media.MediaTypes.sniff(bytes) ?: "image/jpeg",
            fileName = com.ramadanplus.ui.media.AvatarRules.fileNameFor(bytes),
            bytes = bytes,
        )
    ) {
        is DataResult.Success -> answer.value
        is DataResult.Failure -> return DataResult.Failure(answer.error)
    }
    val previous = com.ramadanplus.ui.media.mediaIdFromUrl(previousUrl)
    return when (val saved = api.setAvatar(groupId, uploaded.id)) {
        is DataResult.Success -> {
            previous?.takeIf { it != uploaded.id }?.let { media.delete(it) }
            DataResult.Success(saved.value)
        }
        is DataResult.Failure -> {
            media.delete(uploaded.id)
            DataResult.Failure(saved.error)
        }
    }
}
