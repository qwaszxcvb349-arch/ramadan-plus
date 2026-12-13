package com.ramadanplus.ui.groups

import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.GroupsApi
import com.ramadanplus.data.fake.InMemoryBackend
import com.ramadanplus.data.model.Group
import com.ramadanplus.data.model.JoinOutcome
import com.ramadanplus.data.model.GroupMember
import com.ramadanplus.data.model.GroupRoleChange
import com.ramadanplus.data.model.InviteOutcome
import com.ramadanplus.data.model.Page
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The two group screens' behaviour, driven against the real [GroupsApi].
 *
 * The screens call [GroupsApi] and nothing else, so the contract's in-memory service is the test
 * double: these tests create groups, join them by code, read the members and leave, and assert what
 * the screens would draw afterwards - the list contents, the notice line, the join code, whether
 * the leave happened. A test that passes with the screen deleted would not be worth writing; these
 * assert the state the composables render, including the failure lines.
 */
class GroupsModelTest {

    private val backend = InMemoryBackend(clock = { 1_800_000_000_000L })
    private val groups = backend.groups
    private val scope = CoroutineScope(Dispatchers.Unconfined)

    /**
     * One account per test, signed in again on each call.
     *
     * These used to create a fresh account every time, so a test that signed out and back in got a
     * different person with the same name - a stranger to the group it had just made, which is why
     * a reload came back empty. A test that needs a second person asks for a different one by name.
     */
    private val ahmed by lazy { backend.addAccount("أحمد", username = "ahmed_92") }
    private val sara by lazy { backend.addAccount("سارة", username = "sara_1") }

    private fun signInAsAhmed() = ahmed.also { backend.signInAs(it.id) }

    private fun signInAsSara() = sara.also { backend.signInAs(it.id) }

