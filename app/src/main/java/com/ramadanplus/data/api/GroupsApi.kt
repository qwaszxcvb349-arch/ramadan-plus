package com.ramadanplus.data.api

import com.ramadanplus.data.DataResult
import com.ramadanplus.data.model.AdminRights
import com.ramadanplus.data.model.Group
import com.ramadanplus.data.model.GroupChallenge
import com.ramadanplus.data.model.GroupKhatma
import com.ramadanplus.data.model.GroupMember
import com.ramadanplus.data.model.GroupReminder
import com.ramadanplus.data.model.GroupStanding
import com.ramadanplus.data.model.GroupRoleChange
import com.ramadanplus.data.model.JoinCodeReset
import com.ramadanplus.data.model.JoinOutcome
import com.ramadanplus.data.model.JoinRequest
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

    /**
     * `POST /groups/{id}/invites/reset`: rotates the join code and answers the new one.
     *
     * Owner or admin only, and the old code stops working the moment this returns. Proven on the
     * deployed service; a plain member gets `forbidden` and a stranger `not_found`.
     */
    suspend fun resetInviteCode(groupId: String): DataResult<JoinCodeReset>

    /**
     * `POST /groups/join`: `conflict` when already a member.
     *
     * A group with join requests on answers a pending request instead of adding the person, so the
     * answer is a [JoinOutcome] rather than a group: the screen has to say "طلبك مستني الموافقة",
     * not pretend the join happened.
     */
    suspend fun join(joinCode: String): DataResult<JoinOutcome>

    /**
     * Turns the join queue on or off for a group: `PATCH /groups/{id}` with `join_requests_enabled`.
     *
     * The spec defines the flag and its default without naming the route that sets it. The field is
     * confirmed on this route against the running backend - a PATCH with `{"join_requests_enabled":
     * true}` answered `200 {"join_requests_enabled":true}`, and a join attempt after it answered
     * `201 pending` - so the screen's switch is real and not a decoration.
     */
    suspend fun setJoinRequests(groupId: String, enabled: Boolean): DataResult<Group>

    /**
     * Sets the group's disappearing-message timer: `PATCH /groups/{id}` with `disappearing_seconds`.
     *
     * The server takes only 0, 86400, 604800 and 7776000 and answers `400` for anything else rather
     * than rounding, so the app offers exactly those four and never sends a number it computed.
     * Owner, or an admin with `can_edit_info`.
     */
    suspend fun setDisappearing(groupId: String, seconds: Int): DataResult<Group>

    /**
     * `GET /groups/{id}/join-requests`: who is waiting, oldest first.
     *
     * Whoever may add members may read it: the owner, an admin with can_add_members, or a member
     * while members_can_add_members is on. A non-member gets `not_found`, so the route never
     * confirms a group exists.
     */
    suspend fun joinRequests(groupId: String): DataResult<List<JoinRequest>>

    /** `POST /groups/{id}/join-requests/{request_id}/approve`: adds them and writes the system line. */
    suspend fun approveJoinRequest(groupId: String, requestId: String): DataResult<Unit>

    /** `POST /groups/{id}/join-requests/{request_id}/reject`: nothing is written to the chat. */
    suspend fun rejectJoinRequest(groupId: String, requestId: String): DataResult<Unit>

    /** `GET /groups/{id}/members`. */
    suspend fun members(groupId: String, cursor: String? = null): DataResult<Page<GroupMember>>

    /** `PATCH /groups/{id}` with a new name. Admin or owner only. */
    suspend fun rename(groupId: String, name: String): DataResult<Group>

    /**
     * `PATCH /groups/{id}` with a new description; an empty string clears it, and null is refused.
     *
     * The same route the name uses, with the same `description` key the create call already posts.
     * Whether the deployed service reads that key on an update is not yet confirmed in its contract,
     * so a refusal comes back as the service's own error and the screen repeats it rather than
     * claiming the description was saved.
     */
    suspend fun setDescription(groupId: String, description: String?): DataResult<Group>

    /**
     * `PATCH /groups/{id}` with whichever of the four member switches changed.
     *
     * Only the switch being changed is sent. Owner or admin only, and a plain member is refused
     * even when members_can_edit_info is on, because otherwise a member could grant themselves the
     * power. Answers the whole group back, so the screen reads the server's values, not its own.
     */
    suspend fun setMemberSwitches(
        groupId: String,
        membersCanSend: Boolean? = null,
        membersCanEditInfo: Boolean? = null,
        membersCanAddMembers: Boolean? = null,
        membersCanInviteByLink: Boolean? = null,
    ): DataResult<Group>

    /** `PATCH /groups/{id}` with `avatar_media_id`, or null to remove the group's picture. */
    suspend fun setAvatar(groupId: String, mediaId: String?): DataResult<Group>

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

    /**
     * `PATCH /groups/{id}/members/{user_id}` with `admin` or `member`. Owner only.
     *
     * [permissions] is read only when promoting. Null means "no rights named", which grants all
     * four, the way a promotion worked before rights existed.
     */
    suspend fun setMemberRole(
        groupId: String,
        userId: String,
        role: String,
        permissions: AdminRights? = null,
    ): DataResult<GroupRoleChange>

    /** `POST /groups/{id}/leave`. */
    suspend fun leave(groupId: String): DataResult<Unit>

    /**
     * `DELETE /groups/{id}`: owner only, and it takes the group and its roster with it.
     * The conversation is the server's to clean up; the screen does not promise anything about it.
     */
    suspend fun delete(groupId: String): DataResult<Unit>

    /**
     * `GET /groups/{id}/leaderboard`: the members ordered by points, which is the group's shared
     * board. The server owns the order and the numbers; the screen only draws them.
     */
    suspend fun leaderboard(groupId: String): DataResult<List<GroupStanding>>

    /**
     * `GET /groups/{id}/challenges`.
     *
     * **The deployed service does not answer this list yet** - the contract in section 5 has
     * `POST` for a challenge and `GET /challenges/{id}` for one, but no list per group. A `404`
     * therefore reads as "no challenges", never as an error, and the screen says the same thing
     * either way. The route is three lines on the server; until it lands, a challenge is visible
     * on the phone that created it and to nobody else.
     */
    suspend fun challenges(groupId: String): DataResult<List<GroupChallenge>>

    /** `POST /groups/{id}/challenges`: owner or admin. */
    suspend fun createChallenge(
        groupId: String,
        title: String,
        description: String?,
        targetType: String,
        targetValue: Int,
        startsAt: String,
        endsAt: String,
    ): DataResult<GroupChallenge>

    /** `GET /challenges/{id}`: the challenge with every participant's progress. */
    suspend fun challenge(challengeId: String): DataResult<GroupChallenge>

    /** `POST /challenges/{id}/join`: a member joins; joining twice is not an error. */
    suspend fun joinChallenge(challengeId: String): DataResult<Unit>

    /**
     * `GET /groups/{id}/khatma`: the group's latest khatma, or `null` when the group has none.
     *
     * The server answers `404` for a group that never started one, which is an ordinary state
     * and not a failure, so it comes back as a success holding null and the screen draws the
     * "start one" card instead of an error line.
     */
    suspend fun khatma(groupId: String): DataResult<GroupKhatma?>

    /** `POST /groups/{id}/khatma`: owner or admin splits 604 pages across the members. */
    suspend fun startKhatma(groupId: String): DataResult<GroupKhatma>

    /**
     * `POST /groups/{id}/khatma/progress` with how many of your own pages you have read.
     * The server caps it at your share and answers the whole khatma back.
     */
    suspend fun reportKhatmaPages(groupId: String, pagesRead: Int): DataResult<GroupKhatma>

    /**
     * `POST /groups/{id}/reminders`: owner or admin sets a reminder for the group.
     *
     * The server stores it. Nothing in the app delivers it to the other members yet - there is no
     * push and no notification engine in this build - so the screen draws it on the device that
     * set it and says so rather than promising a reminder nobody receives.
     */
    suspend fun remind(
        groupId: String,
        text: String,
        scheduledAt: String,
        repeat: String = GroupReminder.ONCE,
    ): DataResult<GroupReminder>
}
