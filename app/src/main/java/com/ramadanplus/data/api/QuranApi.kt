package com.ramadanplus.data.api

import com.ramadanplus.data.DataResult
import com.ramadanplus.data.model.GroupKhatma
import com.ramadanplus.data.model.QuranBookmark
import com.ramadanplus.data.model.QuranProgress
import com.ramadanplus.data.model.QuranShareReceipt

/**
 * The Quran part of the contract: where he stopped, his bookmarks, sharing a position with a
 * friend or a group, and a group's khatma. Contract: sections 8 and 5 of `API_SPECIFICATION.md`.
 *
 * Every one of these is optional in the sense that matters: the mushaf, the reading and the
 * bookmarks on the device work with no account at all. These calls are the same facts going to
 * the server so a second phone sees them, so a failure here is never a reason to block a screen.
 */
interface QuranApi {

    /** `GET /quran/progress`. An account that never read anything answers all-null. */
    suspend fun progress(): DataResult<QuranProgress>

    /**
     * `PUT /quran/progress`. [clientUpdatedAt] is an ISO-8601 UTC instant from the phone that
     * read the page; the server keeps the later one and answers `stale: true` when it refused.
     */
    suspend fun saveProgress(
        surah: Int,
        ayah: Int,
        page: Int,
        juz: Int,
        clientUpdatedAt: String,
    ): DataResult<QuranProgress>

    /** `GET /quran/bookmarks`: newest first, at most 200. */
    suspend fun bookmarks(): DataResult<List<QuranBookmark>>

    /** `POST /quran/bookmarks`. */
    suspend fun addBookmark(
        surah: Int,
        ayah: Int,
        page: Int,
        label: String? = null,
    ): DataResult<QuranBookmark>

    /** `DELETE /quran/bookmarks/{id}`. Only the server's id can be deleted. */
    suspend fun deleteBookmark(id: String): DataResult<Unit>

    /**
     * `POST /quran/share`: writes a `quran_position` message into the conversation with a friend
     * or into a group's conversation. Exactly one of [toUserId] and [groupId] is expected, and
     * the server refuses a non-friend with `forbidden`.
     */
    suspend fun sharePosition(
        surah: Int,
        ayah: Int,
        toUserId: String? = null,
        groupId: String? = null,
    ): DataResult<QuranShareReceipt>

    /** `GET /groups/{id}/khatma`. `not_found` when the group has no plan yet. */
    suspend fun groupKhatma(groupId: String): DataResult<GroupKhatma>

    /** `POST /groups/{id}/khatma`: owner or admin splits the 604 pages across the members. */
    suspend fun startGroupKhatma(groupId: String): DataResult<GroupKhatma>

    /** `POST /groups/{id}/khatma/progress`: the caller's own pages read, capped at their range. */
    suspend fun reportGroupProgress(groupId: String, pagesRead: Int): DataResult<GroupKhatma>
}
