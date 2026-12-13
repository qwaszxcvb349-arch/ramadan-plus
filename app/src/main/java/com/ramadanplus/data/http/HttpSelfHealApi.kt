package com.ramadanplus.data.http

import com.ramadanplus.core.selfheal.IncidentReport
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.SelfHealApi
import com.ramadanplus.data.json.jsonLong
import com.ramadanplus.data.json.jsonNumber
import com.ramadanplus.data.json.jsonObject
import com.ramadanplus.data.json.jsonString
import com.ramadanplus.data.net.ApiClient

/** `POST /self-heal/incidents`. */
class HttpSelfHealApi(private val client: ApiClient) : SelfHealApi {

    override suspend fun reportIncident(report: IncidentReport): DataResult<Unit> =
        client.post(
            "/self-heal/incidents",
            jsonObject(
                "fingerprint" to jsonString(report.fingerprint),
                "exception_type" to jsonString(report.exceptionType),
                "message" to jsonString(report.message),
                "top_frame" to jsonString(report.topFrame),
                "app_version" to jsonString(report.appVersion),
                "device" to jsonString(report.device),
                "count" to jsonNumber(report.count),
                "first_seen" to jsonLong(report.firstSeen),
                "last_seen" to jsonLong(report.lastSeen),
                "status" to jsonString(report.status),
            ),
        ) { }
}
