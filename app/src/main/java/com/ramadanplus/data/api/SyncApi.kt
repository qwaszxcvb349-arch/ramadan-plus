package com.ramadanplus.data.api

import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.model.Counters
import com.ramadanplus.data.model.QuranBookmark
import com.ramadanplus.data.model.QuranProgress
import com.ramadanplus.data.model.User

/**
 * Everything a second phone needs to look like the first one, as `GET /sync` returns it.
 *
 * The shape is the server's, read from a real body on 2026-12-12, not from a guess. Two things in it
 * are traps and are handled here rather than in each caller:
 * - **two settings objects.** `me.settings` is the friendly one (booleans, nested notifications and
 *   quiet hours); the top-level `settings` is the raw database row (0/1 flags, flat keys like
 *   `notif_iftar`). Only the friendly one is read; the raw row is ignored on purpose, and
 *   [SyncSnapshot.rawSettingsIgnored] says so at the type level.
 * - **fajr days appears twice**, at the top level and inside `me.counters`. They are the same number;
 *   the counters one is used and the top level is a fallback, so a server that later drops one of them
 *   does not zero the figure on the screen.
 */
data class SyncSnapshot(
    val me: User,
    val counters: Counters,
    val settings: SyncSettings?,
    val progress: QuranProgress?,
    val bookmarks: List<QuranBookmark>,
    val bookmarksTotal: Int,
    val khatma: SyncKhatma?,
    val fajrDays: Int,
    val daily: List<SyncDeed>,
    val rewards: SyncRewards,
    val cursor: String?,
    val serverTime: String?,
    /** True when the raw top-level settings row was present and deliberately not read. */
    val rawSettingsIgnored: Boolean = false,
)

/**
 * The friendly settings, from `me.settings`.
 *
 * Every field is nullable on purpose: a field the server has not written yet must be left alone on
 * the phone rather than overwritten with a default that looks like a choice the person made.
 */
data class SyncSettings(
    val phoneVisibleToFriends: Boolean? = null,
    val readReceipts: Boolean? = null,
    val statusVisibility: String? = null,
    val locale: String? = null,
    val theme: String? = null,
    val quietHoursEnabled: Boolean? = null,
    val quietFrom: String? = null,
    val quietTo: String? = null,
    val notifications: Map<String, Boolean> = emptyMap(),
)

/** The person's khatma plan: pages a day and where it stands. */
data class SyncKhatma(
    val id: String,
    val pagesPerDay: Int,
    val startDate: String?,
    val status: String?,
    val completedAt: String?,
)

/** One deed of today, the same shape `GET /daily/today` returns. */
data class SyncDeed(
    val assignmentId: String,
    val deedId: String,
    val titleAr: String,
    val descriptionAr: String?,
    val points: Int,
    val completedAt: String?,
    val retired: Boolean,
    val successorId: String?,
)

/** How many of each reward the account holds. */
data class SyncRewards(
    val badges: Int = 0,
    val titles: Int = 0,
    val frames: Int = 0,
    val certificates: Int = 0,
)

/** `GET /sync`: the whole account, for a phone that has just signed in. */
interface SyncApi {
    suspend fun sync(): DataResult<SyncSnapshot>

    /**
     * `PATCH /me/settings` with one key, for the settings a person changes on the privacy row.
     *
     * It is a partial update on purpose: the body carries only the field being changed, so a screen
     * that saves one row cannot overwrite the other rows with values it happened to be holding.
     * [value] is the server's own value - `friends` or `nobody`, per docs/API_SPECIFICATION.md - and
     * never a translated label. This KDoc said `everyone`/`contacts` at first, which is what a
     * toggle built from it would have sent, and the server would have refused it.
     */
    suspend fun updateStatusVisibility(value: String): DataResult<Unit> =
        DataResult.Failure(DataError.NotConfigured("PATCH /me/settings"))
}
