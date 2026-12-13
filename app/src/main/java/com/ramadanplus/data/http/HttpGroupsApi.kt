package com.ramadanplus.data.http

import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.GroupsApi
import com.ramadanplus.data.json.JsonValue
import com.ramadanplus.data.json.array
import com.ramadanplus.data.json.jsonArray
import com.ramadanplus.data.json.jsonNumber
import com.ramadanplus.data.json.jsonObject
import com.ramadanplus.data.json.jsonString
import com.ramadanplus.data.json.nested
import com.ramadanplus.data.json.requiredString
import com.ramadanplus.data.json.string
import com.ramadanplus.data.model.AdminRights
import com.ramadanplus.data.model.Group
import com.ramadanplus.data.model.GroupChallenge
import com.ramadanplus.data.model.GroupKhatma
import com.ramadanplus.data.model.GroupMember
import com.ramadanplus.data.model.GroupReminder
import com.ramadanplus.data.model.GroupRoleChange
import com.ramadanplus.data.model.GroupStanding
import com.ramadanplus.data.model.InviteOutcome
import com.ramadanplus.data.model.JoinCodeReset
import com.ramadanplus.data.model.JoinOutcome
import com.ramadanplus.data.model.JoinRequest
import com.ramadanplus.data.model.Page
import com.ramadanplus.data.net.ApiClient
import java.util.Locale

/** The contract's group endpoints (section 5). */
class HttpGroupsApi(private val client: ApiClient) : GroupsApi {

    override suspend fun create(name: String, description: String?): DataResult<Group> {
        if (name.isBlank()) return DataResult.Failure(DataError.Validation("a group name is required"))
        return client.post(
            "/groups",
            jsonObject(
                "name" to jsonString(name.trim()),
                "description" to jsonString(description),
                "visibility" to jsonString("private"),
            ),
        ) { json -> Group.read(json) }
    }

    override suspend fun mine(cursor: String?): DataResult<Page<Group>> =
        client.get("/groups", mapOf("cursor" to cursor)) { json -> Page.read(json) { Group.read(it) } }

    override suspend fun group(groupId: String): DataResult<Group> {
        badPathId(groupId, "group id")?.let { return DataResult.Failure(it) }
        return client.get("/groups/$groupId") { json -> Group.read(json) }
    }

    override suspend fun join(joinCode: String): DataResult<JoinOutcome> {
        val code = joinCode.trim()
        if (code.isEmpty()) return DataResult.Failure(DataError.Validation("a join code is required"))
        return client.post("/groups/join", jsonObject("join_code" to jsonString(code))) { json ->
            // The same call answers one of two things, and the body says which: a group means you are
            // in, `status: pending` means the group files requests and yours is waiting.
            if (json.string("status") == "pending") {
                val group = json.nested("group")
                JoinOutcome.Pending(
                    requestId = json.requiredString("request_id"),
                    groupId = group?.string("id") ?: "",
                    groupName = group?.string("name") ?: "المجموعة",
                )
            } else {
                JoinOutcome.Joined(Group.read(json))
            }
        }
    }

    override suspend fun joinRequests(groupId: String): DataResult<List<JoinRequest>> {
        badPathId(groupId, "group id")?.let { return DataResult.Failure(it) }
        return client.get("/groups/$groupId/join-requests") { json ->
            json.array("items").map { JoinRequest.read(it) }
        }
    }

    override suspend fun approveJoinRequest(groupId: String, requestId: String): DataResult<Unit> {
        badPathId(groupId, "group id")?.let { return DataResult.Failure(it) }
        badPathId(requestId, "request id")?.let { return DataResult.Failure(it) }
        return client.post("/groups/$groupId/join-requests/$requestId/approve", null) { }
    }

    override suspend fun rejectJoinRequest(groupId: String, requestId: String): DataResult<Unit> {
        badPathId(groupId, "group id")?.let { return DataResult.Failure(it) }
        badPathId(requestId, "request id")?.let { return DataResult.Failure(it) }
        return client.post("/groups/$groupId/join-requests/$requestId/reject", null) { }
    }

    override suspend fun resetInviteCode(groupId: String): DataResult<JoinCodeReset> {
        badPathId(groupId, "group id")?.let { return DataResult.Failure(it) }
        return client.post("/groups/$groupId/invites/reset", null) { json -> JoinCodeReset.read(json) }
    }

    override suspend fun members(groupId: String, cursor: String?): DataResult<Page<GroupMember>> {
        badPathId(groupId, "group id")?.let { return DataResult.Failure(it) }
        return client.get("/groups/$groupId/members", mapOf("cursor" to cursor)) { json ->
            Page.read(json) { GroupMember.read(it) }
        }
    }

    override suspend fun rename(groupId: String, name: String): DataResult<Group> {
        badPathId(groupId, "group id")?.let { return DataResult.Failure(it) }
        if (name.isBlank()) return DataResult.Failure(DataError.Validation("a group name is required"))
        return client.patch("/groups/$groupId", jsonObject("name" to jsonString(name.trim()))) { json ->
            Group.read(json)
        }
    }

