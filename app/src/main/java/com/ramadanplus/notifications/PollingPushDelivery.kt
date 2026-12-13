package com.ramadanplus.notifications

/**
 * The channel that works with nothing but a session: the app asks the server every fifteen minutes.
 *
 * There is no address to register, because the server never reaches out - the app does the asking.
 * [register] therefore answers [PushRegistration.NotNeeded] instead of pretending it handed something
 * over, and [address] says why there is none. The one thing this channel does change is the honest
 * answer to "can this phone be woken": yes, within a quarter of an hour.
 */
class PollingPushDelivery : PushDelivery {

    override val channel: PushChannel = PushChannel.Polling

    override suspend fun address(): PushAddressResult = PushAddressResult.Unavailable(NO_ADDRESS_AR)

    override suspend fun register(deviceId: String, registrar: PushRegistrar): PushRegistration =
        PushRegistration.NotNeeded(NO_ADDRESS_AR)

    companion object {
        const val NO_ADDRESS_AR: String =
            "قناة السحب مش محتاجة عنوان: التطبيق بيسأل السيرفر كل ربع ساعة، والسيرفر مش بيوصل له."
    }
}