    /**
     * Counts the calls that reach the API, and can answer every one of them with a chosen failure.
     * Used to prove that a blank name or a four-character code never leaves the phone, and that
     * `not_configured` and `transport` are drawn as themselves.
     */
    private class ProbeGroupsApi(
        private val delegate: GroupsApi? = null,
        private val failure: DataError? = null,
    ) : GroupsApi {

        val calls = mutableListOf<String>()

        private suspend fun <T> answer(name: String, call: suspend () -> DataResult<T>): DataResult<T> {
            calls += name
            failure?.let { return DataResult.Failure(it) }
            return call()
        }

        override suspend fun create(name: String, description: String?): DataResult<Group> =
            answer("create") { delegate!!.create(name, description) }

        override suspend fun mine(cursor: String?): DataResult<Page<Group>> =
            answer("mine") { delegate!!.mine(cursor) }

        override suspend fun group(groupId: String): DataResult<Group> =
            answer("group") { delegate!!.group(groupId) }

        override suspend fun join(joinCode: String): DataResult<JoinOutcome> =
            answer("join") { delegate!!.join(joinCode) }

        override suspend fun setDisappearing(groupId: String, seconds: Int): DataResult<Group> =
            answer("setDisappearing") { delegate!!.setDisappearing(groupId, seconds) }

        override suspend fun setJoinRequests(groupId: String, enabled: Boolean): DataResult<Group> =
            answer("setJoinRequests") { delegate!!.setJoinRequests(groupId, enabled) }

        override suspend fun joinRequests(groupId: String): DataResult<List<com.ramadanplus.data.model.JoinRequest>> =
            answer("joinRequests") { delegate!!.joinRequests(groupId) }

        override suspend fun approveJoinRequest(groupId: String, requestId: String): DataResult<Unit> =
            answer("approveJoinRequest") { delegate!!.approveJoinRequest(groupId, requestId) }

        override suspend fun rejectJoinRequest(groupId: String, requestId: String): DataResult<Unit> =
            answer("rejectJoinRequest") { delegate!!.rejectJoinRequest(groupId, requestId) }

        override suspend fun resetInviteCode(groupId: String): DataResult<com.ramadanplus.data.model.JoinCodeReset> =
            answer("resetInviteCode") { delegate!!.resetInviteCode(groupId) }

        override suspend fun members(groupId: String, cursor: String?): DataResult<Page<GroupMember>> =
            answer("members") { delegate!!.members(groupId, cursor) }

        override suspend fun rename(groupId: String, name: String): DataResult<Group> =
            answer("rename") { delegate!!.rename(groupId, name) }

        override suspend fun setDescription(groupId: String, description: String?): DataResult<Group> =
            answer("setDescription") { delegate!!.setDescription(groupId, description) }

        override suspend fun setAvatar(groupId: String, mediaId: String?): DataResult<Group> =
            answer("setAvatar") { delegate!!.setAvatar(groupId, mediaId) }

        override suspend fun invite(groupId: String, userIds: List<String>): DataResult<InviteOutcome> =
            answer("invite") { delegate!!.invite(groupId, userIds) }

        override suspend fun acceptInvite(inviteId: String): DataResult<Group> =
            answer("acceptInvite") { delegate!!.acceptInvite(inviteId) }

        override suspend fun kick(groupId: String, userId: String): DataResult<Unit> =
            answer("kick") { delegate!!.kick(groupId, userId) }

        override suspend fun setMemberSwitches(
            groupId: String,
            membersCanSend: Boolean?,
            membersCanEditInfo: Boolean?,
            membersCanAddMembers: Boolean?,
            membersCanInviteByLink: Boolean?,
        ): DataResult<Group> = answer("setMemberSwitches") {
            delegate!!.setMemberSwitches(
                groupId, membersCanSend, membersCanEditInfo, membersCanAddMembers, membersCanInviteByLink,
            )
        }

        override suspend fun setMemberRole(
            groupId: String,
            userId: String,
            role: String,
            permissions: com.ramadanplus.data.model.AdminRights?,
        ): DataResult<GroupRoleChange> =
            answer("setMemberRole") { delegate!!.setMemberRole(groupId, userId, role, permissions) }

        override suspend fun leave(groupId: String): DataResult<Unit> =
            answer("leave") { delegate!!.leave(groupId) }

        override suspend fun delete(groupId: String): DataResult<Unit> =
            answer("delete") { delegate!!.delete(groupId) }

        override suspend fun leaderboard(groupId: String): DataResult<List<com.ramadanplus.data.model.GroupStanding>> =
            answer("leaderboard") { delegate!!.leaderboard(groupId) }

        override suspend fun challenges(groupId: String): DataResult<List<com.ramadanplus.data.model.GroupChallenge>> =
            answer("challenges") { delegate!!.challenges(groupId) }

        override suspend fun createChallenge(
            groupId: String,
            title: String,
            description: String?,
            targetType: String,
            targetValue: Int,
            startsAt: String,
            endsAt: String,
        ): DataResult<com.ramadanplus.data.model.GroupChallenge> =
            answer("createChallenge") {
                delegate!!.createChallenge(groupId, title, description, targetType, targetValue, startsAt, endsAt)
            }

        override suspend fun challenge(challengeId: String): DataResult<com.ramadanplus.data.model.GroupChallenge> =
            answer("challenge") { delegate!!.challenge(challengeId) }

        override suspend fun joinChallenge(challengeId: String): DataResult<Unit> =
            answer("joinChallenge") { delegate!!.joinChallenge(challengeId) }

        override suspend fun khatma(groupId: String): DataResult<com.ramadanplus.data.model.GroupKhatma?> =
            answer("khatma") { delegate!!.khatma(groupId) }

        override suspend fun startKhatma(groupId: String): DataResult<com.ramadanplus.data.model.GroupKhatma> =
            answer("startKhatma") { delegate!!.startKhatma(groupId) }

        override suspend fun reportKhatmaPages(
            groupId: String,
            pagesRead: Int,
        ): DataResult<com.ramadanplus.data.model.GroupKhatma> =
            answer("reportKhatmaPages") { delegate!!.reportKhatmaPages(groupId, pagesRead) }

        override suspend fun remind(
            groupId: String,
            text: String,
            scheduledAt: String,
            repeat: String,
        ): DataResult<com.ramadanplus.data.model.GroupReminder> =
            answer("remind") { delegate!!.remind(groupId, text, scheduledAt, repeat) }
    }

