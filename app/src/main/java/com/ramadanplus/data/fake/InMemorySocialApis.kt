package com.ramadanplus.data.fake

import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.FriendsApi
import com.ramadanplus.data.api.GroupsApi
import com.ramadanplus.data.model.ChallengeProgress
import com.ramadanplus.data.model.FriendAcceptance
import com.ramadanplus.data.model.CreateReport
import com.ramadanplus.data.model.ReportReceipt
import com.ramadanplus.data.model.Conversation
import com.ramadanplus.data.model.Message
import com.ramadanplus.data.model.FriendsSharePayload
import com.ramadanplus.data.model.ReportTargetType
import com.ramadanplus.data.model.FriendRequest
import com.ramadanplus.data.model.AdminRights
import com.ramadanplus.data.model.Group
import com.ramadanplus.data.model.JoinCodeReset
import com.ramadanplus.data.model.JoinOutcome
import com.ramadanplus.data.model.JoinRequest
import com.ramadanplus.data.model.GroupChallenge
import com.ramadanplus.data.model.GroupKhatma
import com.ramadanplus.data.model.GroupMember
import com.ramadanplus.data.model.GroupReminder
import com.ramadanplus.data.model.GroupRoleChange
import com.ramadanplus.data.model.GroupStanding
import com.ramadanplus.data.model.InviteOutcome
import com.ramadanplus.data.model.KhatmaAssignment
import com.ramadanplus.data.model.Page
import com.ramadanplus.data.model.PublicUser
import java.util.Locale

/** The contract's friend behaviour, in memory: requests both ways, accept, decline, remove. */
internal class InMemoryFriendsApi(private val backend: InMemoryBackend) : FriendsApi {

    override suspend fun request(
        username: String?,
        friendCode: String?,
        userId: String?,
        message: String?,
    ): DataResult<FriendRequest> = synchronized(backend.lock) {
        val me = backend.meOrNull() ?: return@synchronized unauthorized()
        val identifiers = listOfNotNull(
            username?.takeIf { it.isNotBlank() },
            friendCode?.takeIf { it.isNotBlank() },
            userId?.takeIf { it.isNotBlank() },
        )
        if (identifiers.size != 1) {
            return@synchronized validation("a friend request needs exactly one of a username, a friend code or a user id")
        }
        val targetId = when {
            !username.isNullOrBlank() -> backend.usernames[username.trim().lowercase(Locale.US)]
            !friendCode.isNullOrBlank() ->
                backend.users.values.firstOrNull { it.friendCode == friendCode.trim() }?.id
            else -> userId?.trim()?.takeIf { backend.users.containsKey(it) }
        } ?: return@synchronized notFound("user")

        if (backend.isBlocked(me, targetId)) return@synchronized forbidden("a block prevents friend requests")
        if (targetId == me) return@synchronized conflict("you cannot add yourself")
        if (backend.areFriends(me, targetId)) return@synchronized conflict("you are already friends")
        val pending = backend.requests.values.firstOrNull {
            it.status == "pending" &&
                ((it.from == me && it.to == targetId) || (it.from == targetId && it.to == me))
        }
        if (pending != null) return@synchronized conflict("a request is already pending")

        val stored = InMemoryBackend.StoredRequest(
            id = backend.nextId("req"),
            from = me,
            to = targetId,
            status = "pending",
            message = message,
            createdAt = backend.now(),
        )
        backend.requests[stored.id] = stored
        DataResult.Success(view(stored))
    }

    override suspend fun requests(incoming: Boolean, cursor: String?): DataResult<Page<FriendRequest>> =
        synchronized(backend.lock) {
            val me = backend.meOrNull() ?: return@synchronized unauthorized()
            val matching = backend.requests.values
                .filter { if (incoming) it.to == me else it.from == me }
                .map { view(it) }
            DataResult.Success(Page(matching, nextCursor = null))
        }

    override suspend fun accept(requestId: String): DataResult<FriendAcceptance> =
        synchronized(backend.lock) {
            val me = backend.meOrNull() ?: return@synchronized unauthorized()
            val stored = backend.requests[requestId] ?: return@synchronized notFound("friend request")
            if (stored.to != me) return@synchronized notFound("friend request")
            if (stored.status != "pending") return@synchronized conflict("that request is already ${stored.status}")

            stored.status = "accepted"
            backend.friendships += backend.friendKey(stored.from, stored.to)
            val conversation = backend.directConversationId(stored.from, stored.to)
                ?: backend.createDirectConversation(stored.from, stored.to).id
            val friend = backend.publicUser(stored.from) ?: return@synchronized notFound("user")
            DataResult.Success(FriendAcceptance(friend = friend, conversationId = conversation))
        }

    override suspend fun decline(requestId: String): DataResult<Unit> = synchronized(backend.lock) {
        val me = backend.meOrNull() ?: return@synchronized unauthorized()
        val stored = backend.requests[requestId] ?: return@synchronized notFound("friend request")
        if (stored.to != me) return@synchronized notFound("friend request")
        if (stored.status == "pending") stored.status = "declined"
        DataResult.Success(Unit)
    }

