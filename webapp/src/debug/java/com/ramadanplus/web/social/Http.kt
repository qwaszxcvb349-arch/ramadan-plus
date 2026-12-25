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

    /**
     * The one multipart route: `POST /media` with a file and a `kind`.
     *
     * Written by hand because the module carries no libraries, and the boundary has to be built
     * byte for byte so the server's magic-byte check sees the real file.
     */
    fun upload(
        path: String,
        token: String,
        fieldName: String,
        filename: String,
        mime: String,
        bytes: ByteArray,
        fields: Map<String, String> = emptyMap(),
        timeoutMs: Int = 60_000,
    ): Response {
        val boundary = "----ramadanplus" + System.nanoTime()
        val connection = (URL(BASE + path).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
            doOutput = true
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Authorization", "Bearer " + token)
            setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary)
        }
        try {
            connection.outputStream.use { out ->
                for ((key, value) in fields) {
                    out.write(
                        ("--" + boundary + "\r\nContent-Disposition: form-data; name=\"" + key +
                            "\"\r\n\r\n" + value + "\r\n").toByteArray(Charsets.UTF_8),
                    )
                }
                out.write(
                    ("--" + boundary + "\r\nContent-Disposition: form-data; name=\"" + fieldName +
                        "\"; filename=\"" + filename + "\"\r\nContent-Type: " + mime + "\r\n\r\n")
                        .toByteArray(Charsets.UTF_8),
                )
                out.write(bytes)
                out.write(("\r\n--" + boundary + "--\r\n").toByteArray(Charsets.UTF_8))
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

    /** The bytes behind a media id: the route answers with a short-lived redirect or the file. */
    fun bytes(path: String, token: String?, timeoutMs: Int = 30_000): ByteArray {
        val connection = (URL(BASE + path).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
            instanceFollowRedirects = true
            if (token != null) setRequestProperty("Authorization", "Bearer " + token)
        }
        try {
            if (connection.responseCode !in 200..299) throw java.io.IOException("HTTP " + connection.responseCode)
            return connection.inputStream.use { it.readBytes() }
        } finally {
            connection.disconnect()
        }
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