    @Test
    fun `the list shows the groups the api returns, sorted by name`() = runBlocking {
        signInAsAhmed()
        groups.create("عيلة").value()
        groups.create("أصحاب").value()

        val model = GroupsListModel(groups, scope)
        model.refresh()

        assertEquals(listOf("أصحاب", "عيلة"), model.groups.map { it.name })
        assertFalse("loading must end", model.loading)
        assertNull(model.notice)
    }

    @Test
    fun `creating a group shows its join code before the person moves on`() = runBlocking {
        signInAsAhmed()
        val model = GroupsListModel(groups, scope)
        model.refresh()

        model.create("عيلة رمضان", "أهل البيت")

        val created = model.created
        assertNotNull("the code has to be shown, so the created group is kept", created)
        val code = created!!.joinCode
        assertNotNull("the service always answers a join code on create", code)
        assertEquals("B4JN2M-style: six characters", 6, code!!.length)
        assertTrue("shown in groups of three", GroupsFormat.formatJoinCode(code).contains(" "))
        assertEquals("أهل البيت", created.description)
        assertTrue("the list is refreshed", model.groups.any { it.id == created.id })
        assertFalse(model.busy)

        model.closeCreated()
        assertNull(model.created)
    }

    @Test
    fun `a group with no name is refused on the phone and never sent`() {
        signInAsAhmed()
        val probe = ProbeGroupsApi(delegate = groups)
        val model = GroupsListModel(probe, scope)

        model.create("   ", null)

        assertEquals("اكتب اسم المجموعة", model.notice)
        assertTrue(model.noticeIsError)
        assertTrue("nothing reached the server: ${probe.calls}", probe.calls.isEmpty())
    }

    @Test
    fun `joining with a real code adds the group and reports the new member role`() = runBlocking {
        signInAsAhmed()
        val code = groups.create("عيلة").value().joinCode!!
        signInAsSara()

        val model = GroupsListModel(groups, scope)
        var joined: Group? = null
        // Lower case and a stray space on purpose: a person typing this on a phone will do both.
        model.join(" " + code.lowercase() + " ", onJoined = { joined = it })

        assertNotNull("the screen navigates on this", joined)
        assertEquals("member", joined!!.myRole)
        assertEquals(2, joined!!.memberCount)
        assertTrue(model.groups.any { it.id == joined!!.id })
        assertNull(model.notice)
    }

    @Test
    fun `joining twice says you are already a member, not that the code is wrong`() = runBlocking {
        signInAsAhmed()
        val code = groups.create("عيلة").value().joinCode!!
        signInAsSara()

        val model = GroupsListModel(groups, scope)
        model.join(code, onJoined = {})
        model.join(code, onJoined = {})

        assertEquals("أنت عضو في المجموعة دي بالفعل", model.notice)
        assertTrue(model.noticeIsError)
    }

    @Test
    fun `a code that is not a code says so and never reaches the server`() {
        signInAsAhmed()
        val probe = ProbeGroupsApi(delegate = groups)
        val model = GroupsListModel(probe, scope)

        model.join("ab", onJoined = {})

        assertEquals("الكود أقصر من أن يكون صحيحًا", model.notice)
        assertTrue("nothing reached the server: ${probe.calls}", probe.calls.isEmpty())
    }

    @Test
    fun `a code that does not exist is reported as a wrong code`() {
        signInAsAhmed()
        val model = GroupsListModel(groups, scope)

        model.join("ZZZZZZ", onJoined = {})

        assertEquals("الكود مش صحيح، راجع الحروف", model.notice)
        assertTrue(model.noticeIsError)
    }

    @Test
    fun `no session is drawn as the sign-in line, not as an empty list`() {
        val model = GroupsListModel(groups, scope)
        model.refresh()

        assertEquals("سجّل الدخول الأول عشان تشوف مجموعاتك", model.notice)
        assertTrue(model.groups.isEmpty())
        assertFalse("no spinner that never ends", model.loading)
    }

