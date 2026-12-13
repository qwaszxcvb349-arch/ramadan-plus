package com.ramadanplus.notifications

import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.DevicesApi
import com.ramadanplus.data.model.DeviceInfo

/**
 * The client half of registration: the one call that tells the server where to reach this phone.
 *
 * The server's own device endpoint (`POST /devices`, verified against the deployed Worker on
 * 13 December 2026) takes `fcm_token`, `platform`, `device_id` and `locale`, and refuses a request
 * without a token with `400 validation_failed: fcm_token Required`. So an address can be handed over
 * only when a channel has produced one - which is why this class is never called while the build's
 * channel is [PushChannel.None]. The port enforces that, not this class.
 *
 * An ntfy topic has no field on that endpoint yet. `docs/PUSH_REGISTRATION_CONTRACT.md` is the
 * request to the backend for one, and until it exists the ntfy path cannot be registered even if a
 * topic were configured.
 */
class DevicesPushRegistrar(
    private val devices: DevicesApi,
    private val device: DeviceInfo,
) : PushRegistrar {

    override suspend fun register(address: PushAddress, deviceId: String): PushRegisterOutcome =
        when (val result = devices.register(device.copy(deviceId = deviceId, fcmToken = address.value))) {
            is DataResult.Success -> PushRegisterOutcome.Accepted
            is DataResult.Failure -> PushRegisterOutcome.Rejected(result.error.message)
        }
}
