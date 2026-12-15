package com.ramadanplus.ui.nav

import android.content.Context
import kotlinx.coroutines.launch
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineScope
import com.ramadanplus.data.sync.SyncCoordinator
import com.ramadanplus.data.sync.AndroidConnectivity
import android.os.Build
import com.ramadanplus.data.RamadanPlusData
import com.ramadanplus.data.guest.GuestAccount
import com.ramadanplus.data.guest.PrefsGuestFlags
import com.ramadanplus.data.model.DeviceInfo
import com.ramadanplus.data.api.MediaApi
import com.ramadanplus.data.http.HttpMediaApi
import com.ramadanplus.data.net.ApiClient
import com.ramadanplus.data.net.BackendConfig
import com.ramadanplus.data.net.PrefsTokenStore
import com.ramadanplus.data.net.TokenStore
import com.ramadanplus.data.net.UrlConnectionTransport
import com.ramadanplus.notifications.FcmPushDelivery
import com.ramadanplus.notifications.PollingPushDelivery
import com.ramadanplus.notifications.PushChannel
import com.ramadanplus.notifications.PushTokenStore
import com.ramadanplus.notifications.PushDelivery
import com.ramadanplus.ui.quran.AssetMushafPages
import com.ramadanplus.ui.quran.QuranMarksStore
import com.ramadanplus.ui.quran.QuranSync
import com.ramadanplus.ui.quran.ReadingProgressStore
import java.util.UUID

/**
 * How a screen reaches the server, and how it asks who is signed in.
 *
 * This exists so that four feature streams can build screens in parallel without any of them
 * constructing an HTTP client, a base URL or a token store. They call [data] and use one of the
 * eight interfaces on it. There is exactly one [RamadanPlusData] per process, so the session is one
 * session and a sign-out is one sign-out.
 */
object AppDeps {

    /**
     * The push channel this build has, which today is none.
     *
     * One object for the whole process, because the answer is a fact about the build: a screen that
     * asked its own question could disagree with the one that actually receives payloads. When a
     * real channel is wired, this is the line that changes, and every screen that reads it starts
     * telling the truth about push without being edited.
     */
    private var wiredPush: PushDelivery? = null

    /**
     * The push channel this build has.
     *
     * It is [FcmPushDelivery], whose channel is Fcm only once this phone holds a token - so a build
     * with the SDK in it and no token yet still tells every screen the truth, and the screens need
     * no edit when the token arrives.
     */
    fun push(context: Context): PushDelivery {
        wiredPush?.let { return it }
        return synchronized(this) {
            wiredPush ?: run {
                val fcm = FcmPushDelivery(PushTokenStore(context))
                // The instant channel when the phone has a token; otherwise the one that needs no
                // credential at all, which is honest about its fifteen-minute ceiling.
                val chosen: PushDelivery = if (fcm.channel == PushChannel.Fcm) fcm else PollingPushDelivery()
                chosen.also { wiredPush = it }
            }
        }
    }

    /**
     * The deployed service. Configuration, not a literal scattered through the client: every path
     * in the contract is relative to `/v1`, and this is the only place the host is written down.
     */
    const val BASE_URL = "https://ramadan-plus-backend.hmoo-al-king.workers.dev/v1"

    @Volatile
    private var wired: RamadanPlusData? = null

    @Volatile
    private var wiredSync: SyncCoordinator? = null

    @Volatile
    private var wiredMedia: MediaApi? = null

    @Volatile
    private var wiredQuran: QuranSync? = null

    /** The real wiring: the deployed host, the session on disk, this phone's device id. */
    fun data(context: Context): RamadanPlusData {
        wired?.let { return it }
        return synchronized(this) {
            wired ?: RamadanPlusData.http(
                config = BackendConfig(BASE_URL),
                tokens = session(context).tokens,
                deviceId = { deviceId(context) },
            ).also { wired = it }
        }
    }

    fun session(context: Context): SessionStore = SessionStore(PrefsTokenStore(context))

    /**
     * Uploading and reading chat media.
     *
     * It is not part of [RamadanPlusData] because it is not a JSON area: it shares the same host,
     * the same session and the same device id, so it is built here from the same pieces rather
     * than through a second set of constants.
     */
    fun media(context: Context): MediaApi {
        wiredMedia?.let { return it }
        return synchronized(this) {
            wiredMedia ?: HttpMediaApi(
                ApiClient(
                    transport = UrlConnectionTransport(),
                    config = BackendConfig(BASE_URL),
                    tokens = session(context).tokens,
                    deviceId = { deviceId(context) },
                ),
            ).also { wiredMedia = it }
        }
    }

    @Volatile
    private var wiredPushTokens: com.ramadanplus.data.api.PushTokensApi? = null

