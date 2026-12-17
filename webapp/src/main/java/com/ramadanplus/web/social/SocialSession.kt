package com.ramadanplus.web.social

import android.content.Context
import android.provider.Settings
import java.util.UUID
import org.json.JSONObject

/**
 * Who the app is signed in as, and the one rule that keeps a guest account alive.
 *
 * The API creates a guest account per `device_id` and warns that a second call with the same id
 * creates a second account and abandons the first. So the id is made once, stored, and the account
 * is only created when there is no stored session at all.
 */
class SocialSession(private val context: Context) {

    private val prefs = context.getSharedPreferences("social_session", Context.MODE_PRIVATE)

    val deviceId: String
        get() = prefs.getString("device_id", null) ?: makeDeviceId().also {
            prefs.edit().putString("device_id", it).apply()
        }

    val accessToken: String? get() = prefs.getString("access", null)
    val refreshToken: String? get() = prefs.getString("refresh", null)
    val userId: String? get() = prefs.getString("user_id", null)
    val displayName: String? get() = prefs.getString("display_name", null)
    val username: String? get() = prefs.getString("username", null)
    val friendCode: String? get() = prefs.getString("friend_code", null)

    val signedIn: Boolean get() = accessToken != null

    fun store(user: JSONObject?, tokens: JSONObject?) {
        val editor = prefs.edit()
        tokens?.optString("access_token")?.takeIf { it.isNotEmpty() }?.let { editor.putString("access", it) }
        tokens?.optString("refresh_token")?.takeIf { it.isNotEmpty() }?.let { editor.putString("refresh", it) }
        user?.let {
            editor.putString("user_id", it.optString("user_id", it.optString("id", "")))
            editor.putString("display_name", it.optString("display_name", ""))
            editor.putString("username", it.optString("username", ""))
            editor.putString("friend_code", it.optString("friend_code", ""))
        }
        editor.apply()
    }

    fun updateUser(user: JSONObject) = store(user, null)

    fun clear() {
        val device = deviceId
        prefs.edit().clear().putString("device_id", device).apply()
    }

    /** Stable per install, and stored before the account call so a crash cannot create two. */
    private fun makeDeviceId(): String {
        val androidId = runCatching {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
        }.getOrNull()
        return "rp-web-" + (androidId ?: UUID.randomUUID().toString())
    }
}