    override suspend fun friends(cursor: String?): DataResult<Page<PublicUser>> = synchronized(backend.lock) {
        val me = backend.meOrNull() ?: return@synchronized unauthorized()
        val people = backend.users.keys
            .filter { backend.areFriends(me, it) }
            .mapNotNull { backend.publicUser(it) }
        DataResult.Success(Page(people, nextCursor = null))
    }

    override suspend fun blocked(cursor: String?): DataResult<Page<PublicUser>> = synchronized(backend.lock) {
        val me = backend.meOrNull() ?: return@synchronized unauthorized()
        val people = backend.blockedUsers
            .filter { it.startsWith("$me|") }
            .mapNotNull { backend.publicUser(it.substringAfter("|")) }
        DataResult.Success(Page(people, nextCursor = null))
    }

    override suspend fun unblock(userId: String): DataResult<Unit> = synchronized(backend.lock) {
        val me = backend.meOrNull() ?: return@synchronized unauthorized()
        if ("$me|$userId" !in backend.blockedUsers) return@synchronized notFound("block")
        backend.blockedUsers -= "$me|$userId"
        DataResult.Success(Unit)
    }

    override suspend fun remove(userId: String): DataResult<Unit> = synchronized(backend.lock) {
        val me = backend.meOrNull() ?: return@synchronized unauthorized()
        if (!backend.areFriends(me, userId)) return@synchronized notFound("friendship")
        backend.friendships -= backend.friendKey(me, userId)
        DataResult.Success(Unit)
    }

    override suspend fun block(userId: String): DataResult<Unit> = synchronized(backend.lock) {
        val me = backend.meOrNull() ?: return@synchronized unauthorized()
        if (userId == me) return@synchronized validation("you cannot block yourself")
        if (backend.requireUser(userId) == null) return@synchronized notFound("user")
        backend.blockedUsers += "$me|$userId"
        backend.friendships -= backend.friendKey(me, userId)
        backend.requests.values.filter { (it.from == me && it.to == userId) || (it.from == userId && it.to == me) }
            .forEach { if (it.status == "pending") it.status = "cancelled" }
        DataResult.Success(Unit)
    }

    override suspend fun report(report: CreateReport): DataResult<ReportReceipt> = synchronized(backend.lock) {
        val me = backend.meOrNull() ?: return@synchronized unauthorized()
        if (backend.requireUser(report.targetUserId) == null) return@synchronized notFound("user")
        val id = backend.nextId("report")
        backend.reports += me to report
        DataResult.Success(ReportReceipt(id))
    }

    override suspend fun shareConversations(): DataResult<Page<Conversation>> = synchronized(backend.lock) {
        val me = backend.meOrNull() ?: return@synchronized unauthorized()
        val rows = backend.conversations.values.filter { me in it.memberIds }
            .map { backend.conversationView(it, me) }
        DataResult.Success(Page(rows, null))
    }

    override suspend fun shareToConversation(conversationId: String, payload: FriendsSharePayload): DataResult<Message> =
        synchronized(backend.lock) {
            val me = backend.meOrNull() ?: return@synchronized unauthorized()
            val convo = backend.conversations[conversationId] ?: return@synchronized notFound("conversation")
            if (me !in convo.memberIds) return@synchronized notFound("conversation")
            if (convo.type == "direct") {
                val other = convo.memberIds.firstOrNull { it != me } ?: return@synchronized notFound("conversation")
                if (!backend.areFriends(me, other)) return@synchronized forbidden("not friends")
            }
            val clientId = "friends-share-${backend.nextId("client")}"
            val message = Message(
                id = backend.nextId("msg"), conversationId = conversationId, seq = convo.nextSeq++,
                senderId = me, senderName = backend.users.getValue(me).displayName,
                type = payload.type.wire, body = payload.body, replyToMessageId = null, state = "sent",
                createdAt = backend.now(), deletedAt = null,
            )
            convo.messages += message
            backend.messageByClientId["$conversationId|$clientId"] = message
            DataResult.Success(message)
        }

    private fun view(stored: InMemoryBackend.StoredRequest): FriendRequest {
        val me = backend.meOrNull()
        return FriendRequest(
            id = stored.id,
            status = stored.status,
            direction = when (me) {
                stored.from -> "outgoing"
                stored.to -> "incoming"
                else -> null
            },
            message = stored.message,
            fromUserId = stored.from,
            toUserId = stored.to,
            otherUser = backend.publicUser(if (me == stored.from) stored.to else stored.from),
            createdAt = stored.createdAt,
        )
    }
}

/** The contract's group behaviour, in memory: create, join by code, members, rename, leave. */
internal class InMemoryGroupsApi(private val backend: InMemoryBackend) : GroupsApi {

