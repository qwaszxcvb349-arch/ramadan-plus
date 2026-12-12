package com.ramadanplus.ui.account

import android.content.Context

/**
 * The account's own name, username and friend code, kept on the phone so the home screen can say who
 * you are without waiting for the network.
 *
 * The server is still the source of truth: [save] is written from a successful `GET /me`, and the
 * home screen shows what is here. When the network or the server is down, this is what the person
 * sees instead of an empty block or a spinner - the last identity the server confirmed, not an
 * invented one.
 */
class IdentityCache(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    data class Identity(val displayName: String, val username: String?, val friendCode: String?)

    /** What the server last confirmed, or null when it never has on this install. */
    fun read(): Identity? {
        val name = prefs.getString(KEY_NAME, null)?.takeIf { it.isNotBlank() } ?: return null
        return Identity(
            displayName = name,
            username = prefs.getString(KEY_USERNAME, null)?.takeIf { it.isNotBlank() },
            friendCode = prefs.getString(KEY_FRIEND_CODE, null)?.takeIf { it.isNotBlank() },
        )
    }

    fun save(displayName: String, username: String?, friendCode: String?) {
        prefs.edit()
            .putString(KEY_NAME, displayName)
            .putString(KEY_USERNAME, username)
            .putString(KEY_FRIEND_CODE, friendCode)
            .apply()
    }

    private companion object {
        const val PREFS = "identity_cache"
        const val KEY_NAME = "display_name"
        const val KEY_USERNAME = "username"
        const val KEY_FRIEND_CODE = "friend_code"
    }
}