    /**
     * `POST /push/tokens`, built from the same host, session and device id as everything else.
     *
     * This is the route that fills the table a notification send reads. The device list endpoint is
     * a different route with a different job, and a token sent there never reaches it.
     */
    fun pushTokens(context: Context): com.ramadanplus.data.api.PushTokensApi {
        wiredPushTokens?.let { return it }
        return synchronized(this) {
            wiredPushTokens ?: com.ramadanplus.data.http.HttpPushTokensApi(
                ApiClient(
                    transport = UrlConnectionTransport(),
                    config = BackendConfig(BASE_URL),
                    tokens = session(context).tokens,
                    deviceId = { deviceId(context) },
                ),
            ).also { wiredPushTokens = it }
        }
    }

    /** The registrar every push path uses, with the version the phone is actually running. */
    fun pushRegistrar(context: Context): com.ramadanplus.notifications.PushRegistrar =
        com.ramadanplus.notifications.PushTokenRegistrar(
            tokens = pushTokens(context),
            appVersion = runCatching {
                context.packageManager.getPackageInfo(context.packageName, 0).versionName
            }.getOrNull().orEmpty(),
        )

    @Volatile
    private var wiredStatuses: com.ramadanplus.data.api.StatusApi? = null

    /** The statuses endpoints, built from the same host, session and device id as everything else. */
    fun statuses(context: Context): com.ramadanplus.data.api.StatusApi {
        wiredStatuses?.let { return it }
        return synchronized(this) {
            wiredStatuses ?: com.ramadanplus.data.http.HttpStatusApi(
                ApiClient(
                    transport = UrlConnectionTransport(),
                    config = BackendConfig(BASE_URL),
                    tokens = session(context).tokens,
                    deviceId = { deviceId(context) },
                ),
            ).also { wiredStatuses = it }
        }
    }

    /** The phone-number account routes, on the same client and the same session as everything else. */
    fun phoneAuth(context: Context): com.ramadanplus.data.api.PhoneAuthApi = data(context).phoneAuth

    @Volatile
    private var wiredCalls: com.ramadanplus.ui.calls.CallsGateway? = null

    /**
     * The call routes, on the app's one [RamadanPlusData] and therefore its one [ApiClient].
     *
     * It is deliberately not built from its own client: `ApiClient` owns the single refresh lock, and
     * two clients refreshing a rotating refresh token revoke the whole device session. Calls share
     * the chat's session or they do not happen.
     */
    fun calls(context: Context): com.ramadanplus.ui.calls.CallsGateway {
        wiredCalls?.let { return it }
        return synchronized(this) {
            wiredCalls ?: run {
                val app = context.applicationContext
                // The socket starts with the first calls surface, not at process start: nothing in
                // the app's start-up path is mine to edit, and a socket with no listener would be a
                // thread and a radio for nothing. The consequence is stated rather than hidden -
                // a ring can only arrive once something has touched calls in this process, and the
                // real fix for that is FCM, which this build does not have for call events yet.
                val realtime = com.ramadanplus.data.calls.CallRealtime(
                    callUrl = { socketUrl(app, "/ws") },
                    relayUrl = { socketUrl(app, "/relay/ws") },
                ).also { it.start() }
                com.ramadanplus.ui.calls.HttpCallsGateway(data(app).calls, realtime)
                    .also { wiredCalls = it }
            }
        }
    }

    /**
     * `wss://host/v1/ws?token=…`, and the same with `/relay/ws` for the relay's own frames.
     *
     * The token rides in the query because that is the only place this service reads it. Null while
     * there is no session: the loop asks every attempt and exits rather than opening a socket it
     * cannot authorise, and it is asked again on the next reconnect so a refreshed token is picked
     * up instead of a dead one being pinned for the life of the process.
     */
    private fun socketUrl(context: Context, path: String): String? {
        val token = runCatching { session(context).tokens.read()?.accessToken }.getOrNull()
            ?: return null
        val base = BASE_URL
            .replaceFirst("https://", "wss://")
            .replaceFirst("http://", "ws://")
            .trimEnd('/')
        return base + path + "?token=" + java.net.URLEncoder.encode(token, "UTF-8")
    }

    /**
     * The guest account for this install: the same session store the client reads, the flag that
     * says whether a call was ever made, and the one call that creates an account.
     *
     * A new instance every time is deliberate - it holds no state of its own, and the tokens and the
     * flag it reads are the durable ones, so two instances cannot disagree about what happened.
     */
    /**
     * Ends the account session on this phone.
     *
     * The server is told first; the tokens are cleared whether or not it answers, because a session
     * that cannot be ended is worse than a request that failed. The leftover guest flag is cleared
     * with them, so the account tab does not claim an old account was lost, and the next launch may
     * make a fresh guest. Nothing on the server is deleted - that is `deleteAccount`, on its own
     * screen, behind its own confirmation.
     */
    suspend fun signOut(context: Context, allDevices: Boolean = false) {
        // The reference draws both doors (frames 296 and 297): out of this phone, or out of every
        // phone the account is signed in on. The second one matters when a number is changed or a
        // phone is lost, and it was the only option missing.
        data(context).accounts.logout(allDevices = allDevices)
        session(context).clear()
        guestAccount(context).forgetGuestFlag()
    }

