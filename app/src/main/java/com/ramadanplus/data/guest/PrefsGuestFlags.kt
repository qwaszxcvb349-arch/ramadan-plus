package com.ramadanplus.data.guest

import android.content.Context

/**
 * The guest flag, in the app's own private storage.
 *
 * `commit()` rather than `apply()` on purpose: this value is written immediately before a network
 * call that creates an account, and the whole reason it exists is that the write must have happened
 * even if the process dies during that call. `apply()` would return before the disk write.
 */
class PrefsGuestFlags(context: Context) : GuestFlags {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    override fun read(): String? = prefs.getString(KEY, null)

    override fun write(value: String) {
        prefs.edit().putString(KEY, value).commit()
    }

    private companion object {
        const val PREFS = "guest_account"
        const val KEY = "stage"
    }
}
