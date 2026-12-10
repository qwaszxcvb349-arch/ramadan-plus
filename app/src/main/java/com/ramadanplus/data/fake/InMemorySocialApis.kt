package com.ramadanplus.data.fake

import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.FriendsApi
import com.ramadanplus.data.api.GroupsApi
import com.ramadanplus.data.model.FriendAcceptance
import com.ramadanplus.data.model.FriendRequest
import com.ramadanplus.data.model.Group
import com.ramadanplus.data.model.GroupMember
import com.ramadanplus.data.model.GroupRoleChange
import com.ramadanplus.data.model.InviteOutcome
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

    override suspend fun remove(userId: String): DataResult<Unit> = synchronized(backend.lock) {
        val me = backend.meOrNull() ?: return@synchronized unauthorized()
        if (!backend.areFriends(me, userId)) return@synchronized notFound("friendship")
        backend.friendships -= backend.friendKey(me, userId)
        DataResult.Success(Unit)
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
                joinCode = backend.newFriendCode(),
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

    override suspend fun join(joinCode: String): DataResult<Group> = synchronized(backend.lock) {
        val me = backend.meOrNull() ?: return@synchronized unauthorized()
        val code = joinCode.trim()
        if (code.isEmpty()) return@synchronized validation("a join code is required")
        val stored = backend.groupsById.values.firstOrNull { it.joinCode == code }
            ?: return@synchronized notFound("group")
        if (stored.members.any { it.userId == me }) return@synchronized conflict("you are already a member")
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
        DataResult.Success(view(stored, me))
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

    override suspend fun setMemberRole(
        groupId: String,
        userId: String,
        role: String,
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
        stored.members[index] = stored.members[index].copy(role = wanted)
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
}