    override suspend fun create(name: String, description: String?): DataResult<Group> =
        synchronized(backend.lock) {
            val me = backend.meOrNull() ?: return@synchronized unauthorized()
            if (name.isBlank()) return@synchronized validation("a group name is required")
            val groupId = backend.nextId("grp")
            val owner = GroupMember(
                userId = me,
                displayName = backend.users.getValue(me).displayName,
                avatarUrl = null,
                role = "owner",
                joinedAt = backend.now(),
                points = backend.balanceOf(me),
            )
            val conversationId = backend.nextId("cnv")
            val stored = InMemoryBackend.StoredGroup(
                group = Group(
                    id = groupId,
                    name = name.trim(),
                    description = description,
                    avatarUrl = null,
                    ownerId = me,
                    memberCount = 1,
                    myRole = "owner",
                    joinCode = null,
                    conversationId = conversationId,
                    lastMessageAt = null,
                    createdAt = backend.now(),
                ),
                members = mutableListOf(owner),
                joinCode = backend.newJoinCode(),
            )
            backend.groupsById[groupId] = stored
            backend.conversations[conversationId] = InMemoryBackend.StoredConversation(
                id = conversationId,
                type = "group",
                groupId = groupId,
                memberIds = linkedSetOf(me),
                createdAt = backend.now(),
            )
            DataResult.Success(view(stored, me))
        }

    override suspend fun mine(cursor: String?): DataResult<Page<Group>> = synchronized(backend.lock) {
        val me = backend.meOrNull() ?: return@synchronized unauthorized()
        val mine = backend.groupsById.values
            .filter { stored -> stored.members.any { it.userId == me } }
            .map { view(it, me) }
        DataResult.Success(Page(mine, nextCursor = null))
    }

    override suspend fun group(groupId: String): DataResult<Group> = synchronized(backend.lock) {
        val me = backend.meOrNull() ?: return@synchronized unauthorized()
        val stored = backend.groupsById[groupId] ?: return@synchronized notFound("group")
        if (stored.members.none { it.userId == me }) return@synchronized notFound("group")
        DataResult.Success(view(stored, me))
    }

    override suspend fun join(joinCode: String): DataResult<JoinOutcome> = synchronized(backend.lock) {
        val me = backend.meOrNull() ?: return@synchronized unauthorized()
        val code = joinCode.trim()
        if (code.isEmpty()) return@synchronized validation("a join code is required")
        val stored = backend.groupsById.values.firstOrNull { it.joinCode == code }
            ?: return@synchronized notFound("group")
        if (stored.members.any { it.userId == me }) return@synchronized conflict("you are already a member")
        if (stored.group.joinRequestsEnabled) {
            // The group files requests instead of adding people. Asking twice answers the request
            // that is already waiting rather than filing a second one.
            val waiting = backend.joinRequests.values.firstOrNull {
                it.groupId == stored.group.id && it.userId == me && it.status == "pending"
            } ?: InMemoryBackend.StoredJoinRequest(
                id = backend.nextId("joinreq"),
                groupId = stored.group.id,
                userId = me,
                status = "pending",
                createdAt = backend.now(),
            ).also { backend.joinRequests[it.id] = it }
            return@synchronized DataResult.Success(
                JoinOutcome.Pending(
                    requestId = waiting.id,
                    groupId = stored.group.id,
                    groupName = stored.group.name,
                ),
            )
        }
        stored.members += GroupMember(
            userId = me,
            displayName = backend.users.getValue(me).displayName,
            avatarUrl = null,
            role = "member",
            joinedAt = backend.now(),
            points = backend.balanceOf(me),
        )
        backend.conversations.values
            .filter { it.type == "group" && it.groupId == stored.group.id }
            .forEach { it.memberIds += me }
        DataResult.Success(JoinOutcome.Joined(view(stored, me)))
    }

    /** The spec's rule for who may read the queue, in one place so the routes agree. */
    private fun mayAddMembers(stored: InMemoryBackend.StoredGroup, userId: String): Boolean {
        val member = stored.members.firstOrNull { it.userId == userId } ?: return false
        val rights = stored.group.myPermissions
        return when (member.role) {
            "owner" -> true
            "admin" -> rights?.canAddMembers ?: true
            else -> stored.group.membersCanAddMembers
        }
    }

    override suspend fun setDisappearing(groupId: String, seconds: Int): DataResult<Group> =
        synchronized(backend.lock) {
            val me = backend.meOrNull() ?: return@synchronized unauthorized()
            val stored = backend.groupsById[groupId] ?: return@synchronized notFound("group")
            val member = stored.members.firstOrNull { it.userId == me }
                ?: return@synchronized notFound("group")
            val may = when (member.role) {
                "owner" -> true
                "admin" -> (member.permissions ?: AdminRights.ALL).canEditInfo
                else -> false
            }
            if (!may) return@synchronized forbidden("Only admins can edit this group's info.")
            if (seconds !in setOf(0, 86_400, 604_800, 7_776_000)) {
                return@synchronized validation("that is not one of the four timers")
            }
            stored.group = stored.group.copy(disappearingSeconds = seconds)
            DataResult.Success(view(stored, me))
        }

