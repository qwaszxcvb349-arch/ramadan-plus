package com.ramadanplus.monitoring

import android.content.Context
import android.os.Build
import android.util.Log
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import java.util.concurrent.Executors

/**
 * Every crash and every failed call, recorded on the phone and posted to this project's own backend.
 *
 * Why this and not Crashlytics: the app's dependencies are fixed by `app/build.gradle.kts`, which is
 * not mine to change, and Crashlytics needs a Gradle plugin, a `google-services.json` and a Firebase
 * project on top. The project already runs a Cloudflare Worker with a D1 database on free tiers, so
 * the reporting path is one more route on it: no card, no paid service, no new dependency, and the
 * data stays in the owner's own account. The cost is that this file is the whole system - it has to
 * be small, safe to fail, and unable to make the app worse.
 *
 * What it records:
 *  - an uncaught exception, written to disk synchronously in the handler, because anything
 *    asynchronous is lost when the process dies;
 *  - a failed playback (`QuranPlayback.fail`), with the ayah, the reciter and the URL;
 *  - a failed network call (a transport exception, or a 5xx or 429 answer).
 *
 * A row leaves the phone only when the backend echoes its id back. A 2xx on its own is not enough:
 * the deployed route answered 202 for a body it did not recognise and stored nothing, and treating
 * that as success would have quietly deleted the evidence this file exists to collect.
 *
 * What it never records: tokens, query strings, request bodies, or anything a person typed. The
 * queue is capped at 200 rows / 256 KB, duplicates collapse into a count, and a phone that cannot
 * reach the backend keeps its rows and tries again later.
 */
object ErrorLog {

    private const val TAG = "RamadanPlusErrors"

    /**
     * The project's own Worker, the same host the app's API uses (`AppDeps.BASE_URL`).
     *
     * Until the `/v1/errors` route is deployed the endpoint answers 404; that is handled: the rows
     * stay on the phone and nothing is lost or retried in a loop.
     */
    const val ENDPOINT = "https://ramadan-plus-backend.hmoo-al-king.workers.dev/v1/errors"

    private const val MAX_BATCH = 50
    private const val MIN_INTERVAL_BETWEEN_UPLOADS_MS = 60_000L
    private const val CLIENT_HEADER = "ramadan-plus-android"

    @Volatile
    private var queue: ErrorQueue? = null

    @Volatile
    private var device: String = ""

    @Volatile
    private var installId: String = ""

    @Volatile
    private var lastUploadAt: Long = 0L

    @Volatile
    private var installed: Boolean = false