    @Test
    fun `not_configured is drawn as itself`() {
        val model = GroupsListModel(ProbeGroupsApi(failure = DataError.NotConfigured("groups.mine")), scope)
        model.refresh()

        assertEquals("السيرفر لسه مش متظبط في النسخة دي", model.notice)
        assertFalse(model.loading)
    }

    @Test
    fun `a network failure is drawn as no connection`() {
        val model = GroupsListModel(ProbeGroupsApi(failure = DataError.Transport("no route to host")), scope)
        model.refresh()

        assertEquals("مفيش اتصال بالإنترنت", model.notice)
    }

    @Test
    fun `the member list puts the owner first and shows every member`() = runBlocking {
        signInAsAhmed()
        val group = groups.create("عيلة").value()
        val code = group.joinCode!!
        signInAsSara()
        groups.join(code).joined()

        val detail = GroupDetailModel(groups, scope, group.id)
        detail.load()

        assertNotNull(detail.group)
        assertEquals(2, detail.members.size)
        assertEquals(listOf("owner", "member"), detail.members.map { it.role })
        assertEquals("أحمد", detail.members.first().displayName)
        assertFalse(detail.isOwner)
    }

    @Test
    fun `a member can leave and the screen says so`() = runBlocking {
        signInAsAhmed()
        val group = groups.create("عيلة").value()
        val code = group.joinCode!!
        signInAsSara()
        groups.join(code).joined()

        val detail = GroupDetailModel(groups, scope, group.id)
        detail.load()
        detail.leave()

        assertTrue("the screen shows the left confirmation", detail.left)
        assertNull(detail.notice)
        assertFalse(detail.busy)

        val list = GroupsListModel(groups, scope)
        list.refresh()
        assertTrue("the group is gone from the list", list.groups.isEmpty())
    }

    @Test
    fun `an owner is told why leaving is not possible, and nothing is sent`() = runBlocking {
        signInAsAhmed()
        val group = groups.create("عيلة").value()
        val probe = ProbeGroupsApi(delegate = groups)

        val detail = GroupDetailModel(probe, scope, group.id)
        detail.load()
        assertTrue(detail.isOwner)

        detail.leave()

        assertFalse("the leave must not happen", detail.left)
        val notice = detail.notice
        assertNotNull(notice)
        assertTrue("it has to name the reason: $notice", notice!!.contains("مالك"))
        assertTrue("no leave call: ${probe.calls}", probe.calls.none { it == "leave" })
    }

    @Test
    fun `an owner writes the description and the group comes back with it`() = runBlocking {
        signInAsAhmed()
        val group = groups.create("عيلة").value()

        val detail = GroupDetailModel(groups, scope, group.id)
        detail.load()
        detail.saveDescription("  نقرا جزء كل يوم  ")

        // The phone trims before it sends, and keeps the group the server answered with.
        assertEquals("نقرا جزء كل يوم", detail.group?.description)
        assertEquals("وصف المجموعة اتحدّث.", detail.notice)
        assertFalse(detail.descriptionBusy)
    }

    @Test
    fun `a description over the service cap never leaves the phone`() = runBlocking {
        signInAsAhmed()
        val group = groups.create("عيلة").value()
        val probe = ProbeGroupsApi(delegate = groups)

        val detail = GroupDetailModel(probe, scope, group.id)
        detail.load()
        detail.saveDescription("ا".repeat(GroupDetailModel.DESCRIPTION_MAX + 1))

        assertEquals("الوصف أطول من ${GroupDetailModel.DESCRIPTION_MAX} حرف.", detail.notice)
        assertTrue("no setDescription call: ${probe.calls}", probe.calls.none { it == "setDescription" })
    }

    @Test
    fun `an emptied field clears the description instead of sending a blank one`() = runBlocking {
        signInAsAhmed()
        val group = groups.create("عيلة", description = "قديم").value()

        val detail = GroupDetailModel(groups, scope, group.id)
        detail.load()
        detail.saveDescription("   ")

        assertNull(detail.group?.description)
        assertEquals("وصف المجموعة اتشال.", detail.notice)
    }

