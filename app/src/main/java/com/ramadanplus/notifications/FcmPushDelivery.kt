package com.ramadanplus.notifications

import android.content.Context

/**
 * This phone's FCM registration token, kept where a service and a screen can both read it.
 *
 * The token is not a secret: it identifies one installation to Google and it is worthless without
 * the project's credentials, which stay on the server. It changes when the app is reinstalled or the
 * token rotates, which is why it is stored rather than made.
 */
class PushTokenStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("push_token", Context.MODE_PRIVATE)

    fun token(): String? = prefs.getString(KEY_TOKEN, null)?.takeIf { it.isNotBlank() }

    fun save(token: String) {
        prefs.edit().putString(KEY_TOKEN, token).apply()
    }

    fun clear() {
        prefs.edit().remove(KEY_TOKEN).apply()
    }

    private companion object {
        const val KEY_TOKEN = "fcm_token"
    }
}

/**
 * The FCM channel, once the project exists.
 *
 * [channel] is [PushChannel.Fcm] only when this phone actually holds a token, because the question
 * the rest of the app asks is "can the server wake this phone", not "was a project configured". A
 * build with the SDK in it and no token yet must still say no, and it does.
 *
 * The address is the token. `register` hands it to the server through the port's registrar, which
 * posts `POST /devices` - the route the deployed Worker actually serves.
 */
class FcmPushDelivery(private val tokens: PushTokenStore) : PushDelivery {

    override val channel: PushChannel
        get() = if (tokens.token() == null) PushChannel.None else PushChannel.Fcm

    override suspend fun address(): PushAddressResult {
        val token = tokens.token()
            ?: return PushAddressResult.Unavailable(
                "لسه مفيش توكن من جوجل للجهاز ده، فالسيرفر مش قادر يوصله.",
            )
        return PushAddressResult.Available(PushAddress(PushChannel.Fcm, token))
    }

    override suspend fun register(deviceId: String, registrar: PushRegistrar): PushRegistration =
        when (val address = address()) {
            is PushAddressResult.Unavailable -> PushRegistration.Failed(address.reasonAr)
            is PushAddressResult.Available -> when (val outcome = registrar.register(address.address, deviceId)) {
                is PushRegisterOutcome.Accepted -> PushRegistration.Registered(address.address)
                is PushRegisterOutcome.Rejected -> PushRegistration.Failed(outcome.reasonAr)
            }
        }
}