    override suspend fun setJoinRequests(groupId: String, enabled: Boolean): DataResult<Group> =
        synchronized(backend.lock) {
            val me = backend.meOrNull() ?: return@synchronized unauthorized()
            val stored = backend.groupsById[groupId] ?: return@synchronized notFound("group")
            val member = stored.members.firstOrNull { it.userId == me }
                ?: return@synchronized notFound("group")
            if (member.role != "owner" && member.role != "admin") {
                return@synchronized forbidden("Only the owner or an admin can change this group's permissions.")
            }
            stored.group = stored.group.copy(joinRequestsEnabled = enabled)
            DataResult.Success(view(stored, me))
        }

    override suspend fun joinRequests(groupId: String): DataResult<List<JoinRequest>> =
        synchronized(backend.lock) {
            val me = backend.meOrNull() ?: return@synchronized unauthorized()
            val stored = backend.groupsById[groupId] ?: return@synchronized notFound("group")
            if (stored.members.none { it.userId == me }) return@synchronized notFound("group")
            if (!mayAddMembers(stored, me)) {
                return@synchronized forbidden("only someone who may add members can read the requests")
            }
            DataResult.Success(
                backend.joinRequests.values
                    .filter { it.groupId == groupId && it.status == "pending" }
                    .map { request ->
                        val user = backend.users[request.userId]
                        JoinRequest(
                            id = request.id,
                            userId = request.userId,
                            displayName = user?.displayName ?: "مستخدم",
                            avatarUrl = null,
                            createdAt = request.createdAt,
                        )
                    },
            )
        }

    override suspend fun approveJoinRequest(groupId: String, requestId: String): DataResult<Unit> =
        synchronized(backend.lock) {
            val me = backend.meOrNull() ?: return@synchronized unauthorized()
            val stored = backend.groupsById[groupId] ?: return@synchronized notFound("group")
            if (!mayAddMembers(stored, me)) {
                return@synchronized forbidden("only someone who may add members can approve")
            }
            val request = backend.joinRequests[requestId]
                ?: return@synchronized notFound("join request")
            if (request.groupId != groupId) return@synchronized notFound("join request")
            if (request.status != "pending") {
                return@synchronized conflict("That request has already been answered.")
            }
            if (stored.members.any { it.userId == request.userId }) {
                return@synchronized conflict("Already a member.")
            }
            stored.members += GroupMember(
                userId = request.userId,
                displayName = backend.users[request.userId]?.displayName ?: "مستخدم",
                avatarUrl = null,
                role = "member",
                joinedAt = backend.now(),
                points = backend.balanceOf(request.userId),
            )
            stored.group = stored.group.copy(memberCount = stored.members.size)
            backend.conversations.values
                .filter { it.type == "group" && it.groupId == stored.group.id }
                .forEach { it.memberIds += request.userId }
            request.status = "approved"
            DataResult.Success(Unit)
        }

    override suspend fun rejectJoinRequest(groupId: String, requestId: String): DataResult<Unit> =
        synchronized(backend.lock) {
            val me = backend.meOrNull() ?: return@synchronized unauthorized()
            val stored = backend.groupsById[groupId] ?: return@synchronized notFound("group")
            if (!mayAddMembers(stored, me)) {
                return@synchronized forbidden("only someone who may add members can reject")
            }
            val request = backend.joinRequests[requestId]
                ?: return@synchronized notFound("join request")
            if (request.groupId != groupId) return@synchronized notFound("join request")
            if (request.status != "pending") {
                return@synchronized conflict("That request has already been answered.")
            }
            request.status = "rejected"
            DataResult.Success(Unit)
        }

    override suspend fun resetInviteCode(groupId: String): DataResult<JoinCodeReset> =
        synchronized(backend.lock) {
            val me = backend.meOrNull() ?: return@synchronized unauthorized()
            val stored = backend.groupsById[groupId] ?: return@synchronized notFound("group")
            val member = stored.members.firstOrNull { it.userId == me }
                ?: return@synchronized notFound("group")
            if (member.role != "owner" && member.role != "admin") {
                return@synchronized forbidden("only an owner or an admin can reset the join code")
            }
            val code = backend.newJoinCode()
            stored.joinCode = code
            DataResult.Success(JoinCodeReset(joinCode = code, rotatedAt = backend.now()))
        }

    override suspend fun members(groupId: String, cursor: String?): DataResult<Page<GroupMember>> =
        synchronized(backend.lock) {
            val me = backend.meOrNull() ?: return@synchronized unauthorized()
            val stored = backend.groupsById[groupId] ?: return@synchronized notFound("group")
            if (stored.members.none { it.userId == me }) return@synchronized notFound("group")
            DataResult.Success(Page(stored.members.toList(), nextCursor = null))
        }