    @Test
    fun `forty groups never share a code, and a rotation never lands on another group's`() = runBlocking {
        signInAsAhmed()
        val created = (1..40).map { groups.create("مجموعة $it").value() }
        val codes = created.mapNotNull { it.joinCode }

        assertEquals(40, codes.size)
        // The old generator was one linear function of the id counter: thirty-two codes in total,
        // so this is the assertion that fails when the fake goes back to a code space it can
        // exhaust.
        assertEquals("every group needs its own join code", 40, codes.toSet().size)

        val detail = GroupDetailModel(groups, scope, created.first().id)
        detail.load()
        detail.resetJoinCode()

        val rotated = detail.group?.joinCode
        assertNotNull("a rotated group still has a code", rotated)
        assertTrue("the rotation landed on another group's code", rotated !in codes.drop(1))
    }

    @Test
    fun `rotating the join code kills the old one and the new one still joins`() = runBlocking {
        signInAsAhmed()
        val group = groups.create("عيلة").value()
        val oldCode = group.joinCode!!

        val detail = GroupDetailModel(groups, scope, group.id)
        detail.load()
        detail.resetJoinCode()

        val newCode = detail.group?.joinCode
        assertNotNull("a rotated group has to keep a code", newCode)
        assertTrue("the code has to actually change", newCode != oldCode)
        assertEquals("الكود القديم بقى مش شغّال. الكود الجديد جاهز.", detail.notice)
        assertFalse(detail.resetBusy)

        // Somebody holding the old code is turned away; the new one is the way in.
        signInAsSara()
        assertTrue(groups.join(oldCode) is DataResult.Failure)
        assertEquals(group.id, groups.join(newCode!!).joined().id)
    }

    @Test
    fun `a plain member cannot rotate the code and is told why`() = runBlocking {
        signInAsAhmed()
        val group = groups.create("عيلة").value()
        val code = group.joinCode!!
        signInAsSara()
        groups.join(code).joined()

        val detail = GroupDetailModel(groups, scope, group.id)
        detail.load()
        val before = detail.group?.joinCode
        detail.resetJoinCode()

        assertEquals("مالكش صلاحية تغيير كود الانضمام", detail.notice)
        assertEquals(before, detail.group?.joinCode)
    }

    @Test
    fun `the switches decide which controls a member is offered`() = runBlocking {
        signInAsAhmed()
        val group = groups.create("عيلة").value()
        val code = group.joinCode!!
        signInAsSara()
        groups.join(code).joined()

        val asMember = GroupDetailModel(groups, scope, group.id)
        asMember.load()
        // The two defaults that are on let a member edit the info; the one that is off does not let
        // them rotate the invite code.
        assertTrue("a member may edit the info by default", asMember.canEditInfo)
        assertFalse("the invite link stays admins-only by default", asMember.canUseInviteLink)

        signInAsAhmed()
        val asOwner = GroupDetailModel(groups, scope, group.id)
        asOwner.load()
        asOwner.setMemberSwitch(editInfo = false)

        signInAsSara()
        val after = GroupDetailModel(groups, scope, group.id)
        after.load()
        assertFalse("the owner closed it, so the control goes", after.canEditInfo)
        assertTrue("the owner keeps every control", asOwner.canEditInfo)
    }

    @Test
    fun `the owner closes a member switch and the group reads it back`() = runBlocking {
        signInAsAhmed()
        val group = groups.create("عيلة").value()
        val detail = GroupDetailModel(groups, scope, group.id)
        detail.load()
        assertTrue("sending is on by default", detail.group?.membersCanSend == true)

        detail.setMemberSwitch(send = false)

        assertEquals(false, detail.group?.membersCanSend)
        // Only the switch that changed is sent, so the others keep the server's values.
        assertEquals(true, detail.group?.membersCanEditInfo)
        assertFalse(detail.switchesBusy)
    }

