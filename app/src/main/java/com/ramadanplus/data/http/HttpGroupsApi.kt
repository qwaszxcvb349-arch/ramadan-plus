package com.ramadanplus.data.http

import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.GroupsApi
import com.ramadanplus.data.json.jsonObject
import com.ramadanplus.data.json.jsonString
import com.ramadanplus.data.model.Group
import com.ramadanplus.data.model.GroupMember
import com.ramadanplus.data.model.Page
import com.ramadanplus.data.net.ApiClient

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

    override suspend fun join(joinCode: String): DataResult<Group> {
        val code = joinCode.trim()
        if (code.isEmpty()) return DataResult.Failure(DataError.Validation("a join code is required"))
        return client.post("/groups/join", jsonObject("join_code" to jsonString(code))) { json ->
            Group.read(json)
        }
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

    override suspend fun leave(groupId: String): DataResult<Unit> {
        badPathId(groupId, "group id")?.let { return DataResult.Failure(it) }
        return client.post("/groups/$groupId/leave") { Unit }
    }
}
