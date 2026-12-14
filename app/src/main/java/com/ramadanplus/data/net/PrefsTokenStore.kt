package com.ramadanplus.data.net

import android.content.Context
import com.ramadanplus.data.model.Tokens

/**
 * The session, kept on the phone between launches.
 *
 * SharedPreferences in the app's private storage: no other app can read the file, and it survives a
 * process death, which is what [TokenStore] asks of the real implementation. It is NOT encrypted at
 * rest, and that is said here rather than assumed away: moving to EncryptedSharedPreferences is a
 * change to this one class and to nothing that calls it.
 *
 * Tokens never reach a log. [Tokens.toString] already redacts both, and nothing here prints.
 */
class PrefsTokenStore(context: Context) : TokenStore {

    private val context = context.applicationContext

    private val prefs = this.context
        .getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    override fun read(): Tokens? {
        val access = prefs.getString(KEY_ACCESS, null) ?: return null
        val refresh = prefs.getString(KEY_REFRESH, null) ?: return null
        return Tokens(
            accessToken = access,
            accessExpiresAt = prefs.getString(KEY_ACCESS_EXPIRES, "") ?: "",
            refreshToken = refresh,
            refreshExpiresAt = prefs.getString(KEY_REFRESH_EXPIRES, "") ?: "",
            accountKind = prefs.getString(KEY_ACCOUNT_KIND, "") ?: "",
        )
    }

    override fun save(tokens: Tokens) {
        prefs.edit()
            .putString(KEY_ACCESS, tokens.accessToken)
            .putString(KEY_ACCESS_EXPIRES, tokens.accessExpiresAt)
            .putString(KEY_REFRESH, tokens.refreshToken)
            .putString(KEY_REFRESH_EXPIRES, tokens.refreshExpiresAt)
            .putString(KEY_ACCOUNT_KIND, tokens.accountKind)
            .apply()
        // Every way a session begins - email sign-up, email sign-in, Google, a recovered account, a
        // guest account, a refreshed token - ends here. This is the one place that can hand the push
        // address to the server for the account that just signed in, so it is the place that does.
        // Wrapped because a registration is never worth failing a sign-in over.
        runCatching { com.ramadanplus.notifications.PushRegisterWorker.enqueue(context) }
    }

    override fun clear() {
        prefs.edit()
            .remove(KEY_ACCESS)
            .remove(KEY_ACCESS_EXPIRES)
            .remove(KEY_REFRESH)
            .remove(KEY_REFRESH_EXPIRES)
            .apply()
    }

    private companion object {
        const val PREFS = "session"
        const val KEY_ACCESS = "access_token"
        const val KEY_ACCESS_EXPIRES = "access_expires_at"
        const val KEY_REFRESH = "refresh_token"
        const val KEY_REFRESH_EXPIRES = "refresh_expires_at"
        const val KEY_ACCOUNT_KIND = "account_kind"
    }
}
