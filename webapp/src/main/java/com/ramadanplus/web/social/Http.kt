package com.ramadanplus.web.social

import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject

/**
 * The smallest HTTP client that can carry the chat.
 *
 * The module has no libraries on purpose, and the chat needs four verbs over JSON. Everything here
 * runs on a background thread; nothing in this file touches a view.
 */
object Http {

    /** The deployed API, the same one the page talks to through `server-bridge.js`. */
    const val BASE = "https://ramadan-plus-backend.hmoo-al-king.workers.dev/v1"

    data class Response(val status: Int, val body: String) {
        fun json(): JSONObject = JSONObject(body)
        val ok: Boolean get() = status in 200..299
    }

    fun request(
        method: String,
        path: String,
        token: String? = null,
        body: JSONObject? = null,
        timeoutMs: Int = 15_000,
    ): Response {
        val connection = (URL(BASE + path).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
            setRequestProperty("Accept", "application/json")
            if (token != null) setRequestProperty("Authorization", "Bearer " + token)
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }
        try {
            if (body != null) {
                connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.let { input ->
                BufferedReader(InputStreamReader(input, Charsets.UTF_8)).use { it.readText() }
            } ?: ""
            return Response(status, text)
        } finally {
            connection.disconnect()
        }
    }
}
