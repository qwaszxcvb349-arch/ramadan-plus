package com.ramadanplus.data.http

import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.QuranApi
import com.ramadanplus.data.json.array
import com.ramadanplus.data.json.jsonNumber
import com.ramadanplus.data.json.jsonObject
import com.ramadanplus.data.json.jsonString
import com.ramadanplus.data.model.GroupKhatma
import com.ramadanplus.data.model.QuranBookmark
import com.ramadanplus.data.model.QuranProgress
import com.ramadanplus.data.model.QuranShareReceipt
import com.ramadanplus.data.net.ApiClient

/**
 * The contract's Quran endpoints.
 *
 * Page and ayah bounds are checked here as well as on the server because a caller that asks for
 * page 700 has a bug, and the contract's answer to it (`validation_failed`) reads like a network
 * problem on a screen. The server still decides everything that needs the account.
 */
class HttpQuranApi(private val client: ApiClient) : QuranApi {

    override suspend fun progress(): DataResult<QuranProgress> =
        client.get("/quran/progress") { json -> QuranProgress.read(json) }

    override suspend fun saveProgress(
        surah: Int,
        ayah: Int,
        page: Int,
        juz: Int,
        clientUpdatedAt: String,
    ): DataResult<QuranProgress> {
        positionProblem(surah, ayah, page)?.let { return DataResult.Failure(it) }
        if (juz !in 1..30) return DataResult.Failure(DataError.Validation("juz must be 1..30"))
        if (clientUpdatedAt.length !in 10..40) {
            return DataResult.Failure(DataError.Validation("client_updated_at must be an ISO instant"))
        }
        return client.put(
            "/quran/progress",
            jsonObject(
                "surah" to jsonNumber(surah),
                "ayah" to jsonNumber(ayah),
                "page" to jsonNumber(page),
                "juz" to jsonNumber(juz),
                "client_updated_at" to jsonString(clientUpdatedAt),
            ),
        ) { json -> QuranProgress.read(json) }
    }

    override suspend fun bookmarks(): DataResult<List<QuranBookmark>> =
        client.get("/quran/bookmarks") { json -> json.array("items").map { QuranBookmark.read(it) } }

    override suspend fun addBookmark(
        surah: Int,
        ayah: Int,
        page: Int,
        label: String?,
    ): DataResult<QuranBookmark> {
        positionProblem(surah, ayah, page)?.let { return DataResult.Failure(it) }
        if (label != null && label.length > MAX_LABEL) {
            return DataResult.Failure(DataError.Validation("a bookmark label is at most $MAX_LABEL characters"))
        }
        return client.post(
            "/quran/bookmarks",
            jsonObject(
                "surah" to jsonNumber(surah),
                "ayah" to jsonNumber(ayah),
                "page" to jsonNumber(page),
                "label" to label?.trim()?.takeIf { it.isNotEmpty() }?.let { jsonString(it) },
            ),
        ) { json -> QuranBookmark.read(json) }
    }

    override suspend fun deleteBookmark(id: String): DataResult<Unit> {
        badPathId(id, "bookmark id")?.let { return DataResult.Failure(it) }
        return client.delete("/quran/bookmarks/$id")
    }

    override suspend fun sharePosition(
        surah: Int,
        ayah: Int,
        toUserId: String?,
        groupId: String?,
    ): DataResult<QuranShareReceipt> {
        positionProblem(surah, ayah, page = 1)?.let { return DataResult.Failure(it) }
        if (toUserId != null && groupId != null) {
            return DataResult.Failure(DataError.Validation("share one target at a time"))
        }
        if (toUserId == null && groupId == null) {
            return DataResult.Failure(DataError.Validation("a share needs a friend or a group"))
        }
        toUserId?.let { badPathId(it, "user id") }?.let { return DataResult.Failure(it) }
        groupId?.let { badPathId(it, "group id") }?.let { return DataResult.Failure(it) }
        return client.post(
            "/quran/share",
            jsonObject(
                "to_user_id" to toUserId?.let { jsonString(it) },
                "group_id" to groupId?.let { jsonString(it) },
                "surah" to jsonNumber(surah),
                "ayah" to jsonNumber(ayah),
            ),
        ) { json -> QuranShareReceipt.read(json) }
    }

    override suspend fun groupKhatma(groupId: String): DataResult<GroupKhatma> {
        badPathId(groupId, "group id")?.let { return DataResult.Failure(it) }
        return client.get("/groups/$groupId/khatma") { json -> GroupKhatma.read(json) }
    }

    override suspend fun startGroupKhatma(groupId: String): DataResult<GroupKhatma> {
        badPathId(groupId, "group id")?.let { return DataResult.Failure(it) }
        return client.post("/groups/$groupId/khatma", jsonObject()) { json -> GroupKhatma.read(json) }
    }

    override suspend fun reportGroupProgress(groupId: String, pagesRead: Int): DataResult<GroupKhatma> {
        badPathId(groupId, "group id")?.let { return DataResult.Failure(it) }
        if (pagesRead !in 0..PAGES) {
            return DataResult.Failure(DataError.Validation("pages read must be 0..$PAGES"))
        }
        return client.post(
            "/groups/$groupId/khatma/progress",
            jsonObject("pages_read" to jsonNumber(pagesRead)),
        ) { json -> GroupKhatma.read(json) }
    }

    /** The server's own bounds for a position, checked before a request is built. */
    private fun positionProblem(surah: Int, ayah: Int, page: Int): DataError? = when {
        surah !in 1..114 -> DataError.Validation("surah must be 1..114")
        ayah !in 1..286 -> DataError.Validation("ayah must be 1..286")
        page !in 1..PAGES -> DataError.Validation("page must be 1..$PAGES")
        else -> null
    }

    private companion object {
        const val PAGES = 604
        const val MAX_LABEL = 100
    }
}
