package com.ramadanplus.data.api

import com.ramadanplus.data.DataResult
import com.ramadanplus.data.model.Page
import com.ramadanplus.data.model.PointsAward
import com.ramadanplus.data.model.PointsEventKind
import com.ramadanplus.data.model.PointsSnapshot
import com.ramadanplus.data.model.PointsTransaction
import com.ramadanplus.data.model.RewardsView

/**
 * Points, as the server owns them. Contract: section 7 of `API_SPECIFICATION.md`.
 *
 * [report] has no amount parameter on purpose. The app says what happened (a page was read, the
 * morning adhkar were done) and identifies the thing with a stable `source_id`; the server decides
 * whether it counts and how much it is worth. There is no way to express "add 500 points" through
 * this interface, so a bug or a tampered build cannot invent points.
 *
 * [PointsAward.duplicate] means the server had already credited that exact kind and source id and
 * credited nothing now. A screen that adds the award optimistically must undo it in that case.
 */
interface PointsApi {

    /** `GET /points`. */
    suspend fun snapshot(): DataResult<PointsSnapshot>

    /** `GET /points/transactions`. */
    suspend fun transactions(cursor: String? = null): DataResult<Page<PointsTransaction>>

    /**
     * `POST /points/events`. [sourceId] must be stable for the same act, for example the date
     * `2026-12-11` or `page:42`; a new id for the same act would be credited again.
     */
    suspend fun report(kind: PointsEventKind, sourceId: String): DataResult<PointsAward>

    /**
     * `GET /me/rewards` - the points summary plus the badge, title, frame and certificate
     * catalogues with what the account has earned, and the title and frame it chose.
     *
     * This is section 7 of the contract, the same section the three calls above come from: badges,
     * titles, frames and certificates are the rewards those points buy, and the server decides
     * which ones exist and which ones are earned. There is no call here that says "I have this
     * reward", for the same reason there is no call that says "add 500 points".
     */
    suspend fun rewards(): DataResult<RewardsView>

    /**
     * `PUT /me/rewards` with `title_id`. A title the account has not earned is refused by the
     * server with 403, and null clears the choice without taking the title away.
     */
    suspend fun selectTitle(titleId: String?): DataResult<RewardsView>

    /** `PUT /me/rewards` with `frame_id`. Same rules as [selectTitle]. */
    suspend fun selectFrame(frameId: String?): DataResult<RewardsView>
}