    override suspend fun rename(groupId: String, name: String): DataResult<Group> =
        synchronized(backend.lock) {
            val me = backend.meOrNull() ?: return@synchronized unauthorized()
            if (name.isBlank()) return@synchronized validation("a group name is required")
            val stored = backend.groupsById[groupId] ?: return@synchronized notFound("group")
            val member = stored.members.firstOrNull { it.userId == me }
                ?: return@synchronized notFound("group")
            if (member.role != "owner" && member.role != "admin") {
                return@synchronized forbidden("only an owner or an admin can rename a group")
            }
            val renamed = InMemoryBackend.StoredGroup(
                group = stored.group.copy(name = name.trim()),
                members = stored.members,
                joinCode = stored.joinCode,
            )
            backend.groupsById[groupId] = renamed
            DataResult.Success(view(renamed, me))
        }

    override suspend fun setDescription(groupId: String, description: String?): DataResult<Group> =
        synchronized(backend.lock) {
            val me = backend.meOrNull() ?: return@synchronized unauthorized()
            val stored = backend.groupsById[groupId] ?: return@synchronized notFound("group")
            val member = stored.members.firstOrNull { it.userId == me }
                ?: return@synchronized notFound("group")
            if (member.role != "owner" && member.role != "admin") {
                return@synchronized forbidden("only an owner or an admin can change the group description")
            }
            // An empty string clears it, the same way the deployed service reads it.
            val text = description?.trim()?.takeIf { it.isNotEmpty() }
            val updated = InMemoryBackend.StoredGroup(
                group = stored.group.copy(description = text),
                members = stored.members,
                joinCode = stored.joinCode,
            )
            backend.groupsById[groupId] = updated
            DataResult.Success(view(updated, me))
        }

    override suspend fun setAvatar(groupId: String, mediaId: String?): DataResult<Group> =
        synchronized(backend.lock) {
            val me = backend.meOrNull() ?: return@synchronized unauthorized()
            val stored = backend.groupsById[groupId] ?: return@synchronized notFound("group")
            val member = stored.members.firstOrNull { it.userId == me }
                ?: return@synchronized notFound("group")
            if (member.role != "owner" && member.role != "admin") {
                return@synchronized forbidden("only an owner or an admin can change the group picture")
            }
            val url = mediaId?.trim()?.takeIf { it.isNotEmpty() }?.let { "https://media.invalid/$it" }
            val updated = InMemoryBackend.StoredGroup(
                group = stored.group.copy(avatarUrl = url),
                members = stored.members,
                joinCode = stored.joinCode,
            )
            backend.groupsById[groupId] = updated
            DataResult.Success(view(updated, me))
        }

    override suspend fun invite(groupId: String, userIds: List<String>): DataResult<InviteOutcome> =
        synchronized(backend.lock) {
            val me = backend.meOrNull() ?: return@synchronized unauthorized()
            val stored = backend.groupsById[groupId] ?: return@synchronized notFound("group")
            if (stored.members.none { it.userId == me }) return@synchronized notFound("group")
            val wanted = userIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            if (wanted.isEmpty()) return@synchronized validation("at least one person is required")
            // The deployed service creates an invite only for an existing friend and answers an
            // empty created list for everyone else, with no error. The fake does the same so the
            // UI is written against the behaviour it will actually meet.
            val created = wanted
                .filter { backend.users.containsKey(it) && backend.areFriends(me, it) }
                .map { userId ->
                    val invite = InMemoryBackend.StoredInvite(
                        id = backend.nextId("inv"),
                        groupId = groupId,
                        userId = userId,
                        status = "pending",
                        createdAt = backend.now(),
                    )
                    backend.invites[invite.id] = invite
                    invite.id
                }
            DataResult.Success(InviteOutcome(created))
        }

    override suspend fun acceptInvite(inviteId: String): DataResult<Group> = synchronized(backend.lock) {
        val me = backend.meOrNull() ?: return@synchronized unauthorized()
        val invite = backend.invites[inviteId] ?: return@synchronized notFound("invite")
        if (invite.userId != me) return@synchronized notFound("invite")
        if (invite.status != "pending") return@synchronized conflict("invite already handled")
        val stored = backend.groupsById[invite.groupId] ?: return@synchronized notFound("group")
        invite.status = "accepted"
        if (stored.members.none { it.userId == me }) {
            stored.members += GroupMember(
                userId = me,
                displayName = backend.users.getValue(me).displayName,
                avatarUrl = null,
                role = "member",
                joinedAt = backend.now(),
                points = backend.balanceOf(me),
            )
            backend.conversations.values
                .filter { it.type == "group" && it.groupId == stored.group.id }
                .forEach { it.memberIds += me }
        }
        DataResult.Success(view(stored, me))
    }