    fun guestAccount(context: Context): GuestAccount {
        val wired = data(context)
        return GuestAccount(
            tokens = session(context).tokens,
            flags = PrefsGuestFlags(context),
            device = {
                DeviceInfo(
                    deviceId = deviceId(context),
                    deviceName = Build.MODEL ?: "Android",
                    platform = "android",
                    locale = "ar",
                )
            },
            create = { info -> wired.accounts.anonymous(info) },
            delete = { wired.accounts.deleteAccount() },
        )
    }

    /**
     * The one connectivity watcher and the one coordinator, for the whole process.
     *
     * Starting it registers the work that has to catch up by itself when the connection comes back.
     * Today that is one thing, and it is the one that matters most on a first launch: a phone with
     * no connection the first time the app ran never made its guest account, so it has been usable
     * offline but has had no account at all. The moment the network appears, that is retried here
     * without anyone opening a screen.
     */
    fun sync(context: Context): SyncCoordinator {
        wiredSync?.let { return it }
        return synchronized(this) {
            val existing = wiredSync
            if (existing != null) {
                existing
            } else {
                val app = context.applicationContext
                val connectivity = AndroidConnectivity(app).also { it.start() }
                val coordinator = SyncCoordinator(
                    connectivity = connectivity,
                    scope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
                )
                coordinator.start()
                CoroutineScope(Dispatchers.Default).launch {
                    coordinator.registerRefresh("guest-account") { guestAccount(app).ensure() }
                }
                wiredSync = coordinator
                coordinator
            }
        }
    }

    /**
     * The one Quran sync for the process: the reading position and the bookmarks going to the
     * server and coming back.
     *
     * It owns a scope of its own because a position is uploaded as he reads, and the reader is
     * gone by the time the request finishes. Nothing here blocks a screen: every failure is
     * reported to the caller that asked, and the phone keeps its own copy regardless.
     */
    @Volatile
    private var wiredSyncApi: com.ramadanplus.data.api.SyncApi? = null

    /** `GET /sync`: the whole account, for a phone that has just signed in. */
    fun syncApi(context: Context): com.ramadanplus.data.api.SyncApi {
        wiredSyncApi?.let { return it }
        return synchronized(this) {
            wiredSyncApi ?: com.ramadanplus.data.http.HttpSyncApi(
                ApiClient(
                    transport = UrlConnectionTransport(),
                    config = BackendConfig(BASE_URL),
                    tokens = session(context).tokens,
                    deviceId = { deviceId(context) },
                ),
            ).also { wiredSyncApi = it }
        }
    }

    fun quranSync(context: Context): QuranSync {
        wiredQuran?.let { return it }
        return synchronized(this) {
            wiredQuran ?: QuranSync(
                api = data(context).quran,
                marks = QuranMarksStore(context),
                progress = ReadingProgressStore(context),
                pages = AssetMushafPages(context),
                scope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
            ).also { wiredQuran = it }
        }
    }

    /**
     * This phone's id, made once and kept. The contract needs it before the first auth call, so it
     * cannot come from the server. It is not a person's identity: signing out does not change it,
     * and clearing the app's data does.
     */
    /** The device identity every account call carries, in one place so two screens cannot disagree. */
    fun deviceInfo(context: Context): DeviceInfo = DeviceInfo(
        deviceId = deviceId(context),
        deviceName = Build.MODEL ?: "Android",
        platform = "android",
        locale = "ar",
    )

    fun deviceId(context: Context): String {
        val prefs = context.applicationContext.getSharedPreferences(DEVICE_PREFS, Context.MODE_PRIVATE)
        prefs.getString(KEY_DEVICE_ID, null)?.let { return it }
        val created = UUID.randomUUID().toString()
        prefs.edit().putString(KEY_DEVICE_ID, created).apply()
        return created
    }

    private const val DEVICE_PREFS = "device"
    private const val KEY_DEVICE_ID = "device_id"

    /**
     * Whether this phone holds a phone account, which is the only thing the messaging door may
     * open on. A guest session has tokens and is not an account: the walk on 14 December cleared
     * the app's data, tapped واتساب, and landed in a conversation list as a guest because the door
     * asked [signedIn] and a guest answered yes.
     */
    fun hasPhoneAccount(context: Context): Boolean =
        session(context).tokens.read()?.accountKind == com.ramadanplus.data.model.ACCOUNT_KIND_PHONE
}

/**
 * Who is signed in, and how to end it.
 *
 * Deliberately small: a screen may ask whether there is a session and may sign out, and that is all.
 * The access token itself is not readable from here, so no screen can put it in a header, a log or
 * a URL of its own - the client does that, in one place.
 */
class SessionStore(internal val tokens: TokenStore) {

    fun signedIn(): Boolean = tokens.read() != null

    /**
     * Drops the session on this phone. The caller is responsible for telling the server first
     * (`accounts.logout`); the tokens are cleared whether or not the server answers, because a
     * session that cannot be ended is worse than a request that failed.
     */
    fun clear() = tokens.clear()
}
