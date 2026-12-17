package com.ramadanplus.web

import android.webkit.JavascriptInterface

/**
 * What the page sees as `window.RPNative`.
 *
 * The site was written against a wrapper it calls RamadanApp, and `app-bridge.js` names the whole
 * contract: `isApp`, `handlesAdhan`, `setSchedule`, `status`, `openPermissions`, `testReminder`,
 * `testAdhan`. It passes `setSchedule` an object and compares the answer to `true`, which a plain
 * JavaScript interface cannot do - it only carries strings - so the object the page sees is a small
 * shim (see [MainActivity.BRIDGE_SHIM]) and this is what the shim talks to.
 *
 * Every method here is called on a WebView thread, so anything that touches the page or the
 * settings screens is posted to the UI thread.
 */
class AdhanBridge(private val activity: MainActivity) {

    @JavascriptInterface
    fun setSchedule(json: String?): String = activity.onSchedulePayload(json)

    @JavascriptInterface
    fun status(): String = activity.adhanStatusJson()

    /**
     * Today's five times, computed on the phone, for the page to display instead of its own.
     *
     * The second half of "one source of truth": today the page still computes for display, and this
     * is what the web side can switch to so the number on the screen is the number that rings.
     */
    @JavascriptInterface
    fun getSchedule(): String = activity.adhanTodayJson()

    @JavascriptInterface
    fun openPermissions() {
        activity.runOnUiThread { activity.openAdhanPermissions() }
    }

    @JavascriptInterface
    fun testReminder() {
        activity.runOnUiThread { activity.runTestReminder() }
    }

    @JavascriptInterface
    fun testAdhan() {
        activity.runOnUiThread { activity.runTestAdhan() }
    }
}
