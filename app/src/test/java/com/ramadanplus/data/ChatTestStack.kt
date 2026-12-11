package com.ramadanplus.data

import com.ramadanplus.data.http.HttpChatApi
import com.ramadanplus.data.http.HttpMediaApi
import com.ramadanplus.data.model.Tokens
import com.ramadanplus.data.net.ApiClient
import com.ramadanplus.data.net.BackendConfig
import com.ramadanplus.data.net.InMemoryTokenStore
import com.ramadanplus.data.net.UrlConnectionTransport

/**
 * The real client, pointed at a real loopback server.
 *
 * Every test in this package drives the same [ApiClient], [UrlConnectionTransport] and endpoint
 * classes the app ships: what is substituted is the server, not the code under test.
 */
internal fun clientFor(server: LocalApiServer): ApiClient {
    val tokens = InMemoryTokenStore(
        Tokens(
            accessToken = "access-token-for-tests",
            accessExpiresAt = "2099-01-01T00:00:00Z",
            refreshToken = "refresh-token-for-tests",
            refreshExpiresAt = "2099-01-01T00:00:00Z",
        ),
    )
    return ApiClient(UrlConnectionTransport(), BackendConfig(server.baseUrl), tokens)
}

internal fun chatApiFor(server: LocalApiServer): HttpChatApi = HttpChatApi(clientFor(server))

internal fun mediaApiFor(server: LocalApiServer): HttpMediaApi = HttpMediaApi(clientFor(server))

/** The first bytes of a real PNG, so the sniffer and the server's own rule both accept it. */
internal fun pngBytes(payload: String = "ramadan-plus"): ByteArray =
    byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A) + payload.toByteArray(Charsets.UTF_8)

/** An ISO base media file header, which is what an Android voice recording starts with. */
internal fun m4aBytes(payload: String = "voice-note"): ByteArray =
    byteArrayOf(0x00, 0x00, 0x00, 0x20, 0x66, 0x74, 0x79, 0x70, 0x4D, 0x34, 0x41, 0x20) +
        payload.toByteArray(Charsets.UTF_8)

/** A file whose contents are none of the accepted types, however it is named. */
internal fun textBytes(): ByteArray = "this is not an image".toByteArray(Charsets.UTF_8)
