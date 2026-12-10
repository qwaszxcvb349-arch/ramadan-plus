package com.ramadanplus.data.api

import com.ramadanplus.data.DataResult
import com.ramadanplus.data.model.Group
import com.ramadanplus.data.model.GroupMember
import com.ramadanplus.data.model.Page

/**
 * Groups: creating one, joining by code, members, leaving.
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

    /** `POST /groups/{id}/leave`. */
    suspend fun leave(groupId: String): DataResult<Unit>
}
