package com.ramadanplus.notifications

import android.util.Log
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.PushTokensApi

/**
 * The client half of registration: the one call that puts this phone in `push_tokens`.
 *
 * It logs the attempt and the outcome on purpose. The call is wrapped in `runCatching` by its
 * callers so a failed registration can never fail a sign-in - but a silent failure is how the table
 * stayed empty while every poll reported success. `PushRegister` lines in logcat are the evidence a
 * run can be judged on.
 */
class PushTokenRegistrar(
    private val tokens: PushTokensApi,
    private val appVersion: String,
) : PushRegistrar {

    override suspend fun register(address: PushAddress, deviceId: String): PushRegisterOutcome {
        Log.i(TAG, "registering token for device $deviceId, platform android, app $appVersion")
        return when (val result = tokens.register(address.value, "android", deviceId, appVersion)) {
            is DataResult.Success -> {
                Log.i(TAG, "push token accepted for device $deviceId")
                PushRegisterOutcome.Accepted
            }
            is DataResult.Failure -> {
                Log.w(TAG, "push token refused for device $deviceId: ${result.error.javaClass.simpleName}: ${result.error.message}")
                PushRegisterOutcome.Rejected(result.error.message)
            }
        }
    }

    private companion object {
        const val TAG = "PushRegister"
    }
}