    @Test
    fun `a plain member cannot move a switch and the group does not change`() = runBlocking {
        signInAsAhmed()
        val group = groups.create("عيلة").value()
        val code = group.joinCode!!
        signInAsSara()
        groups.join(code).joined()

        val detail = GroupDetailModel(groups, scope, group.id)
        detail.load()
        assertFalse("a member must not be offered the switches", detail.canChangeSwitches)
        detail.setMemberSwitch(send = false)

        assertEquals("مالكش صلاحية تغيير صلاحيات المجموعة", detail.notice)
        assertEquals(true, detail.group?.membersCanSend)
    }

    @Test
    fun `the owner takes a right away from an admin and the roster says so`() = runBlocking {
        signInAsAhmed()
        val group = groups.create("عيلة").value()
        val code = group.joinCode!!
        signInAsSara()
        groups.join(code).joined()
        signInAsAhmed()

        val detail = GroupDetailModel(groups, scope, group.id)
        detail.load()
        val sara = detail.members.first { it.role == "member" }
        detail.setRole(sara, "admin")
        val promoted = detail.members.first { it.userId == sara.userId }
        assertEquals(
            "a promotion with no rights named grants all four",
            true,
            promoted.permissions?.canAddMembers,
        )

        detail.setAdminRights(
            promoted,
            (promoted.permissions ?: com.ramadanplus.data.model.AdminRights.ALL).copy(canAddMembers = false),
        )

        val after = detail.members.first { it.userId == sara.userId }
        assertEquals(false, after.permissions?.canAddMembers)
        assertEquals(true, after.permissions?.canSendMessages)
    }

    @Test
    fun `a plain member cannot write the description and is told why`() = runBlocking {
        signInAsAhmed()
        val group = groups.create("عيلة").value()
        val code = group.joinCode!!
        signInAsSara()
        groups.join(code).joined()

        val detail = GroupDetailModel(groups, scope, group.id)
        detail.load()
        detail.saveDescription("نص")

        assertEquals("مالكش صلاحية تغيير وصف المجموعة", detail.notice)
        assertNull(detail.group?.description)
    }

    @Test
    fun `a refusal from the server reads as the owner rule too`() {
        val detail = GroupDetailModel(ProbeGroupsApi(failure = DataError.Forbidden("owner")), scope, "grp-1")
        detail.leave()

        assertEquals(
            "مينفعش تغادر مجموعة أنت مالكها: انقل الملكية أو احذفها الأول",
            detail.notice,
        )
        assertFalse(detail.left)
    }

    @Test
    fun `a group that cannot be read is drawn with its error and a retry, not an empty screen`() {
        val detail = GroupDetailModel(ProbeGroupsApi(failure = DataError.NotFound("group")), scope, "grp-1")
        detail.load()

        assertNull(detail.group)
        assertEquals("المجموعة أو الكود مش موجود", detail.notice)
        assertFalse(detail.loading)
        assertTrue(detail.members.isEmpty())
    }

    /**
     * A group changed on another phone. The event carries no text, so each kind names the part that
     * changed and the screen reads that part again: nothing here is drawn from the event.
     */
    @Test
    fun `a rename on another phone lands without a reload of the screen`() = runBlocking {
        signInAsAhmed()
        val group = groups.create("عيلة").value()
        val model = GroupDetailModel(groups, scope, group.id)
        model.load()
        assertEquals("عيلة", model.group?.name)

        // Sara renames it from her phone; Ahmed's screen only hears the event.
        signInAsSara()
        groups.join(group.joinCode!!).value()
        signInAsAhmed()
        backend.groupsById.getValue(group.id).group = backend.groupsById.getValue(group.id).group.copy(name = "العيلة الكبيرة")

        model.onGroupUpdate("renamed", null)
        assertEquals("العيلة الكبيرة", model.group?.name)
    }

    @Test
    fun `a member leaving is picked up and an unknown kind changes nothing`() = runBlocking {
        signInAsAhmed()
        val group = groups.create("عيلة").value()
        val sara = signInAsSara()
        groups.join(group.joinCode!!).value()

        signInAsAhmed()
        val model = GroupDetailModel(groups, scope, group.id)
        model.load()
        assertEquals("two members", 2, model.members.size)

        // Sara leaves on her phone.
        signInAsSara()
        groups.leave(group.id).value()
        signInAsAhmed()
        model.onGroupUpdate("member_left", sara.id)
        assertEquals("the roster is read again", 1, model.members.size)
        assertFalse("and Ahmed is still in it", model.removed)

        // A kind this build does not know draws nothing and changes nothing.
        model.onGroupUpdate("something_new", null)
        assertEquals(1, model.members.size)
        assertFalse(model.removed)
        assertFalse(model.left)
    }

