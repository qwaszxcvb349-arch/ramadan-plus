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

    private suspend fun <T> call(
        method: String,
        path: String,
        query: Map<String, String?>,
        body: JsonValue?,
        auth: Boolean,
        deviceHeader: Boolean,
        decode: (JsonValue) -> T,
    ): DataResult<T> {
        if (!config.isConfigured) return DataResult.Failure(DataError.NotConfigured("$method $path"))

        val accessToken = if (auth) {
            tokens.read()?.accessToken
                ?: return DataResult.Failure(DataError.Unauthorized("not signed in; $method $path needs a session"))
        } else {
            null
        }

        val first = execute(method, path, query, body, accessToken, deviceHeader, decode)
        if (first is DataResult.Failure && first.error is DataError.TokenExpired && accessToken != null) {
            return when (val refreshed = refresh(accessToken)) {
                is DataResult.Failure -> refreshed
                is DataResult.Success -> execute(
                    method, path, query, body, tokens.read()?.accessToken, deviceHeader, decode,
                )
            }
        }
        return first
    }

    private suspend fun <T> execute(
        method: String,
        path: String,
        query: Map<String, String?>,
        body: JsonValue?,
        accessToken: String?,
        deviceHeader: Boolean,
        decode: (JsonValue) -> T,
    ): DataResult<T> {
        val headers = LinkedHashMap<String, String>()
        headers["Accept"] = "application/json"
        val payload = body?.toJsonString()
        if (payload != null) headers["Content-Type"] = "application/json"
        if (accessToken != null) headers["Authorization"] = "Bearer $accessToken"
        if (deviceHeader) deviceId()?.let { headers["X-Device-Id"] = it }

        val request = HttpRequest(method, config.endpoint(path, query), headers, payload)
        return when (val response = transport.execute(request)) {
            is DataResult.Failure -> response
            is DataResult.Success -> {
                val http = response.value
                if (!http.isSuccess) {
                    DataResult.Failure(mapError(http))
                } else {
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
                    try {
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
            }
        }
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
                tokens.save(result.value)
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