    override suspend fun kick(groupId: String, userId: String): DataResult<Unit> = synchronized(backend.lock) {
        val me = backend.meOrNull() ?: return@synchronized unauthorized()
        val stored = backend.groupsById[groupId] ?: return@synchronized notFound("group")
        val mine = stored.members.firstOrNull { it.userId == me }
            ?: return@synchronized notFound("group")
        if (mine.role != "owner" && mine.role != "admin") {
            return@synchronized forbidden("you do not have permission in this group")
        }
        val target = stored.members.firstOrNull { it.userId == userId }
            ?: return@synchronized notFound("member")
        if (target.role == "owner") return@synchronized forbidden("the owner cannot be removed")
        stored.members.removeAll { it.userId == userId }
        backend.conversations.values
            .filter { it.type == "group" && it.groupId == groupId }
            .forEach { it.memberIds -= userId }
        DataResult.Success(Unit)
    }

    override suspend fun setMemberSwitches(
        groupId: String,
        membersCanSend: Boolean?,
        membersCanEditInfo: Boolean?,
        membersCanAddMembers: Boolean?,
        membersCanInviteByLink: Boolean?,
    ): DataResult<Group> = synchronized(backend.lock) {
        val me = backend.meOrNull() ?: return@synchronized unauthorized()
        val stored = backend.groupsById[groupId] ?: return@synchronized notFound("group")
        val mine = stored.members.firstOrNull { it.userId == me }
            ?: return@synchronized notFound("group")
        // A member may not grant themselves the power, even with edit-info on.
        if (mine.role != "owner" && mine.role != "admin") {
            return@synchronized forbidden("only the owner or an admin can change this group's permissions")
        }
        if (membersCanSend == null && membersCanEditInfo == null &&
            membersCanAddMembers == null && membersCanInviteByLink == null
        ) {
            return@synchronized validation("no switch to change")
        }
        stored.group = stored.group.copy(
            membersCanSend = membersCanSend ?: stored.group.membersCanSend,
            membersCanEditInfo = membersCanEditInfo ?: stored.group.membersCanEditInfo,
            membersCanAddMembers = membersCanAddMembers ?: stored.group.membersCanAddMembers,
            membersCanInviteByLink = membersCanInviteByLink ?: stored.group.membersCanInviteByLink,
        )
        DataResult.Success(view(stored, me))
    }

    override suspend fun setMemberRole(
        groupId: String,
        userId: String,
        role: String,
        permissions: AdminRights?,
    ): DataResult<GroupRoleChange> = synchronized(backend.lock) {
        val me = backend.meOrNull() ?: return@synchronized unauthorized()
        val wanted = role.trim().lowercase(Locale.US)
        if (wanted != "admin" && wanted != "member") {
            return@synchronized validation("a role is admin or member")
        }
        val stored = backend.groupsById[groupId] ?: return@synchronized notFound("group")
        val mine = stored.members.firstOrNull { it.userId == me }
            ?: return@synchronized notFound("group")
        if (mine.role != "owner") return@synchronized forbidden("you do not have permission in this group")
        val index = stored.members.indexOfFirst { it.userId == userId }
        if (index < 0) return@synchronized notFound("member")
        if (stored.members[index].role == "owner") {
            return@synchronized forbidden("the owner's role cannot be changed")
        }
        // Rights are read only when promoting, and a promotion with none named grants all four.
        val rights = when (wanted) {
            "admin" -> permissions ?: AdminRights.ALL
            else -> null
        }
        stored.members[index] = stored.members[index].copy(role = wanted, permissions = rights)
        DataResult.Success(GroupRoleChange(userId, wanted))
    }

    override suspend fun leave(groupId: String): DataResult<Unit> = synchronized(backend.lock) {
        val me = backend.meOrNull() ?: return@synchronized unauthorized()
        val stored = backend.groupsById[groupId] ?: return@synchronized notFound("group")
        val member = stored.members.firstOrNull { it.userId == me }
            ?: return@synchronized notFound("group")
        if (member.role == "owner") {
            // The live service answers 403 forbidden here, not 409.
            return@synchronized forbidden("transfer ownership or delete the group first")
        }
        stored.members.removeAll { it.userId == me }
        backend.conversations.values
            .filter { it.type == "group" && it.groupId == groupId }
            .forEach { it.memberIds -= me }
        DataResult.Success(Unit)
    }

    private fun view(stored: InMemoryBackend.StoredGroup, viewer: String): Group {
        val role = stored.members.firstOrNull { it.userId == viewer }?.role ?: "member"
        return stored.group.copy(
            memberCount = stored.members.size,
            myRole = role,
            joinCode = stored.joinCode,
        )
    }

    // --- deleting, the shared board, challenges, the khatma and reminders --------------------