    override suspend fun setDescription(groupId: String, description: String?): DataResult<Group> {
        badPathId(groupId, "group id")?.let { return DataResult.Failure(it) }
        // The contract clears a description with an empty string, not with null: null on this route
        // is refused rather than read as "remove it".
        val text = description?.trim().orEmpty()
        val body = JsonValue.Obj(mapOf("description" to JsonValue.Str(text)))
        return client.patch("/groups/$groupId", body) { json -> Group.read(json) }
    }

    override suspend fun setAvatar(groupId: String, mediaId: String?): DataResult<Group> {
        badPathId(groupId, "group id")?.let { return DataResult.Failure(it) }
        val id = mediaId?.trim()
        if (mediaId != null && id.isNullOrEmpty()) {
            return DataResult.Failure(DataError.Validation("a media id is required"))
        }
        val body = JsonValue.Obj(
            mapOf("avatar_media_id" to (id?.let { JsonValue.Str(it) } ?: JsonValue.Null)),
        )
        return client.patch("/groups/$groupId", body) { json -> Group.read(json) }
    }

    override suspend fun invite(groupId: String, userIds: List<String>): DataResult<InviteOutcome> {
        badPathId(groupId, "group id")?.let { return DataResult.Failure(it) }
        val ids = userIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (ids.isEmpty()) return DataResult.Failure(DataError.Validation("at least one person is required"))
        for (id in ids) badPathId(id, "user id")?.let { return DataResult.Failure(it) }
        return client.post(
            "/groups/$groupId/invites",
            jsonObject("user_ids" to jsonArray(ids.map { jsonString(it) })),
        ) { json -> InviteOutcome.read(json) }
    }

    override suspend fun acceptInvite(inviteId: String): DataResult<Group> {
        badPathId(inviteId, "invite id")?.let { return DataResult.Failure(it) }
        return client.post("/groups/invites/$inviteId/accept") { json -> Group.read(json) }
    }

    override suspend fun kick(groupId: String, userId: String): DataResult<Unit> {
        badPathId(groupId, "group id")?.let { return DataResult.Failure(it) }
        badPathId(userId, "user id")?.let { return DataResult.Failure(it) }
        return client.delete("/groups/$groupId/members/$userId")
    }

    override suspend fun setMemberSwitches(
        groupId: String,
        membersCanSend: Boolean?,
        membersCanEditInfo: Boolean?,
        membersCanAddMembers: Boolean?,
        membersCanInviteByLink: Boolean?,
    ): DataResult<Group> {
        badPathId(groupId, "group id")?.let { return DataResult.Failure(it) }
        val fields = buildMap<String, JsonValue> {
            membersCanSend?.let { put("members_can_send", JsonValue.Bool(it)) }
            membersCanEditInfo?.let { put("members_can_edit_info", JsonValue.Bool(it)) }
            membersCanAddMembers?.let { put("members_can_add_members", JsonValue.Bool(it)) }
            membersCanInviteByLink?.let { put("members_can_invite_by_link", JsonValue.Bool(it)) }
        }
        if (fields.isEmpty()) return DataResult.Failure(DataError.Validation("no switch to change"))
        return client.patch("/groups/$groupId", JsonValue.Obj(fields)) { json -> Group.read(json) }
    }

    override suspend fun setJoinRequests(groupId: String, enabled: Boolean): DataResult<Group> {
        badPathId(groupId, "group id")?.let { return DataResult.Failure(it) }
        return client.patch(
            "/groups/$groupId",
            jsonObject("join_requests_enabled" to JsonValue.Bool(enabled)),
        ) { json -> Group.read(json) }
    }

    override suspend fun setDisappearing(groupId: String, seconds: Int): DataResult<Group> {
        badPathId(groupId, "group id")?.let { return DataResult.Failure(it) }
        return client.patch(
            "/groups/$groupId",
            jsonObject("disappearing_seconds" to jsonNumber(seconds)),
        ) { json -> Group.read(json) }
    }

    override suspend fun setMemberRole(
        groupId: String,
        userId: String,
        role: String,
        permissions: AdminRights?,
    ): DataResult<GroupRoleChange> {
        badPathId(groupId, "group id")?.let { return DataResult.Failure(it) }
        badPathId(userId, "user id")?.let { return DataResult.Failure(it) }
        val wanted = role.trim().lowercase(Locale.US)
        // The server's enum is exactly these two; anything else is refused before it is sent.
        if (wanted != "admin" && wanted != "member") {
            return DataResult.Failure(DataError.Validation("a role is admin or member"))
        }
        return client.patch(
            "/groups/$groupId/members/$userId",
            if (permissions == null) {
                jsonObject("role" to jsonString(wanted))
            } else {
                jsonObject(
                    "role" to jsonString(wanted),
                    "permissions" to JsonValue.Obj(
                        mapOf(
                            "can_send_messages" to JsonValue.Bool(permissions.canSendMessages),
                            "can_edit_info" to JsonValue.Bool(permissions.canEditInfo),
                            "can_add_members" to JsonValue.Bool(permissions.canAddMembers),
                            "can_invite_by_link" to JsonValue.Bool(permissions.canInviteByLink),
                        ),
                    ),
                )
            },
        ) { json -> GroupRoleChange.read(json) }
    }

