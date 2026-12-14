package com.ramadanplus.data.net

import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.json.Json
import com.ramadanplus.data.json.JsonValue
import com.ramadanplus.data.json.int
import com.ramadanplus.data.json.jsonObject
import com.ramadanplus.data.json.jsonString
import com.ramadanplus.data.json.objectOrNull
import com.ramadanplus.data.json.string
import com.ramadanplus.data.json.toJsonString
import com.ramadanplus.data.model.Tokens
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The one place that speaks the contract's HTTP conventions: `/v1` paths, JSON bodies, the
 * `Bearer` header, the `X-Device-Id` header on auth and device calls, cursor query parameters,
 * the `{ "error": { "code", "message" } }` envelope, and a single refresh-then-retry when the
 * access token has expired.
 *
 * Two rules from the specification are enforced here rather than trusted to callers:
 * - a call is never attempted without a configured host (it fails as `not_configured`);
 * - a refresh happens once, under a lock. Refresh tokens rotate on every use and reusing a
 *   rotated one revokes the whole device session, so two racing refreshes would log the user out.
 */
class ApiClient(
    private val transport: HttpTransport,
    private val config: BackendConfig,
    private val tokens: TokenStore,
    private val deviceId: () -> String? = { null },
) {

    private val refreshLock = Mutex()

    suspend fun <T> get(
        path: String,
        query: Map<String, String?> = emptyMap(),
        auth: Boolean = true,
        decode: (JsonValue) -> T,
    ): DataResult<T> = call("GET", path, query, null, auth, deviceHeader = false, decode = decode)

    suspend fun <T> post(
        path: String,
        body: JsonValue? = null,
        auth: Boolean = true,
        deviceHeader: Boolean = false,
        decode: (JsonValue) -> T,
    ): DataResult<T> = call("POST", path, emptyMap(), body, auth, deviceHeader, decode)

    suspend fun <T> put(
        path: String,
        body: JsonValue? = null,
        decode: (JsonValue) -> T,
    ): DataResult<T> = call("PUT", path, emptyMap(), body, auth = true, deviceHeader = false, decode = decode)

    suspend fun <T> patch(
        path: String,
        body: JsonValue? = null,
        decode: (JsonValue) -> T,
    ): DataResult<T> = call("PATCH", path, emptyMap(), body, auth = true, deviceHeader = false, decode = decode)

    suspend fun delete(path: String): DataResult<Unit> =
        call("DELETE", path, emptyMap(), null, auth = true, deviceHeader = false) { Unit }

    /**
     * Performs one call and maps every way it can fail before any decoding happens: an unset host,
     * a missing session, a transport failure, an error status. The caller then reads the body,
     * which is JSON for the contract's endpoints and bytes for a media download.
     */
    private suspend fun exchange(
        method: String,
        path: String?,
        absoluteUrl: String?,
        query: Map<String, String?>,
        body: JsonValue?,
        bodyBytes: ByteArray?,
        contentType: String?,
        auth: Boolean,
        deviceHeader: Boolean,
    ): DataResult<HttpResponse> {
        val label = "$method ${path ?: absoluteUrl?.substringBefore('?')}"
        if (!config.isConfigured) return DataResult.Failure(DataError.NotConfigured(label))

        val accessToken = if (auth) {
            tokens.read()?.accessToken
                ?: return DataResult.Failure(DataError.Unauthorized("not signed in; $label needs a session"))
        } else {
            null
        }

        val first = executeHttp(method, path, absoluteUrl, query, body, bodyBytes, contentType, accessToken, deviceHeader)
        if (first is DataResult.Failure && first.error is DataError.TokenExpired && accessToken != null) {
            return when (val refreshed = refresh(accessToken)) {
                is DataResult.Failure -> refreshed
                is DataResult.Success -> executeHttp(
                    method, path, absoluteUrl, query, body, bodyBytes, contentType,
                    tokens.read()?.accessToken, deviceHeader,
                )
            }
        }
        return first
    }

    private suspend fun <T> call(
        method: String,
        path: String,
        query: Map<String, String?>,
        body: JsonValue?,
        auth: Boolean,
        deviceHeader: Boolean,
        decode: (JsonValue) -> T,
    ): DataResult<T> {
        val raw = exchange(
            method = method,
            path = path,
            absoluteUrl = null,
            query = query,
            body = body,
            bodyBytes = null,
            contentType = null,
            auth = auth,
            deviceHeader = deviceHeader,
        )
        if (raw is DataResult.Failure) return raw
        return decodeBody(method, path, (raw as DataResult.Success).value, decode)
    }

    private fun <T> decodeBody(
        method: String,
        path: String,
        http: HttpResponse,
        decode: (JsonValue) -> T,
    ): DataResult<T> {
        val json = if (http.statusCode == 204 || http.body.isBlank()) {
            JsonValue.Null
        } else {
            try {
                Json.parse(http.body)
            } catch (error: Exception) {
                return DataResult.Failure(
                    DataError.Malformed("$method $path answered with a body that is not JSON"),
                )
            }
        }
        return try {
            DataResult.Success(decode(json))
        } catch (error: Exception) {
            DataResult.Failure(
                DataError.Malformed(
                    "$method $path answered with JSON this client cannot read: " +
                        (error.message ?: error.javaClass.simpleName),
                ),
            )
        }
    }

    private suspend fun executeHttp(
        method: String,
        path: String?,
        absoluteUrl: String?,
        query: Map<String, String?>,
        body: JsonValue?,
        bodyBytes: ByteArray?,
        contentType: String?,
        accessToken: String?,
        deviceHeader: Boolean,
    ): DataResult<HttpResponse> {
        val headers = LinkedHashMap<String, String>()
        headers["Accept"] = "application/json"
        val payload = bodyBytes ?: body?.toJsonString()?.toByteArray(Charsets.UTF_8)
        if (payload != null) headers["Content-Type"] = contentType ?: "application/json"
        if (accessToken != null) headers["Authorization"] = "Bearer $accessToken"
        if (deviceHeader) deviceId()?.let { headers["X-Device-Id"] = it }

        val url = absoluteUrl ?: config.endpoint(requireNotNull(path), query)
        val request = HttpRequest(method, url, headers, body?.toJsonString(), bodyBytes)
        return when (val response = transport.execute(request)) {
            is DataResult.Failure -> response
            is DataResult.Success -> {
                val http = response.value
                if (http.isSuccess) DataResult.Success(http) else DataResult.Failure(mapError(http))
            }
        }
    }

    /**
     * `POST` with a body that is not JSON, which in this app is one thing: a multipart media
     * upload. The answer is JSON like every other call, so it goes through the same decoder.
     */
    suspend fun <T> postBytes(
        path: String,
        contentType: String,
        bytes: ByteArray,
        decode: (JsonValue) -> T,
    ): DataResult<T> {
        val raw = exchange(
            method = "POST",
            path = path,
            absoluteUrl = null,
            query = emptyMap(),
            body = null,
            bodyBytes = bytes,
            contentType = contentType,
            auth = true,
            deviceHeader = false,
        )
        if (raw is DataResult.Failure) return raw
        return decodeBody("POST", path, (raw as DataResult.Success).value, decode)
    }

    /**
     * `GET` an absolute media URL and hand back the bytes exactly as they arrived.
     *
     * The URL is the server's own (`/v1/media/{id}`) and is only ever read with the session's
     * header, because the service refuses media to anyone who is not a member of the conversation
     * it was sent in. A URL on any other host is refused here rather than sent a token: nothing in
     * the contract needs it, and a message body must never be able to point the session elsewhere.
     */
    suspend fun getBytes(url: String): DataResult<ByteArray> {
        val base = config.baseUrl?.trimEnd('/')
            ?: return DataResult.Failure(DataError.NotConfigured("GET media"))
        if (!url.startsWith("$base/")) {
            return DataResult.Failure(
                DataError.Validation("media is only read from this app's own host"),
            )
        }
        val raw = exchange(
            method = "GET",
            path = null,
            absoluteUrl = url,
            query = emptyMap(),
            body = null,
            bodyBytes = null,
            contentType = null,
            auth = true,
            deviceHeader = false,
        )
        if (raw is DataResult.Failure) return raw
        return DataResult.Success((raw as DataResult.Success).value.bodyBytes)
    }

    /**
     * `POST /auth/refresh`. Only the call that still holds the stale token refreshes; a caller
     * that waited on the lock and finds a newer token simply retries with it.
     */
    private suspend fun refresh(usedAccessToken: String): DataResult<Unit> = refreshLock.withLock {
        val current = tokens.read()
            ?: return@withLock DataResult.Failure(DataError.Unauthorized("no session to refresh"))
        if (current.accessToken != usedAccessToken) return@withLock DataResult.Success(Unit)

        val result = call(
            method = "POST",
            path = "/auth/refresh",
            query = emptyMap(),
            body = jsonObject("refresh_token" to jsonString(current.refreshToken)),
            auth = false,
            deviceHeader = false,
        ) { json -> Tokens.read(json.objectOrNull("tokens") ?: json) }

        when (result) {
            is DataResult.Success -> {
                // A refresh mints new tokens for the same account, so it keeps the kind the session
                // already had instead of dropping back to unknown.
                tokens.save(result.value.copy(accountKind = current.accountKind))
                DataResult.Success(Unit)
            }
            is DataResult.Failure -> {
                when (result.error) {
                    // A rejected refresh token means the session is gone (or was reused and
                    // revoked); keeping it would retry a dead token forever.
                    is DataError.Unauthorized, is DataError.TokenExpired, is DataError.Forbidden -> tokens.clear()
                    else -> Unit
                }
                result
            }
        }
    }

    private fun mapError(response: HttpResponse): DataError {
        val parsed = Json.parseOrNull(response.body)
        val envelope = parsed?.objectOrNull("error")
        val code = envelope?.string("code")
        val message = envelope?.string("message")
            ?: "HTTP ${response.statusCode}: " + response.body.trim().take(200)
        val fields = envelope?.objectOrNull("fields")
            ?.fields
            ?.mapValues { (_, value) -> (value as? JsonValue.Str)?.value ?: value.toJsonString() }
            ?: emptyMap()
        val retryAfter = envelope?.int("retry_after_seconds") ?: parsed?.int("retry_after_seconds") ?: 0

        return when (code) {
            "validation_failed" -> DataError.Validation(message, fields)
            "unauthorized" -> DataError.Unauthorized(message)
            "token_expired" -> DataError.TokenExpired(message)
            "forbidden" -> DataError.Forbidden(message)
            "not_found" -> DataError.NotFound(message)
            "conflict" -> DataError.Conflict(message)
            "rate_limited" -> DataError.RateLimited(retryAfterSeconds = retryAfter, reason = message)
            "assistant_unavailable" -> DataError.AssistantUnavailable(message)
            null -> statusFallback(response.statusCode, message)
            else -> DataError.Server(
                statusCode = response.statusCode,
                serverCode = code,
                reason = message,
            )
        }
    }

    /**
     * A gateway, a proxy or a bare server can answer with a status and no envelope. The status
     * still means what the contract says it means, so it is read rather than flattened into one
     * generic server error. `token_expired` is deliberately not inferred: only the server may say
     * a token is stale, so a bare 401 never triggers a refresh.
     */
    private fun statusFallback(status: Int, message: String): DataError = when (status) {
        401 -> DataError.Unauthorized(message)
        403 -> DataError.Forbidden(message)
        404 -> DataError.NotFound(message)
        409 -> DataError.Conflict(message)
        429 -> DataError.RateLimited(retryAfterSeconds = 0, reason = message)
        else -> DataError.Server(statusCode = status, serverCode = "http_$status", reason = message)
    }
}