    override suspend fun delete(groupId: String): DataResult<Unit> = synchronized(backend.lock) {
        val me = backend.meOrNull() ?: return@synchronized unauthorized()
        val stored = backend.groupsById[groupId] ?: return@synchronized notFound("group")
        val mine = stored.members.firstOrNull { it.userId == me }
            ?: return@synchronized notFound("group")
        if (mine.role != "owner") return@synchronized forbidden("only the owner can delete a group")
        // The group, its roster, its pending invites and its conversation go together: the server
        // deletes the group row and the rest hangs off it by foreign key.
        backend.groupsById.remove(groupId)
        backend.invites.values.removeAll { it.groupId == groupId }
        backend.conversations.values.removeAll { it.type == "group" && it.groupId == groupId }
        backend.challenges.values.removeAll { it.groupId == groupId }
        backend.khatmas.values.removeAll { it.groupId == groupId }
        backend.reminders.values.removeAll { it.groupId == groupId }
        DataResult.Success(Unit)
    }

    override suspend fun leaderboard(groupId: String): DataResult<List<GroupStanding>> =
        synchronized(backend.lock) {
            val me = backend.meOrNull() ?: return@synchronized unauthorized()
            val stored = backend.groupsById[groupId] ?: return@synchronized notFound("group")
            if (stored.members.none { it.userId == me }) return@synchronized notFound("group")
            val rows = stored.members
                .map { member ->
                    GroupStanding(
                        userId = member.userId,
                        displayName = member.displayName,
                        avatarUrl = member.avatarUrl,
                        points = backend.balanceOf(member.userId),
                    )
                }
                .sortedWith(compareByDescending<GroupStanding> { it.points }.thenBy { it.displayName })
            DataResult.Success(rows)
        }

    override suspend fun challenges(groupId: String): DataResult<List<GroupChallenge>> =
        synchronized(backend.lock) {
            val me = backend.meOrNull() ?: return@synchronized unauthorized()
            val stored = backend.groupsById[groupId] ?: return@synchronized notFound("group")
            if (stored.members.none { it.userId == me }) return@synchronized notFound("group")
            val rows = backend.challenges.values
                .filter { it.groupId == groupId }
                .map { challengeView(it) }
            DataResult.Success(rows)
        }

    override suspend fun createChallenge(
        groupId: String,
        title: String,
        description: String?,
        targetType: String,
        targetValue: Int,
        startsAt: String,
        endsAt: String,
    ): DataResult<GroupChallenge> = synchronized(backend.lock) {
        val me = backend.meOrNull() ?: return@synchronized unauthorized()
        val stored = backend.groupsById[groupId] ?: return@synchronized notFound("group")
        val mine = stored.members.firstOrNull { it.userId == me }
            ?: return@synchronized notFound("group")
        if (mine.role != "owner" && mine.role != "admin") {
            return@synchronized forbidden("only an owner or an admin can start a challenge")
        }
        if (title.trim().length < 2) return@synchronized validation("a challenge title is 2 to 80 characters")
        if (targetType !in GroupChallenge.TARGET_TYPES) {
            return@synchronized validation("unknown challenge target type: $targetType")
        }
        if (targetValue < 1) return@synchronized validation("a challenge target is at least one")
        val created = InMemoryBackend.StoredChallenge(
            id = backend.nextId("chl"),
            groupId = groupId,
            title = title.trim(),
            description = description,
            targetType = targetType,
            targetValue = targetValue,
            startsAt = startsAt,
            endsAt = endsAt,
            createdAt = backend.now(),
        )
        backend.challenges[created.id] = created
        DataResult.Success(challengeView(created))
    }

    override suspend fun challenge(challengeId: String): DataResult<GroupChallenge> =
        synchronized(backend.lock) {
            val me = backend.meOrNull() ?: return@synchronized unauthorized()
            val stored = backend.challenges[challengeId] ?: return@synchronized notFound("challenge")
            val group = backend.groupsById[stored.groupId] ?: return@synchronized notFound("challenge")
            if (group.members.none { it.userId == me }) return@synchronized notFound("challenge")
            DataResult.Success(challengeView(stored))
        }

    override suspend fun joinChallenge(challengeId: String): DataResult<Unit> =
        synchronized(backend.lock) {
            val me = backend.meOrNull() ?: return@synchronized unauthorized()
            val stored = backend.challenges[challengeId] ?: return@synchronized notFound("challenge")
            val group = backend.groupsById[stored.groupId] ?: return@synchronized notFound("challenge")
            if (group.members.none { it.userId == me }) return@synchronized notFound("challenge")
            stored.participants.getOrPut(me) { 0 }
            DataResult.Success(Unit)
        }

    override suspend fun khatma(groupId: String): DataResult<GroupKhatma?> = synchronized(backend.lock) {
        val me = backend.meOrNull() ?: return@synchronized unauthorized()
        val stored = backend.groupsById[groupId] ?: return@synchronized notFound("group")
        if (stored.members.none { it.userId == me }) return@synchronized notFound("group")
        val latest = backend.khatmas.values.filter { it.groupId == groupId }.maxByOrNull { it.createdAt }
            ?: return@synchronized DataResult.Success(null)
        DataResult.Success(khatmaView(latest))
    }

