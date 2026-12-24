package com.ramadanplus.web

import android.util.Log
import android.webkit.JavascriptInterface
import org.json.JSONObject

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
    fun setSchedule(json: String?): String {
        // The page's own bridge module pushes this on every launch and every five seconds while the
        // page is visible. A line here is the difference between "the page never called" and "the
        // page called and the schedule was refused", which are two different bugs in two different
        // repositories.
        Log.i("RamadanPlusApp", "bridge: setSchedule called with " + (json?.length ?: 0) + " characters")
        return activity.onSchedulePayload(json)
    }

    @JavascriptInterface
    fun status(): String = activity.adhanStatusJson()

    /**
     * What the app has armed, for the page's reminders list (`app.nextReminders`).
     *
     * A JSON string, like every other method here - an Android JavaScript interface can return a
     * string and nothing else structured. The page therefore parses it; returning the array's text
     * and having the page iterate over it would throw inside its list builder.
     */
    @JavascriptInterface
    fun remindersJson(): String = UpcomingReminders.json(activity)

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

    /**
     * Whatever the page can tell the app about itself, logged rather than assumed.
     *
     * The page's build number is drawn inside its own scripts, so it cannot be read from the
     * document; its service worker's cache names carry the build instead, and this is how they reach
     * the log.
     */
    /**
     * The page's first painted frame.
     *
     * One line, and the reason it exists: the location question is the page's to ask, and whether it
     * arrives before the page has drawn anything is a fact about the product, not an opinion. With
     * this line next to the geolocation one, the order is readable from the log.
     */
    /**
     * «الأذان والصلاحيات» in the site's settings: bring the exact-alarm question back.
     *
     * The dialog is asked once per install and never over the first-run, so this is the way a person
     * who said «مش دلوقتي» can find it again. It is the only path that overrides the once-only guard.
     */
    @JavascriptInterface
    fun askExactAlarms() {
        activity.runOnUiThread { activity.maybeAskForExactAlarms(force = true) }
    }

    @JavascriptInterface
    fun firstPaint(unused: String?) {
        Log.i("RamadanPlusApp", "page first paint")
    }

    /**
     * How much of the site is stored for offline use: `{caches:[...], files:N}`.
     *
     * One line, because "does the app open with no network" is answered by whether the phone holds a
     * copy, and the number is the difference between a guess and a fact.
     */
    @JavascriptInterface
    fun offlineCache(payload: String?) {
        val json = JsonPayload.objectOf(payload)
        val files = json?.optInt("files", 0) ?: 0
        val names = json?.optJSONArray("caches")?.let { array ->
            (0 until array.length()).map { array.optString(it) }
        } ?: emptyList()
        // The names go on both lines. "cache empty" alone says nothing about which origin filled
        // what: a page at a different origin has its own caches, and an empty list is the difference
        // between "not filled yet" and "filled somewhere else".
        val where = if (names.isEmpty()) "none" else names.joinToString(",")
        if (files > 0) {
            Log.i("RamadanPlusApp", "offline: cache ready with " + files + " files in " + where)
        } else {
            Log.i("RamadanPlusApp", "offline: cache empty (caches: " + where + ")")
        }
    }

    /**
     * How the page's Quran text bundle is doing: `{ready, count, total}` or `{asked:true}`.
     *
     * One line per answer, because "the app asked" and "the text is on the phone" are different
     * facts and only the second one means a surah can be read with no network.
     */
    /**
     * One thing the repair round looked at: `{what, count, total, ready}`.
     *
     * The page reports what it found; the app writes it down. A round that finds the Quran text whole
     * and the offline pack whole says so, which is how "nothing missing" is a fact rather than a hope.
     */
    @JavascriptInterface
    fun repairStep(payload: String?) {
        val json = JsonPayload.objectOf(payload)
        val what = json?.optString("what", "?") ?: "?"
        val count = json?.optInt("count", 0) ?: 0
        val total = json?.optInt("total", 0) ?: 0
        val ready = json?.optBoolean("ready", false) ?: false
        if (ready) {
            Log.i("RamadanPlusApp", "repair: " + what + " whole (" + count + "/" + total + ")")
        } else {
            Log.i("RamadanPlusApp", "repair: missing " + what + " (" + count + "/" + total + "), asked for it")
        }
        activity.repairStepAnswered(what, ready)
    }

    @JavascriptInterface
    fun mushafText(payload: String?) {
        val json = JsonPayload.objectOf(payload)
        val count = json?.optInt("count", 0) ?: 0
        val total = json?.optInt("total", 0) ?: 0
        when {
            json?.optBoolean("asked", false) == true ->
                Log.i("RamadanPlusApp", "offline: mushaf bundle asked")
            json?.optBoolean("ready", false) == true ->
                Log.i("RamadanPlusApp", "offline: mushaf bundle " + count + "/" + total)
            else ->
                Log.i("RamadanPlusApp", "offline: mushaf bundle busy " + count + "/" + total)
        }
    }

    @JavascriptInterface
    fun notePage(payload: String?) {
        Log.i("RamadanPlusApp", "page state=" + (payload ?: ""))
        // The page reports every screen change here. The wrapper needs that list because the WebView's
        // own history does not follow the page's pushState - canGoBack() answers false while the page
        // sits three entries deep - so back had nothing to go back to and left the app.
        val screen = runCatching { org.json.JSONObject(payload ?: "").optString("screen") }.getOrNull()
        if (!screen.isNullOrBlank()) activity.noteScreen(screen)
    }

    // ------------------------------------------------------------ permissions, one at a time

    /**
     * Opens the one system screen a permission needs: "notifications", "exactAlarm", "battery" or
     * "sound". Asked for when the feature is turned on, never all at once on first launch.
     */
    /** `{notifications, exactAlarm, battery, sound}` - what the phone allows right now. */
    @JavascriptInterface
    fun permissionState(): String = activity.permissionStateJson()

    @JavascriptInterface
    fun openPermission(kind: String?): String {
        val opened = activity.openOnePermission(kind ?: "")
        Log.i("RamadanPlusApp", "permission screen asked for " + kind + " opened=" + opened)
        return if (opened) "true" else "false"
    }

    // ------------------------------------------------------------ the dhikr read aloud

    /**
     * The page's `dhikrVoice` setting: `{enabled, slots:["06:30","18:00"], text, title}`.
     *
     * While it is off nothing is armed and nothing is spoken; while it is on the phone reads the
     * current dhikr at those times with the app closed.
     */
    @JavascriptInterface
    fun setDhikrVoice(payload: String?): String = try {
        if (DhikrVoice.set(activity, payload ?: "")) "true" else "false"
    } catch (failure: Exception) {
        Log.w("RamadanPlusDhikr", "setDhikrVoice: " + failure.message)
        "false"
    }

    @JavascriptInterface
    fun getDhikrVoice(): String = DhikrVoice.json(activity)

    /**
     * The repeating dhikr: `{enabled, text, everyMinutes}` - the same voice, on a fixed interval,
     * with the app closed. The shortest interval the platform honours is five minutes.
     */
    @JavascriptInterface
    fun setRepeatingDhikr(payload: String?): String = try {
        if (DhikrVoice.setRepeating(activity, payload ?: "")) "true" else "false"
    } catch (failure: Exception) {
        Log.w("RamadanPlusDhikr", "setRepeatingDhikr: " + failure.message)
        "false"
    }

    @JavascriptInterface
    fun getRepeatingDhikr(): String = DhikrVoice.repeatingJson(activity)

    @JavascriptInterface
    fun stopRepeatingDhikr(): String {
        DhikrVoice.stopRepeating(activity)
        return "true"
    }

    /**
     * «قف» from the page: both voices stop - the reply being read in the app, and the dhikr being
     * read by the service with the app closed.
     */
    @JavascriptInterface
    fun stopSpeaking(): String {
        activity.runOnUiThread { Speech.stop(activity) }
        DhikrVoice.stop(activity)
        return "true"
    }

    /** The page's «قف»: the reading stops now, and the person is not read to again until the next time. */
    /**
     * The iqama gap and the warning before the adhan, as the settings screen sets them.
     *
     * `{iqama:{Fajr:20,...}, soonOn:true, soon:{Fajr:10,...}}` - a missing key keeps its value, and a
     * number out of range is clamped, so a half-built screen cannot leave a prayer with no gap.
     */
    @JavascriptInterface
    fun setReminders(payload: String?): String = try {
        if (Reminders.set(activity, payload ?: "")) "true" else "false"
    } catch (failure: Exception) {
        Log.w("RamadanPlusReminders", "setReminders: " + failure.message)
        "false"
    }

    @JavascriptInterface
    fun getReminders(): String = Reminders.json(activity)

    @JavascriptInterface
    fun stopDhikrVoice(): String {
        DhikrVoice.stop(activity)
        return "true"
    }

    // ------------------------------------------------------------ the wird reminder

    /** `{hhmm, pages}` - the page's clock time and its page count, kept and rung by the app. */
    @JavascriptInterface
    fun setWirdReminder(payload: String?): String = try {
        val json = JsonPayload.objectOf(payload) ?: JSONObject("")
        val placed = WirdReminder.set(activity, json.optString("hhmm"), json.optInt("pages", 0))
        if (placed) "true" else "false"
    } catch (failure: Exception) {
        Log.w("RamadanPlusWird", "setWirdReminder: " + failure.message)
        "false"
    }

    @JavascriptInterface
    fun clearWirdReminder(): String = if (WirdReminder.clear(activity)) "true" else "false"

    @JavascriptInterface
    fun getWirdReminder(): String = WirdReminder.json(activity)

    // ------------------------------------------------------------ which adhan rings

    @JavascriptInterface
    fun setAdhanVoice(name: String?): String = try {
        if (AdhanVoice.set(activity, name ?: "")) "true" else "false"
    } catch (failure: Exception) {
        Log.w("RamadanPlusAdhan", "setAdhanVoice: " + failure.message)
        "false"
    }

    @JavascriptInterface
    fun getAdhanVoice(): String = AdhanVoice.json(activity)

    /** The app's real version, for a page whose own CONFIG.version does not exist. */
    @JavascriptInterface
    fun appVersion(): String = JSONObject()
        .put("name", BuildConfig.VERSION_NAME)
        .put("code", BuildConfig.VERSION_CODE)
        .toString()

    // ------------------------------------------------------------ the voice

    @JavascriptInterface
    fun voiceAvailable(): String = if (Speech.available(activity)) "true" else "false"

    /** Blocks this WebView thread until the recogniser answers; answers "" when it cannot. */
    @JavascriptInterface
    fun listenOnce(): String = try {
        Speech.listenOnce(activity)
    } catch (failure: Exception) {
        Log.w("RamadanPlusSpeech", "listenOnce: " + failure.message)
        ""
    }

    /** `{id, text}` - speaks the reply and answers "true"; the shim resolves its promise by id. */
    @JavascriptInterface
    fun speak(payload: String?): String = try {
        val json = JsonPayload.objectOf(payload) ?: JSONObject("")
        val started = Speech.speak(activity, json.optString("text")) { id -> activity.speechFinished(id) }
        if (started > 0) "true" else "false"
    } catch (failure: Exception) {
        Log.w("RamadanPlusSpeech", "speak: " + failure.message)
        "false"
    }
}
