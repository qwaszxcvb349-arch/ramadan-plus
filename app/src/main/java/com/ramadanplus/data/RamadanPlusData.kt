package com.ramadanplus.data

import com.ramadanplus.data.api.AccountsApi
import com.ramadanplus.data.api.AssistantApi
import com.ramadanplus.data.api.CallsApi
import com.ramadanplus.data.api.ChatApi
import com.ramadanplus.data.api.DevicesApi
import com.ramadanplus.data.api.FriendsApi
import com.ramadanplus.data.api.GiftsApi
import com.ramadanplus.data.api.GroupsApi
import com.ramadanplus.data.api.PointsApi
import com.ramadanplus.data.api.QuranApi
import com.ramadanplus.data.api.NoCallsApi
import com.ramadanplus.data.api.NoPhoneAuthApi
import com.ramadanplus.data.api.PhoneAuthApi
import com.ramadanplus.data.api.SelfHealApi
import com.ramadanplus.data.fake.InMemoryBackend
import com.ramadanplus.data.fake.InMemoryQuranApi
import com.ramadanplus.data.http.HttpAccountsApi
import com.ramadanplus.data.http.HttpAssistantApi
import com.ramadanplus.data.http.HttpCallsApi
import com.ramadanplus.data.http.HttpChatApi
import com.ramadanplus.data.http.HttpPhoneAuthApi
import com.ramadanplus.data.http.HttpDevicesApi
import com.ramadanplus.data.http.HttpFriendsApi
import com.ramadanplus.data.http.HttpGiftsApi
import com.ramadanplus.data.http.HttpGroupsApi
import com.ramadanplus.data.http.HttpPointsApi
import com.ramadanplus.data.http.HttpQuranApi
import com.ramadanplus.data.http.HttpSelfHealApi
import com.ramadanplus.data.net.ApiClient
import com.ramadanplus.data.net.BackendConfig
import com.ramadanplus.data.net.HttpTransport
import com.ramadanplus.data.net.InMemoryTokenStore
import com.ramadanplus.data.net.TokenStore
import com.ramadanplus.data.net.UrlConnectionTransport

/**
 * Everything the app needs from the backend, one property per area.
 *
 * This is the repository boundary the architecture note asks for: screens and view models talk to
 * these eight interfaces and never to a URL, a JSON field or a token. Two wirings exist:
 *
 * - [inMemory] for tests and previews, which runs the contract in memory and needs no network;
 * - [http] for the real service, which builds the contract's requests and needs only a base URL.
 *
 * Until the deployed host is announced, `http(BackendConfig.NotConfigured, ...)` is the honest
 * production wiring: every call answers `not_configured` instead of an invented result.
 */
class RamadanPlusData(
    val accounts: AccountsApi,
    val devices: DevicesApi,
    val friends: FriendsApi,
    val groups: GroupsApi,
    val chat: ChatApi,
    val gifts: GiftsApi,
    val points: PointsApi,
    val assistant: AssistantApi,
    /**
     * The Quran endpoints: the reading position, the bookmarks, sharing a verse, and a group's
     * khatma. Defaulted so that building this object never has to know about that area; the real
     * wiring passes the HTTP one.
     */
    val quran: QuranApi = InMemoryQuranApi(),
    val selfHeal: SelfHealApi,
    /**
     * The call routes of §6f. Defaulted to the client that refuses every route by name, so a build
     * that never wired calls shows "not configured" on a tap instead of an empty history that reads
     * like a quiet week. It rides the same [ApiClient] as the chat when it is wired: see [http].
     */
    val calls: CallsApi = NoCallsApi,
    /**
     * The phone-number account routes the onboarding flow needs. Defaulted to the client that
     * refuses by name, so a build without it says "not configured" on the first tap instead of
     * showing a spinner for a code nobody sent.
     */
    val phoneAuth: PhoneAuthApi = NoPhoneAuthApi,
) {

    companion object {

        /** The contract in memory. Nothing leaves the process. */
        fun inMemory(backend: InMemoryBackend = InMemoryBackend()): RamadanPlusData = RamadanPlusData(
            accounts = backend.accounts,
            devices = backend.devices,
            friends = backend.friends,
            groups = backend.groups,
            chat = backend.chat,
            gifts = backend.gifts,
            points = backend.points,
            assistant = backend.assistant,
            selfHeal = backend.selfHeal,
        )

        /**
         * The real service. [deviceId] supplies the phone-generated device id for the calls that
         * must carry `X-Device-Id`; [tokens] is where the session is kept between calls.
         */
        fun http(
            config: BackendConfig,
            transport: HttpTransport = UrlConnectionTransport(),
            tokens: TokenStore = InMemoryTokenStore(),
            deviceId: () -> String? = { null },
        ): RamadanPlusData {
            val client = ApiClient(transport, config, tokens, deviceId)
            // The Phase 13 extras' three calls, on this same client: a second ApiClient would hold
            // its own refresh lock, and two racing refreshes revoke the whole device session.
            com.ramadanplus.ui.extrasb.ExtrasBDeps.install(
                com.ramadanplus.ui.extrasb.HttpExtrasBApi(client),
            )
            return RamadanPlusData(
                accounts = HttpAccountsApi(client, tokens),
                devices = HttpDevicesApi(client),
                friends = HttpFriendsApi(client),
                groups = HttpGroupsApi(client),
                chat = HttpChatApi(client),
                gifts = HttpGiftsApi(client),
                points = HttpPointsApi(client),
                assistant = HttpAssistantApi(client),
                quran = HttpQuranApi(client),
                selfHeal = HttpSelfHealApi(client),
                calls = HttpCallsApi(client),
                phoneAuth = HttpPhoneAuthApi(client, tokens),
            )
        }
    }
}
