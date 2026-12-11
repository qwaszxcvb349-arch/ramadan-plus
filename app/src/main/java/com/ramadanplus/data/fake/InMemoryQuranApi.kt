package com.ramadanplus.data.fake

import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.QuranApi
import com.ramadanplus.data.model.GroupKhatma
import com.ramadanplus.data.model.GroupKhatmaAssignment
import com.ramadanplus.data.model.QuranBookmark
import com.ramadanplus.data.model.QuranProgress
import com.ramadanplus.data.model.QuranShareReceipt

/**
 * The Quran endpoints in memory, with the server's own rules kept: the newer `client_updated_at`
 * wins, a bookmark can only be deleted by the id the server gave it, and a group khatma hands out
 * whole page ranges over 604 pages.
 *
 * It exists for two honest uses: previews and tests that need a backend without a socket, and as
 * the default wiring of [com.ramadanplus.data.RamadanPlusData] so nothing that builds the data
 * layer has to know about this area. It is not a stand-in for the HTTP layer: that one is tested
 * against a stub transport, and the merge rules are tested against this.
 */
class InMemoryQuranApi(private val clock: () -> Long = System::currentTimeMillis) : QuranApi {

    private val lock = Any()
    private var progress: QuranProgress = QuranProgress(null, null, null, null, null)
    private val bookmarkRows = mutableListOf<QuranBookmark>()
    private val khatmas = LinkedHashMap<String, GroupKhatma>()
    private var counter = 0

    /** Every request this fake answered, so a test can assert what was asked, not only what came back. */
    val calls = mutableListOf<String>()

    override suspend fun progress(): DataResult<QuranProgress> = synchronized(lock) {
        calls += "progress"
        DataResult.Success(progress)
    }

    override suspend fun saveProgress(
        surah: Int,
        ayah: Int,
        page: Int,
        juz: Int,
        clientUpdatedAt: String,
    ): DataResult<QuranProgress> = synchronized(lock) {
        calls += "saveProgress:$surah:$ayah:$page:$juz"
        val stored = progress.clientUpdatedAt
        if (stored != null && stored > clientUpdatedAt) {
            return@synchronized DataResult.Success(progress.copy(stale = true))
        }
        progress = QuranProgress(surah, ayah, page, juz, clientUpdatedAt, stale = false)
        DataResult.Success(progress)
    }

    override suspend fun bookmarks(): DataResult<List<QuranBookmark>> = synchronized(lock) {
        calls += "bookmarks"
        DataResult.Success(bookmarkRows.toList())
    }

    override suspend fun addBookmark(
        surah: Int,
        ayah: Int,
        page: Int,
        label: String?,
    ): DataResult<QuranBookmark> = synchronized(lock) {
        calls += "addBookmark:$surah:$ayah"
        val row = QuranBookmark(
            id = "bm-${++counter}",
            surah = surah,
            ayah = ayah,
            page = page,
            label = label,
            createdAt = "2026-12-11T00:00:00Z",
        )
        bookmarkRows.add(0, row)
        DataResult.Success(row)
    }

    override suspend fun deleteBookmark(id: String): DataResult<Unit> = synchronized(lock) {
        calls += "deleteBookmark:$id"
        val removed = bookmarkRows.removeAll { it.id == id }
        if (removed) DataResult.Success(Unit) else DataResult.Failure(DataError.NotFound("no such bookmark"))
    }

    override suspend fun sharePosition(
        surah: Int,
        ayah: Int,
        toUserId: String?,
        groupId: String?,
    ): DataResult<QuranShareReceipt> = synchronized(lock) {
        calls += "share:$surah:$ayah:${toUserId ?: groupId}"
        if (toUserId == null && groupId == null) {
            return@synchronized DataResult.Failure(DataError.Validation("no target"))
        }
        DataResult.Success(QuranShareReceipt("msg-${++counter}", "conv-1"))
    }

    override suspend fun groupKhatma(groupId: String): DataResult<GroupKhatma> = synchronized(lock) {
        calls += "groupKhatma:$groupId"
        khatmas[groupId]?.let { DataResult.Success(it) }
            ?: DataResult.Failure(DataError.NotFound("No group khatma yet."))
    }

    override suspend fun startGroupKhatma(groupId: String): DataResult<GroupKhatma> = synchronized(lock) {
        calls += "startGroupKhatma:$groupId"
        val plan = GroupKhatma(
            id = "k-${++counter}",
            groupId = groupId,
            totalPages = 604,
            pagesRead = 0,
            assignments = listOf(GroupKhatmaAssignment("me", "أنا", 1, 604, 0)),
            createdAt = "2026-12-11T00:00:00Z",
        )
        khatmas[groupId] = plan
        DataResult.Success(plan)
    }

    override suspend fun reportGroupProgress(groupId: String, pagesRead: Int): DataResult<GroupKhatma> =
        synchronized(lock) {
            calls += "reportGroupProgress:$groupId:$pagesRead"
            val plan = khatmas[groupId] ?: return@synchronized DataResult.Failure(DataError.NotFound("no plan"))
            val capped = plan.assignments.map { it.copy(pagesRead = pagesRead.coerceIn(0, it.pageCount)) }
            val updated = plan.copy(assignments = capped, pagesRead = capped.sumOf { it.pagesRead })
            khatmas[groupId] = updated
            DataResult.Success(updated)
        }
}