    @Test
    fun `being removed is its own state, not the same as leaving`() = runBlocking {
        signInAsAhmed()
        val group = groups.create("عيلة").value()
        val sara = signInAsSara()
        groups.join(group.joinCode!!).value()

        val member = GroupDetailModel(groups, scope, group.id)
        member.load()
        assertEquals("she is a member before the kick", 2, member.members.size)

        // The owner takes her out.
        signInAsAhmed()
        groups.kick(group.id, sara.id).value()
        signInAsSara()

        member.onGroupUpdate("member_left", sara.id)
        assertTrue("she was removed", member.removed)
        assertFalse("which is not the same as leaving", member.left)
        assertTrue("and the group is not drawn", member.members.isEmpty())
    }

    @Test
    fun `the group list picks a rename up even when the group screen was never opened`() = runBlocking {
        signInAsAhmed()
        val group = groups.create("عيلة").value()
        val list = GroupsListModel(groups, scope)
        list.refresh()
        assertEquals("عيلة", list.groups.single().name)

        backend.groupsById.getValue(group.id).group = backend.groupsById.getValue(group.id).group.copy(name = "العيلة الكبيرة")
        list.onGroupUpdate()
        assertEquals("العيلة الكبيرة", list.groups.single().name)
    }

    @Test
    fun `the owner sets the disappearing timer and a member cannot`() = runBlocking {
        signInAsAhmed()
        val group = groups.create("عيلة").value()
        assertEquals("a new group keeps its messages", 0, group.disappearingSeconds)

        val model = GroupDetailModel(groups, scope, group.id)
        model.load()
        model.setDisappearing(86_400)
        assertEquals("the owner's timer took", 86_400, model.group?.disappearingSeconds)
        assertEquals(
            "and the row says it in words",
            "الرسايل الجديدة بتتمسح بعد ٢٤ ساعة.",
            GroupsFormat.disappearingLabel(model.group?.disappearingSeconds ?: 0),
        )

        signInAsSara()
        groups.join(group.joinCode!!).value()
        val member = GroupDetailModel(groups, scope, group.id)
        member.load()
        member.setDisappearing(0)
        assertTrue("a member is refused", member.noticeIsError)
        assertEquals(
            "and the timer did not move",
            86_400,
            backend.groupsById.getValue(group.id).group.disappearingSeconds,
        )
        // Only the four the server takes are ever offered.
        assertEquals(
            listOf(0, 86_400, 604_800, 7_776_000),
            GroupsFormat.DISAPPEARING_CHOICES.map { it.first },
        )
    }

    @Test
    fun `the owner turns the join queue on and a member cannot`() = runBlocking {
        signInAsAhmed()
        val group = groups.create("عيلة").value()
        assertFalse("a new group lets people in on the code", group.joinRequestsEnabled)

        val model = GroupDetailModel(groups, scope, group.id)
        model.load()
        model.setJoinRequests(true)
        assertTrue("the owner's switch took", model.group?.joinRequestsEnabled == true)

        signInAsSara()
        // The queue is on, so this ask files a request instead of adding her: in a group that asks
        // first, the owner answering the request is the only way a member exists at all.
        groups.join(group.joinCode!!).value()
        signInAsAhmed()
        model.load()
        model.approveRequest(model.joinRequests.single())

        signInAsSara()
        val member = GroupDetailModel(groups, scope, group.id)
        member.load()
        assertTrue("a member reads the state", member.group?.joinRequestsEnabled == true)
        member.setJoinRequests(false)
        assertTrue("and cannot change it", member.noticeIsError)
        assertTrue(
            "the switch did not move",
            backend.groupsById.getValue(group.id).group.joinRequestsEnabled,
        )
    }

