package com.ramadanplus.twa

import android.app.Activity
import android.content.ComponentName
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.browser.customtabs.CustomTabsCallback
import androidx.browser.customtabs.CustomTabsClient
import androidx.browser.customtabs.CustomTabsServiceConnection
import androidx.browser.customtabs.CustomTabsSession
import androidx.browser.trusted.TrustedWebActivityIntent
import androidx.browser.trusted.TrustedWebActivityIntentBuilder

/**
 * رمضان بلس, opened as a Trusted Web Activity.
 *
 * The page is the product; what this class buys is the browser underneath it. Chrome's engine means
 * the adhan and the Quran recitations keep playing with the screen off, the site's own notifications
 * can arrive, and the position question is Chrome's to ask - none of which a WebView can do. And
 * because `/.well-known/assetlinks.json` on the site carries this package's certificate, Chrome
 * verifies the app owns the domain and drops the address bar, so it does not look like a browser.
 *
 * If the phone has no browser that can host a Trusted Web Activity, the app says so in Arabic
 * instead of leaving a blank screen. That case is a phone without Chrome, which is rare on Android
 * and is the one thing this build cannot work around.
 */
class LauncherActivity : Activity() {

    companion object {
        /**
         * The live site. Hyphens in the account subdomain, not dots: `hmoo-al.king` does not
         * resolve, `hmoo-al-king` does. It has already been written with a dot once.
         */
        private const val START_URL = "https://ramadan-plus.hmoo-al-king.workers.dev/"
    }

    private var session: CustomTabsSession? = null
    private var launch: TrustedWebActivityIntent? = null
    private var launched = false
    private var connection: CustomTabsServiceConnection? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val provider = CustomTabsClient.getPackageName(this, null)
        if (provider == null) {
            noBrowser()
            return
        }

        val serviceConnection = object : CustomTabsServiceConnection() {
            override fun onCustomTabsServiceConnected(
                name: ComponentName,
                client: CustomTabsClient,
            ) {
                client.warmup(0L)
                val newSession = client.newSession(object : CustomTabsCallback() {})
                session = newSession
                if (newSession != null) {
                    launch = TrustedWebActivityIntentBuilder(Uri.parse(START_URL))
                        .build(newSession)
                }
                start()
            }

            override fun onServiceDisconnected(name: ComponentName) {
                session = null
            }
        }
        connection = serviceConnection
        if (!CustomTabsClient.bindCustomTabsService(this, provider, serviceConnection)) {
            noBrowser()
        }
    }

    /** Starts the activity once, whichever callback arrives first. */
    private fun start() {
        if (launched) return
        val twa = launch ?: return
        launched = true
        // launch() is the library's own entry point: it starts the intent and keeps the session
        // alive for the page's lifetime.
        twa.launchTrustedWebActivity(this)
        finish()
    }

    private fun noBrowser() {
        Toast.makeText(
            this,
            "التطبيق محتاج متصفح كروم على التليفون عشان يفتح. نزّل كروم وجرّب تاني.",
            Toast.LENGTH_LONG,
        ).show()
        finish()
    }

    override fun onDestroy() {
        connection?.let { runCatching { unbindService(it) } }
        connection = null
        super.onDestroy()
    }
}
