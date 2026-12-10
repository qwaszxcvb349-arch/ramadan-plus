package com.ramadanplus.data.api

import com.ramadanplus.data.DataResult
import com.ramadanplus.data.model.Group
import com.ramadanplus.data.model.GroupMember
import com.ramadanplus.data.model.GroupRoleChange
import com.ramadanplus.data.model.InviteOutcome
import com.ramadanplus.data.model.Page

/**
 * Groups: creating one, joining by code, inviting, members, roles, kicking, leaving.
 * Contract: section 5 of `API_SPECIFICATION.md`.
 *
 * The owner cannot leave without transferring ownership or deleting the group, so [leave]
 * returns `conflict` for an owner: the screen has to offer one of those two instead of
 * pretending the leave worked.
 */
interface GroupsApi {

    /** `POST /groups`: the caller becomes the owner, and a join code and conversation are created. */
    suspend fun create(name: String, description: String? = null): DataResult<Group>

    /** `GET /groups`: my groups with member count, my role and the last message time. */
    suspend fun mine(cursor: String? = null): DataResult<Page<Group>>

    /** `GET /groups/{id}`: members only. A non-member gets `not_found`. */
    suspend fun group(groupId: String): DataResult<Group>

    /** `POST /groups/join`: `conflict` when already a member. */
    suspend fun join(joinCode: String): DataResult<Group>

    /** `GET /groups/{id}/members`. */
    suspend fun members(groupId: String, cursor: String? = null): DataResult<Page<GroupMember>>

    /** `PATCH /groups/{id}` with a new name. Admin or owner only. */
    suspend fun rename(groupId: String, name: String): DataResult<Group>

    /**
     * `POST /groups/{id}/invites` with `{user_ids}`. Answers the ids of the invites it created.
     *
     * An empty [InviteOutcome.created] means no invite was sent: the deployed service drops an
     * invite to a non-friend without an error, so the screen must check [InviteOutcome.sent].
     */
    suspend fun invite(groupId: String, userIds: List<String>): DataResult<InviteOutcome>

    /** `POST /groups/invites/{invite_id}/accept` -> the group. `conflict` once already handled. */
    suspend fun acceptInvite(inviteId: String): DataResult<Group>

    /** `DELETE /groups/{id}/members/{user_id}`: kick. `forbidden` when the target owns the group. */
    suspend fun kick(groupId: String, userId: String): DataResult<Unit>

    /** `PATCH /groups/{id}/members/{user_id}` with `admin` or `member`. Owner only. */
    suspend fun setMemberRole(groupId: String, userId: String, role: String): DataResult<GroupRoleChange>

    /** `POST /groups/{id}/leave`. */
    suspend fun leave(groupId: String): DataResult<Unit>
}
