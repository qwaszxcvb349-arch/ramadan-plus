package com.ramadanplus.data.net

import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.monitoring.ErrorLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

/**
 * One HTTP request, as the API client builds it. The URL is absolute and already encoded.
 *
 * [bodyBytes] is for the one body in this app that is not text: a multipart media upload. When it
 * is set it wins over [body], because a JSON string and a file cannot be the same body.
 */
data class HttpRequest(
    val method: String,
    val url: String,
    val headers: Map<String, String> = emptyMap(),
    val body: String? = null,
    val bodyBytes: ByteArray? = null,
)

/**
 * One HTTP response.
 *
 * [body] is the same bytes read as UTF-8 text, which is what a JSON answer is. [bodyBytes] keeps
 * them exactly as they arrived, because an image or a voice note put through a text decoder comes
 * back corrupted. Both come from one read of the stream.
 */
data class HttpResponse(
    val statusCode: Int,
    val body: String,
    val headers: Map<String, String> = emptyMap(),
    val bodyBytes: ByteArray = body.toByteArray(Charsets.UTF_8),
) {
    val isSuccess: Boolean get() = statusCode in 200..299
}

/**
 * The one place the app talks to the network.
 *
 * It is an interface so a test can hand the API client a recorded or local server without a
 * socket, and so the transport can be swapped without touching a single endpoint call.
 */
interface HttpTransport {
    suspend fun execute(request: HttpRequest): DataResult<HttpResponse>
}

/**
 * The real transport: one `HttpURLConnection` per request, UTF-8 in and out, no redirects
 * followed (a redirect on an API call is a contract surprise, not something to chase silently).
 *
 * Timeouts are finite so a dead connection cannot leave a screen spinning forever. A failure
 * that never reached the server comes back as [DataError.Transport]; an HTTP error status comes
 * back as a successful [HttpResponse] and is interpreted by the caller, which is the only layer
 * that knows the contract's error envelope.
 */
class UrlConnectionTransport(
    private val connectTimeoutMillis: Int = DEFAULT_CONNECT_TIMEOUT_MILLIS,
    private val readTimeoutMillis: Int = DEFAULT_READ_TIMEOUT_MILLIS,
) : HttpTransport {

    override suspend fun execute(request: HttpRequest): DataResult<HttpResponse> =
        withContext(Dispatchers.IO) {
            // HttpURLConnection accepts only the methods in its own list and throws
            // ProtocolException for anything else, on the JVM and on Android. The contract has two
            // PATCH endpoints, so those go over a socket instead (see RawHttp.kt).
            if (request.method.uppercase(Locale.US) !in HTTP_URL_CONNECTION_METHODS) {
                return@withContext rawExchange(request, connectTimeoutMillis, readTimeoutMillis)
            }
            var connection: HttpURLConnection? = null
            try {
                connection = (URL(request.url).openConnection() as HttpURLConnection).apply {
                    requestMethod = request.method
                    connectTimeout = connectTimeoutMillis
                    readTimeout = readTimeoutMillis
                    instanceFollowRedirects = false
                    for ((name, value) in request.headers) setRequestProperty(name, value)
                }
                val payload = request.bodyBytes ?: request.body?.toByteArray(Charsets.UTF_8)
                if (payload != null) {
                    connection.doOutput = true
                    connection.setFixedLengthStreamingMode(payload.size)
                    connection.outputStream.use { it.write(payload) }
                }
                val status = connection.responseCode
                // A 5xx or a 429 is the backend telling us it is in trouble; a 4xx is the client
                // being told it asked wrong, which is a bug we would see in tests, not noise to
                // report from every phone.
                if (status >= 500 || status == 429) {
                    ErrorLog.network(request.method, request.url, status)
                }
                val stream = if (status >= 400) connection.errorStream else connection.inputStream
                val bytes = stream?.use { it.readBytes() } ?: ByteArray(0)
                val headers = connection.headerFields
                    .filterKeys { it != null }
                    .mapValues { (_, values) -> values.joinToString(",") }
                DataResult.Success(HttpResponse(status, bytes.toString(Charsets.UTF_8), headers, bytes))
            } catch (io: IOException) {
                // The query string can hold a cursor, never a token; the path alone is enough to
                // say which call failed without putting anything sensitive in a log line.
                ErrorLog.network(request.method, request.url, null, io.message ?: io.javaClass.simpleName)
                DataResult.Failure(
                    DataError.Transport(
                        reason = "${request.method} ${request.url.substringBefore('?')} did not complete",
                        cause = io.message ?: io.javaClass.simpleName,
                    ),
                )
            } finally {
                connection?.disconnect()
            }
        }

    companion object {
        const val DEFAULT_CONNECT_TIMEOUT_MILLIS = 15_000
        const val DEFAULT_READ_TIMEOUT_MILLIS = 20_000

        /** The methods `HttpURLConnection.setRequestMethod` will accept. Everything else is raw. */
        internal val HTTP_URL_CONNECTION_METHODS =
            setOf("GET", "POST", "HEAD", "OPTIONS", "PUT", "DELETE", "TRACE")
    }
}
