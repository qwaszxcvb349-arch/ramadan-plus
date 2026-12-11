package com.ramadanplus.ui.nav

import android.content.Context
import android.os.Build
import com.ramadanplus.data.RamadanPlusData
import com.ramadanplus.data.guest.GuestAccount
import com.ramadanplus.data.guest.PrefsGuestFlags
import com.ramadanplus.data.model.DeviceInfo
import com.ramadanplus.data.net.BackendConfig
import com.ramadanplus.data.net.PrefsTokenStore
import com.ramadanplus.data.net.TokenStore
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
     * The deployed service. Configuration, not a literal scattered through the client: every path
     * in the contract is relative to `/v1`, and this is the only place the host is written down.
     */
    const val BASE_URL = "https://ramadan-plus-backend.hmoo-al-king.workers.dev/v1"

    @Volatile
    private var wired: RamadanPlusData? = null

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
     * The guest account for this install: the same session store the client reads, the flag that
     * says whether a call was ever made, and the one call that creates an account.
     *
     * A new instance every time is deliberate - it holds no state of its own, and the tokens and the
     * flag it reads are the durable ones, so two instances cannot disagree about what happened.
     */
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
     * This phone's id, made once and kept. The contract needs it before the first auth call, so it
     * cannot come from the server. It is not a person's identity: signing out does not change it,
     * and clearing the app's data does.
     */
    fun deviceId(context: Context): String {
        val prefs = context.applicationContext.getSharedPreferences(DEVICE_PREFS, Context.MODE_PRIVATE)
        prefs.getString(KEY_DEVICE_ID, null)?.let { return it }
        val created = UUID.randomUUID().toString()
        prefs.edit().putString(KEY_DEVICE_ID, created).apply()
        return created
    }

    private const val DEVICE_PREFS = "device"
    private const val KEY_DEVICE_ID = "device_id"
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
