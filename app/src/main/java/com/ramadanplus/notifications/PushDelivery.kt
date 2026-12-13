package com.ramadanplus.notifications

/**
 * The one door between this app and whatever wakes the phone while the app is closed.
 *
 * Android has two ways to do that: a system push channel (FCM, which needs a Firebase project) or a
 * connection the app holds open itself (which a phone's battery manager kills). Neither exists in
 * this app today, and the point of this file is that the rest of the code can ask for one and get a
 * truthful answer instead of a switch that changes nothing.
 *
 * A channel is a fact about the build, not a preference: [channel] is [PushChannel.None] until a
 * real one is configured, and every caller reads it rather than assuming.
 */
enum class PushChannel(val key: String, val labelAr: String) {
    None("none", "بدون قناة"),

    /**
     * The app asks the server every fifteen minutes and says so when something is waiting.
     *
     * It is the channel that needs no credential from anyone: no project, no key, no second app. Its
     * ceiling is the delay - a gift can arrive up to a quarter of an hour late - and that ceiling is
     * stated to the person rather than hidden.
     */
    Polling("poll", "سحب دوري"),
    Fcm("fcm", "إشعارات جوجل"),
    Ntfy("ntfy", "ntfy"),

    ;

    /** Whether a channel exists at all. The only honest test for "can this phone be woken". */
    val configured: Boolean get() = this != None
}

/**
 * What the server has to know to reach this phone: an FCM token, or an ntfy topic.
 *
 * It is not a secret of the app. It belongs to one phone and one installation, it is worthless
 * without the channel's own credentials, and it is the only thing about push that ever travels from
 * the phone to the server.
 */
data class PushAddress(val channel: PushChannel, val value: String) {

    init {
        require(channel != PushChannel.None) { "a channel of None has no address" }
        require(value.isNotBlank()) { "an empty address cannot be registered" }
    }

    /** The tail of the address, for a log line that cannot leak the whole thing. */
    fun masked(): String = "…" + value.takeLast(4)
}

/** The address this phone can be reached at right now, or the reason it cannot be reached. */
sealed interface PushAddressResult {
    data class Available(val address: PushAddress) : PushAddressResult
    data class Unavailable(val reasonAr: String) : PushAddressResult
}

/** What handing the address to the server did. */
sealed interface PushRegistration {
    data class Registered(val address: PushAddress) : PushRegistration

    /** No channel, so nothing was sent and nothing was claimed. */
    data object NoChannel : PushRegistration

    /** A channel the server does not have to be told about, such as polling: there is no address. */
    data class NotNeeded(val reasonAr: String) : PushRegistration
    data class Failed(val reasonAr: String) : PushRegistration
}

/** What the server said when it was given an address. */
sealed interface PushRegisterOutcome {
    data object Accepted : PushRegisterOutcome
    data class Rejected(val reasonAr: String) : PushRegisterOutcome
}

/**
 * The single server call a registration makes, so the port can be tested without a network and so
 * the day the endpoint changes only this one call site changes.
 */
fun interface PushRegistrar {
    suspend fun register(address: PushAddress, deviceId: String): PushRegisterOutcome
}

/**
 * The port itself: two questions the app may ask, and no way to pretend either was answered.
 */
interface PushDelivery {

    val channel: PushChannel

    /** The address, or why there is none yet. */
    suspend fun address(): PushAddressResult

    /**
     * Hand the address to the server. With no channel this does not call [registrar] at all: the
     * result is [PushRegistration.NoChannel], which is what the screens and the docs report.
     */
    suspend fun register(deviceId: String, registrar: PushRegistrar): PushRegistration
}

/**
 * This app as it stands: no push channel, and it says so in the user's own language.
 *
 * Every caller gets the same honest answer, the reason names the actual gap rather than an error
 * code, and [register] never reaches the network.
 */
class NoChannelPushDelivery(
    private val reasonAr: String = DEFAULT_REASON_AR,
) : PushDelivery {

    override val channel: PushChannel = PushChannel.None

    override suspend fun address(): PushAddressResult = PushAddressResult.Unavailable(reasonAr)

    override suspend fun register(deviceId: String, registrar: PushRegistrar): PushRegistration =
        PushRegistration.NoChannel

    companion object {
        const val DEFAULT_REASON_AR: String =
            "التطبيق لسه مفيهوش قناة إشعارات فورية، فالسيرفر مش قادر يوقّظ الموبايل وهو مقفول."
    }
}
