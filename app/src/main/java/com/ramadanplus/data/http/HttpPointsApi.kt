package com.ramadanplus.data.http

import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.PointsApi
import com.ramadanplus.data.json.jsonObject
import com.ramadanplus.data.json.jsonString
import com.ramadanplus.data.model.Page
import com.ramadanplus.data.model.PointsAward
import com.ramadanplus.data.model.PointsEventKind
import com.ramadanplus.data.model.PointsSnapshot
import com.ramadanplus.data.model.PointsTransaction
import com.ramadanplus.data.model.RewardsView
import com.ramadanplus.data.model.rewardChoiceBody
import com.ramadanplus.data.net.ApiClient

/**
 * The contract's points endpoints (section 7).
 *
 * [report] sends a kind and a source id, never an amount. If the contract ever grew an amount
 * field, there is no parameter here that could carry it.
 */
class HttpPointsApi(private val client: ApiClient) : PointsApi {

    override suspend fun snapshot(): DataResult<PointsSnapshot> =
        client.get("/points") { json -> PointsSnapshot.read(json) }

    override suspend fun transactions(cursor: String?): DataResult<Page<PointsTransaction>> =
        client.get("/points/transactions", mapOf("cursor" to cursor)) { json ->
            Page.read(json) { PointsTransaction.read(it) }
        }

    override suspend fun rewards(): DataResult<RewardsView> =
        client.get("/me/rewards") { json -> RewardsView.read(json) }

    override suspend fun selectTitle(titleId: String?): DataResult<RewardsView> =
        client.put("/me/rewards", rewardChoiceBody("title_id", titleId)) { json -> RewardsView.read(json) }

    override suspend fun selectFrame(frameId: String?): DataResult<RewardsView> =
        client.put("/me/rewards", rewardChoiceBody("frame_id", frameId)) { json -> RewardsView.read(json) }

    override suspend fun report(kind: PointsEventKind, sourceId: String): DataResult<PointsAward> {
        val source = sourceId.trim()
        if (source.isEmpty()) {
            // Without a stable source id the server cannot tell a replay from a new act, and the
            // user would be credited twice for one page.
            return DataResult.Failure(DataError.Validation("a source id is required"))
        }
        return client.post(
            "/points/events",
            jsonObject(
                "kind" to jsonString(kind.wire),
                "source_id" to jsonString(source),
            ),
        ) { json -> PointsAward.read(json) }
    }
}
