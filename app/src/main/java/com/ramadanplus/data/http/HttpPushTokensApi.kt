package com.ramadanplus.data.http

import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.PushTokensApi
import com.ramadanplus.data.json.jsonObject
import com.ramadanplus.data.json.jsonString
import com.ramadanplus.data.net.ApiClient

/** `POST /push/tokens`: the one call that puts this phone in the table a send reads. */
class HttpPushTokensApi(private val client: ApiClient) : PushTokensApi {

    override suspend fun register(
        token: String,
        platform: String,
        deviceId: String,
        appVersion: String,
    ): DataResult<Unit> {
        if (token.isBlank()) {
            return DataResult.Failure(com.ramadanplus.data.DataError.Validation("a push token is required"))
        }
        return client.post(
            "/push/tokens",
            jsonObject(
                "token" to jsonString(token),
                "platform" to jsonString(platform),
                "device_id" to jsonString(deviceId),
                "app_version" to jsonString(appVersion),
            ),
        ) { _ -> Unit }
    }
}