    override suspend fun leave(groupId: String): DataResult<Unit> {
        badPathId(groupId, "group id")?.let { return DataResult.Failure(it) }
        return client.post("/groups/$groupId/leave") { Unit }
    }

    override suspend fun delete(groupId: String): DataResult<Unit> {
        badPathId(groupId, "group id")?.let { return DataResult.Failure(it) }
        return client.delete("/groups/$groupId")
    }

    override suspend fun leaderboard(groupId: String): DataResult<List<GroupStanding>> {
        badPathId(groupId, "group id")?.let { return DataResult.Failure(it) }
        return client.get("/groups/$groupId/leaderboard") { json ->
            Page.read(json) { GroupStanding.read(it) }.items
        }
    }

    override suspend fun challenges(groupId: String): DataResult<List<GroupChallenge>> {
        badPathId(groupId, "group id")?.let { return DataResult.Failure(it) }
        return client.get("/groups/$groupId/challenges") { json ->
            Page.read(json) { GroupChallenge.read(it) }.items
        }
    }

    override suspend fun createChallenge(
        groupId: String,
        title: String,
        description: String?,
        targetType: String,
        targetValue: Int,
        startsAt: String,
        endsAt: String,
    ): DataResult<GroupChallenge> {
        badPathId(groupId, "group id")?.let { return DataResult.Failure(it) }
        val cleanTitle = title.trim()
        // The server's own rules, checked here so a refusal the phone can predict is not a
        // round trip that comes back as an English sentence nobody shows.
        if (cleanTitle.length < 2 || cleanTitle.length > 80) {
            return DataResult.Failure(DataError.Validation("a challenge title is 2 to 80 characters"))
        }
        if (targetType !in GroupChallenge.TARGET_TYPES) {
            return DataResult.Failure(DataError.Validation("unknown challenge target type: $targetType"))
        }
        if (targetValue < 1) {
            return DataResult.Failure(DataError.Validation("a challenge target is at least one"))
        }
        return client.post(
            "/groups/$groupId/challenges",
            jsonObject(
                "title" to jsonString(cleanTitle),
                "description" to jsonString(description?.trim()?.takeIf { it.isNotEmpty() }),
                "target_type" to jsonString(targetType),
                "target_value" to jsonNumber(targetValue),
                "starts_at" to jsonString(startsAt),
                "ends_at" to jsonString(endsAt),
            ),
        ) { json -> GroupChallenge.read(json) }
    }

    override suspend fun challenge(challengeId: String): DataResult<GroupChallenge> {
        badPathId(challengeId, "challenge id")?.let { return DataResult.Failure(it) }
        return client.get("/challenges/$challengeId") { json -> GroupChallenge.read(json) }
    }

    override suspend fun joinChallenge(challengeId: String): DataResult<Unit> {
        badPathId(challengeId, "challenge id")?.let { return DataResult.Failure(it) }
        return client.post("/challenges/$challengeId/join") { Unit }
    }

    override suspend fun khatma(groupId: String): DataResult<GroupKhatma?> {
        badPathId(groupId, "group id")?.let { return DataResult.Failure(it) }
        return when (val result = client.get("/groups/$groupId/khatma") { json -> GroupKhatma.read(json) }) {
            is DataResult.Success -> result
            is DataResult.Failure ->
                if (result.error is DataError.NotFound) DataResult.Success(null) else result
        }
    }

    override suspend fun startKhatma(groupId: String): DataResult<GroupKhatma> {
        badPathId(groupId, "group id")?.let { return DataResult.Failure(it) }
        return client.post("/groups/$groupId/khatma") { json -> GroupKhatma.read(json) }
    }

    override suspend fun reportKhatmaPages(groupId: String, pagesRead: Int): DataResult<GroupKhatma> {
        badPathId(groupId, "group id")?.let { return DataResult.Failure(it) }
        if (pagesRead < 0) return DataResult.Failure(DataError.Validation("pages read cannot be negative"))
        return client.post(
            "/groups/$groupId/khatma/progress",
            jsonObject("pages_read" to jsonNumber(pagesRead)),
        ) { json -> GroupKhatma.read(json) }
    }

    override suspend fun remind(
        groupId: String,
        text: String,
        scheduledAt: String,
        repeat: String,
    ): DataResult<GroupReminder> {
        badPathId(groupId, "group id")?.let { return DataResult.Failure(it) }
        val cleanText = text.trim()
        if (cleanText.isEmpty()) return DataResult.Failure(DataError.Validation("a reminder needs its text"))
        if (scheduledAt.isBlank()) return DataResult.Failure(DataError.Validation("a reminder needs a time"))
        val rule = if (repeat == GroupReminder.DAILY) GroupReminder.DAILY else GroupReminder.ONCE
        return client.post(
            "/groups/$groupId/reminders",
            jsonObject(
                "text" to jsonString(cleanText),
                "scheduled_at" to jsonString(scheduledAt),
                "repeat" to jsonString(rule),
            ),
        ) { json -> GroupReminder.read(json) }
    }
}
