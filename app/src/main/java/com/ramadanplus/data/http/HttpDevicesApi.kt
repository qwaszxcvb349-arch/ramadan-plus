package com.ramadanplus.data.http

import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.DevicesApi
import com.ramadanplus.data.json.jsonObject
import com.ramadanplus.data.json.jsonString
import com.ramadanplus.data.model.Device
import com.ramadanplus.data.model.DeviceInfo
import com.ramadanplus.data.model.Page
import com.ramadanplus.data.net.ApiClient

/** `POST /devices`, `GET /auth/devices`, `DELETE /auth/devices/{id}`. */
class HttpDevicesApi(private val client: ApiClient) : DevicesApi {

    override suspend fun register(device: DeviceInfo): DataResult<Device> =
        client.post(
            "/devices",
            jsonObject(
                "fcm_token" to jsonString(device.fcmToken),
                "platform" to jsonString(device.platform),
                "device_id" to jsonString(device.deviceId),
                "locale" to jsonString(device.locale),
            ),
            deviceHeader = true,
        ) { json -> Device.read(json) }

    override suspend fun list(cursor: String?): DataResult<Page<Device>> =
        client.get("/auth/devices", mapOf("cursor" to cursor)) { json ->
            Page.read(json) { Device.read(it) }
        }

    override suspend fun remove(deviceId: String): DataResult<Unit> {
        badPathId(deviceId, "device id")?.let { return DataResult.Failure(it) }
        return client.delete("/auth/devices/$deviceId")
    }
}