    override suspend fun startKhatma(groupId: String): DataResult<GroupKhatma> =
        synchronized(backend.lock) {
            val me = backend.meOrNull() ?: return@synchronized unauthorized()
            val stored = backend.groupsById[groupId] ?: return@synchronized notFound("group")
            val mine = stored.members.firstOrNull { it.userId == me }
                ?: return@synchronized notFound("group")
            if (mine.role != "owner" && mine.role != "admin") {
                return@synchronized forbidden("only an owner or an admin can start a khatma")
            }
            if (stored.members.isEmpty()) return@synchronized validation("a khatma needs members")
            val khatma = InMemoryBackend.StoredKhatma(
                id = backend.nextId("kht"),
                groupId = groupId,
                totalPages = KHATMA_PAGES,
                createdAt = backend.now(),
            )
            val per = (KHATMA_PAGES + stored.members.size - 1) / stored.members.size
            stored.members.forEachIndexed { index, member ->
                val from = index * per + 1
                if (from > KHATMA_PAGES) return@forEachIndexed
                val to = minOf(KHATMA_PAGES, (index + 1) * per)
                khatma.ranges[member.userId] = from..to
                khatma.pagesRead[member.userId] = 0
            }
            backend.khatmas[khatma.id] = khatma
            DataResult.Success(khatmaView(khatma))
        }

    override suspend fun reportKhatmaPages(groupId: String, pagesRead: Int): DataResult<GroupKhatma> =
        synchronized(backend.lock) {
            val me = backend.meOrNull() ?: return@synchronized unauthorized()
            if (pagesRead < 0) return@synchronized validation("pages read cannot be negative")
            val stored = backend.groupsById[groupId] ?: return@synchronized notFound("group")
            if (stored.members.none { it.userId == me }) return@synchronized notFound("group")
            val latest = backend.khatmas.values.filter { it.groupId == groupId }.maxByOrNull { it.createdAt }
                ?: return@synchronized notFound("khatma")
            val range = latest.ranges[me] ?: return@synchronized notFound("khatma assignment")
            latest.pagesRead[me] = pagesRead.coerceIn(0, range.last - range.first + 1)
            DataResult.Success(khatmaView(latest))
        }

    override suspend fun remind(
        groupId: String,
        text: String,
        scheduledAt: String,
        repeat: String,
    ): DataResult<GroupReminder> = synchronized(backend.lock) {
        val me = backend.meOrNull() ?: return@synchronized unauthorized()
        val stored = backend.groupsById[groupId] ?: return@synchronized notFound("group")
        val mine = stored.members.firstOrNull { it.userId == me }
            ?: return@synchronized notFound("group")
        if (mine.role != "owner" && mine.role != "admin") {
            return@synchronized forbidden("only an owner or an admin can set a reminder")
        }
        if (text.trim().isEmpty()) return@synchronized validation("a reminder needs its text")
        if (scheduledAt.isBlank()) return@synchronized validation("a reminder needs a time")
        val rule = if (repeat == GroupReminder.DAILY) GroupReminder.DAILY else GroupReminder.ONCE
        val reminder = InMemoryBackend.StoredReminder(
            id = backend.nextId("rmd"),
            groupId = groupId,
            text = text.trim(),
            scheduledAt = scheduledAt,
            repeat = rule,
            createdAt = backend.now(),
        )
        backend.reminders[reminder.id] = reminder
        DataResult.Success(GroupReminder(reminder.id, reminder.text, reminder.scheduledAt, reminder.repeat))
    }

    private fun challengeView(stored: InMemoryBackend.StoredChallenge): GroupChallenge =
        GroupChallenge(
            id = stored.id,
            groupId = stored.groupId,
            title = stored.title,
            description = stored.description,
            targetType = stored.targetType,
            targetValue = stored.targetValue,
            startsAt = stored.startsAt,
            endsAt = stored.endsAt,
            participants = stored.participants.map { (userId, progress) ->
                ChallengeProgress(
                    userId = userId,
                    displayName = backend.users[userId]?.displayName ?: "",
                    progress = progress,
                )
            },
        )

    private fun khatmaView(stored: InMemoryBackend.StoredKhatma): GroupKhatma = GroupKhatma(
        id = stored.id,
        groupId = stored.groupId,
        totalPages = stored.totalPages,
        pagesRead = stored.pagesRead.values.sum(),
        assignments = stored.ranges.map { (userId, range) ->
            KhatmaAssignment(
                userId = userId,
                displayName = backend.users[userId]?.displayName ?: "",
                fromPage = range.first,
                toPage = range.last,
                pagesRead = stored.pagesRead[userId] ?: 0,
            )
        },
        createdAt = stored.createdAt,
    )

    private companion object {
        /** The Quran's 604 pages, the division the server splits. */
        const val KHATMA_PAGES = 604
    }
}
