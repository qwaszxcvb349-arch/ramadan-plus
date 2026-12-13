package com.ramadanplus.ui.communities

import android.content.Context

/**
 * The one thing these screens have to remember between visits: that the first-follow sheet has been
 * read.
 *
 * §38 draws it as a sheet that appears once, and "once" is a fact about this phone rather than about
 * the account, so it is a local flag beside the app's other small settings. It is keyed by channel so
 * that a second channel still explains itself the first time it is followed.
 */
object CommunitiesPrefs {

    private const val FILE = "communities_prefs"

    private fun prefs(context: Context) =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun consentSeen(context: Context, channelId: String): Boolean =
        prefs(context).getBoolean("consent_$channelId", false)

    fun markConsentSeen(context: Context, channelId: String) {
        prefs(context).edit().putBoolean("consent_$channelId", true).apply()
    }
}
