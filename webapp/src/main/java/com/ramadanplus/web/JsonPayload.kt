package com.ramadanplus.web

import org.json.JSONObject
import org.json.JSONTokener

/**
 * The page's payload as an object, whether it sent the object or a JSON string holding one.
 *
 * `app-bridge.js` stringifies before handing the schedule over, and a second `JSON.stringify`
 * anywhere on the page turns that into a string of a string. The device run of 19 Dec showed
 * exactly that: the page called `setSchedule` with 884 characters and the app answered "the page
 * sent a schedule that is not JSON", so the adhan was never armed while both sides looked fine.
 *
 * Unwrapping here means one extra stringify on the page cannot quietly switch the adhan off. It
 * only accepts a string that holds an object: a bare number or a plain word is still refused.
 */
internal object JsonPayload {

    fun objectOf(raw: String?, depth: Int = 0): JSONObject? {
        val text = raw?.trim()
        if (text.isNullOrEmpty() || text == "null") return null
        val value = runCatching { JSONTokener(text).nextValue() }.getOrNull() ?: return null
        return when (value) {
            is JSONObject -> value
            // A string of a string of an object stops here rather than recursing without end.
            is String -> if (depth < 3) objectOf(value, depth + 1) else null
            else -> null
        }
    }
}
