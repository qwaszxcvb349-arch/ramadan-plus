package com.ramadanplus.data.api

import com.ramadanplus.data.DataResult

/**
 * The push address the server wakes this phone with.
 *
 * `POST /push/tokens` is the route that fills the `push_tokens` table - verified against the
 * deployed Worker on 13 December 2026: 201 with `registered: true` the first time, 200 on a repeat,
 * and it takes `token`, `platform`, `device_id` and `app_version`.
 *
 * It is NOT `POST /devices`. That route maintains the account's device list, and a token sent there
 * never reaches the table a notification send reads - which is how a build could hold a real FCM
 * token, "register" on every poll, and still leave `push_tokens` empty.
 */
interface PushTokensApi {

    /** Hands the server this phone's address. Idempotent: the same token twice is not an error. */
    suspend fun register(
        token: String,
        platform: String,
        deviceId: String,
        appVersion: String,
    ): DataResult<Unit>
}