    private val worker = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "ramadan-errors").apply { isDaemon = true }
    }

    /** Installs the crash handler and starts the queue. Safe to call more than once. */
    fun install(context: Context) {
        if (installed) return
        synchronized(this) {
            if (installed) return
            val app = context.applicationContext
            queue = ErrorQueue(File(app.filesDir, "errors/queue.log"))
            device = describeDevice(app)
            installId = installId(app)
            val previous = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { thread, error ->
                // Synchronous on purpose: this is the last moment this process exists.
                recordCrash(error)
                previous?.uncaughtException(thread, error)
            }
            installed = true
        }
        Log.i(TAG, "error reporting installed; ${queue?.count() ?: 0} row(s) waiting")
        flush()
    }

    /** A failure with a short kind, a one-line message, and optional detail. */
    fun record(kind: String, message: String, detail: String? = null) {
        val current = queue ?: return
        val event = ErrorEvent(
            at = System.currentTimeMillis(),
            kind = kind.take(40),
            message = ErrorQueue.redact(message, ErrorQueue.MAX_MESSAGE_CHARS),
            detail = detail?.let { ErrorQueue.redact(it, ErrorQueue.MAX_DETAIL_CHARS) },
        )
        current.append(event)
        flush()
    }

    /** A crash, recorded before the process dies. Does not try to upload. */
    fun recordCrash(error: Throwable) {
        val current = queue ?: return
        val stack = error.stackTraceToString()
        current.append(
            ErrorEvent(
                at = System.currentTimeMillis(),
                kind = "crash",
                message = ErrorQueue.redact(
                    error.javaClass.name + ": " + (error.message ?: "no message"),
                    ErrorQueue.MAX_MESSAGE_CHARS,
                ),
                detail = ErrorQueue.redact(stack, ErrorQueue.MAX_DETAIL_CHARS),
            ),
        )
    }

    /** A failed playback, with the ayah and the URL the player was on. */
    fun playback(message: String, detail: String? = null) {
        record("playback", message, detail)
    }

    /** A failed network call. The URL is kept without its query string. */
    fun network(method: String, url: String, status: Int?, detail: String? = null) {
        val where = method.uppercase() + " " + ErrorQueue.redactUrl(url)
        val message = if (status == null) "$where did not complete" else "$where answered $status"
        record("network", message, detail)
    }

    /** Posts what is waiting, in one batch, off the main thread. */
    fun flush() {
        val current = queue ?: return
        val now = System.currentTimeMillis()
        if (now - lastUploadAt < MIN_INTERVAL_BETWEEN_UPLOADS_MS) return
        lastUploadAt = now
        worker.execute { upload(current) }
    }

    /** For tests and for a deliberate wipe from settings; not called anywhere else. */
    fun pendingCount(): Int = queue?.count() ?: 0

    private fun upload(current: ErrorQueue) {
        val batch = current.pending().take(MAX_BATCH)
        if (batch.isEmpty()) return
        val body = json(batch)
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(ENDPOINT).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10_000
                readTimeout = 15_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("X-Error-Client", CLIENT_HEADER)
                setRequestProperty("X-Error-Install", installId)
            }
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            val answer = try {
                val stream = if (status >= 400) connection.errorStream else connection.inputStream
                stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            } catch (failure: Exception) {
                ""
            }
            val stored = ErrorQueue.echoedIdsIn(answer, batch)
            if (stored.isNotEmpty()) {
                current.acknowledge(stored)
                Log.i(TAG, "posted ${stored.size} of ${batch.size} error row(s)")
            } else {
                // 404 while the route is not deployed yet, 202 for a body the route does not
                // recognise, 429 when the Worker is busy: in every one of those the rows stay.
                Log.w(
                    TAG,
                    "error endpoint answered $status and echoed no ids; keeping all ${batch.size} row(s)",
                )
            }
        } catch (failure: Exception) {
            Log.w(TAG, "could not post errors: ${failure.message}")
        } finally {
            connection?.disconnect()
        }
    }

    private fun json(batch: List<ErrorEvent>): String = buildString {
        append("{\"client\":\"").append(CLIENT_HEADER).append("\",")
        append("\"install\":\"").append(jsonString(installId)).append("\",")
        append("\"device\":\"").append(jsonString(device)).append("\",")
        append("\"events\":[")
        batch.forEachIndexed { index, event ->
            if (index > 0) append(',')
            append("{\"at\":").append(event.at)
            append(",\"id\":\"").append(jsonString(event.id)).append('"')
            append(",\"kind\":\"").append(jsonString(event.kind)).append('"')
            append(",\"message\":\"").append(jsonString(event.message)).append('"')
            append(",\"count\":").append(event.count)
            event.detail?.let { append(",\"detail\":\"").append(jsonString(it)).append('"') }
            append('}')
        }
        append("]}")
    }

    private fun jsonString(value: String): String = buildString {
        value.forEach { char ->
            when (char) {
                '"' -> append("\\\"")
                '\\' -> append("\\\\")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> if (char < ' ') append("\\u%04x".format(char.code)) else append(char)
            }
        }
    }

    private fun describeDevice(context: Context): String {
        val version = runCatching {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull().orEmpty()
        return listOf(
            "android ${Build.VERSION.RELEASE} (sdk ${Build.VERSION.SDK_INT})",
            Build.MANUFACTURER + " " + Build.MODEL,
            "app $version",
        ).joinToString(" · ")
    }

    /** A random id per install, so two phones' rows can be told apart without naming either. */
    private fun installId(context: Context): String {
        val preferences = context.getSharedPreferences("error-reporting", Context.MODE_PRIVATE)
        preferences.getString("install_id", null)?.let { return it }
        val created = UUID.randomUUID().toString()
        preferences.edit().putString("install_id", created).apply()
        return created
    }
}
