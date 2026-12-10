package com.ramadanplus.data.api

import com.ramadanplus.data.DataResult
import com.ramadanplus.data.model.Device
import com.ramadanplus.data.model.DeviceInfo
import com.ramadanplus.data.model.Page

/**
 * Devices: the push token the server sends to, and the list the account screen can sign out of.
 * Contract: sections 2 and 9 of `API_SPECIFICATION.md`.
 *
 * The device id is generated on the phone, not here: it has to exist before the first auth call.
 */
interface DevicesApi {

    /** `POST /devices`: registers this device and its FCM token. */
    suspend fun register(device: DeviceInfo): DataResult<Device>

    /** `GET /auth/devices`. */
    suspend fun list(cursor: String? = null): DataResult<Page<Device>>

    /** `DELETE /auth/devices/{device_id}`. */
    suspend fun remove(deviceId: String): DataResult<Unit>
}