    @Test
    fun `a join code files a request when the group asks for approval`() = runBlocking {
        signInAsAhmed()
        val group = groups.create("عيلة").value()
        groups.setJoinRequests(group.id, true).value()
        val stored = backend.groupsById.getValue(group.id)

        val sara = signInAsSara()
        val first = groups.join(group.joinCode!!).value()
        assertTrue("the group files requests, so nothing was joined", first is JoinOutcome.Pending)
        val pending = first as JoinOutcome.Pending
        assertEquals("عيلة", pending.groupName)

        // Asking again answers the same request, never a second one.
        val second = groups.join(group.joinCode!!).value() as JoinOutcome.Pending
        assertEquals("asking twice is one request", pending.requestId, second.requestId)
        assertTrue("the person is not a member yet", stored.members.none { it.userId == sara.id })

        // And the list screen says the request is waiting rather than opening the group.
        val list = GroupsListModel(groups, scope)
        var opened: Group? = null
        list.join(group.joinCode!!) { opened = it }
        assertNull("a pending request does not open the group", opened)
        assertFalse("and the person is told why", list.noticeIsError)
        assertNotNull(list.notice)
    }

    @Test
    fun `the owner approves a request and the person becomes a member`() = runBlocking {
        signInAsAhmed()
        val group = groups.create("عيلة").value()
        groups.setJoinRequests(group.id, true).value()
        val stored = backend.groupsById.getValue(group.id)

        signInAsSara()
        groups.join(group.joinCode!!).value()

        signInAsAhmed()
        val model = GroupDetailModel(groups, scope, group.id)
        model.load()
        assertEquals("the owner sees one waiting", 1, model.joinRequests.size)
        val request = model.joinRequests.single()
        assertEquals("سارة", request.displayName)
        assertTrue("the owner may answer it", model.canApproveJoinRequests)

        model.approveRequest(request)
        assertEquals("the queue is empty once answered", 0, model.joinRequests.size)
        assertTrue(
            "and the person is in the group",
            stored.members.any { it.userId == request.userId },
        )
    }

    @Test
    fun `a rejected request leaves nobody behind and can be asked again`() = runBlocking {
        signInAsAhmed()
        val group = groups.create("عيلة").value()
        groups.setJoinRequests(group.id, true).value()
        val stored = backend.groupsById.getValue(group.id)

        val sara = signInAsSara()
        val pending = groups.join(group.joinCode!!).value() as JoinOutcome.Pending

        signInAsAhmed()
        val model = GroupDetailModel(groups, scope, group.id)
        model.load()
        model.rejectRequest(model.joinRequests.single())
        assertEquals("the queue is empty", 0, model.joinRequests.size)
        assertTrue("nobody was added", stored.members.none { it.userId == sara.id })

        signInAsSara()
        val again = groups.join(group.joinCode!!).value() as JoinOutcome.Pending
        assertTrue("a rejected person may ask again", again.requestId != pending.requestId)
    }

    @Test
    fun `a member who may not add members never reads the queue`() = runBlocking {
        signInAsAhmed()
        val group = groups.create("عيلة").value()
        val stored = backend.groupsById.getValue(group.id)
        // She is in before the switch closes: the point is what a member may do, not how she got in.
        signInAsSara()
        groups.join(group.joinCode!!).value()
        signInAsAhmed()
        groups.setMemberSwitches(group.id, membersCanAddMembers = false).value()
        groups.setJoinRequests(group.id, true).value()

        signInAsSara()
        val member = GroupDetailModel(groups, scope, group.id)
        member.load()
        assertFalse("the switch is closed, so the section is not drawn", member.canApproveJoinRequests)
        assertFalse("and the queue is unread, not empty", member.joinRequestsLoaded)
        assertEquals(0, member.joinRequests.size)
    }

    private fun <T> DataResult<T>.value(): T = (this as DataResult.Success<T>).value

    /** The group a join answered, for the tests that only care that the person is in. */
    private fun DataResult<JoinOutcome>.joined(): Group =
        (value() as JoinOutcome.Joined).group
}
