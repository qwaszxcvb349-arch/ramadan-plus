package com.ramadanplus.data.net

import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

/**
 * The exchange for a method `HttpURLConnection` refuses.
 *
 * `HttpURLConnection.setRequestMethod` only accepts GET, POST, HEAD, OPTIONS, PUT, DELETE and
 * TRACE, on the JVM and on Android alike: it throws `ProtocolException: Invalid HTTP method:
 * PATCH`. Two contract endpoints are PATCH (`PATCH /groups/{id}` to rename, `PATCH
 * /groups/{id}/members/{user_id}` to change a role), and the deployed service has no method
 * override, so they cannot go through `HttpURLConnection` at all.
 *
 * This speaks HTTP/1.1 over a socket instead, which is the one portable way to send them without
 * adding a dependency to the app. It handles https by hand for the same reason, with hostname
 * verification left on. Everything here is `java.base`, so it compiles against `android.jar`.
 */
internal fun rawExchange(
    request: HttpRequest,
    connectTimeoutMillis: Int,
    readTimeoutMillis: Int,
): DataResult<HttpResponse> {
    // The query string can hold a cursor, never a token; the path alone says which call failed.
    val label = "${request.method} ${request.url.substringBefore('?')}"
    var socket: Socket? = null
    return try {
        val url = URL(request.url)
        val secure = url.protocol.equals("https", true)
        val host = url.host

        // A bearer token must never leave the device in the clear, and this socket does not go
        // through Android's cleartext policy the way HttpURLConnection does, so the rule is
        // enforced here: https, or a loopback address for the test harness. Checked before any
        // socket exists, so a refused request has no chance to write a header anywhere.
        if (!secure && !isLoopback(host)) {
            return DataResult.Failure(
                DataError.Transport(
                    reason = "$label refused: plain http is not allowed",
                    cause = "cleartext",
                ),
            )
        }
        // A line break inside a header name or value would end that header and start another one,
        // which is how a request gets split. Nothing that reaches here should contain one.
        request.headers.forEach { (name, value) ->
            if (name.any(::isLineBreak) || value.any(::isLineBreak)) {
                return DataResult.Failure(
                    DataError.Transport(
                        reason = "$label refused: a header contains a line break",
                        cause = "header injection",
                    ),
                )
            }
        }

        val port = if (url.port != -1) url.port else if (secure) 443 else 80
        val target = (url.path.ifEmpty { "/" }) + (url.query?.let { "?$it" } ?: "")

        val plain = Socket()
        plain.connect(InetSocketAddress(host, port), connectTimeoutMillis)
        plain.soTimeout = readTimeoutMillis
        socket = if (secure) {
            val ssl = (SSLSocketFactory.getDefault() as SSLSocketFactory)
                .createSocket(plain, host, port, true) as SSLSocket
            val parameters = ssl.sslParameters
            parameters.endpointIdentificationAlgorithm = "HTTPS"
            ssl.sslParameters = parameters
            ssl.startHandshake()
            ssl
        } else {
            plain
        }

        val body = request.body?.toByteArray(Charsets.UTF_8)
        val head = buildString {
            append(request.method).append(' ').append(target).append(" HTTP/1.1\r\n")
            append("Host: ").append(host)
            if (url.port != -1) append(':').append(url.port)
            append("\r\n")
            for ((name, value) in request.headers) {
                if (name.equals("Host", true) || name.equals("Content-Length", true) ||
                    name.equals("Connection", true)
                ) {
                    continue
                }
                append(name).append(": ").append(value).append("\r\n")
            }
            if (body != null) append("Content-Length: ").append(body.size).append("\r\n")
            append("Connection: close\r\n\r\n")
        }

        val output = BufferedOutputStream(socket.getOutputStream())
        output.write(head.toByteArray(Charsets.US_ASCII))
        if (body != null) output.write(body)
        output.flush()

        val input = BufferedInputStream(socket.getInputStream())
        val statusLine = readLine(input) ?: throw IOException("the server closed the connection")
        val status = statusLine.split(' ').getOrNull(1)?.toIntOrNull()
            ?: throw IOException("unreadable status line")

        val headers = LinkedHashMap<String, String>()
        while (true) {
            val line = readLine(input) ?: break
            if (line.isEmpty()) break
            val colon = line.indexOf(':')
            if (colon <= 0) continue
            headers[line.substring(0, colon).trim().lowercase()] = line.substring(colon + 1).trim()
        }

        val encoding = headers["transfer-encoding"] ?: ""
        val length = headers["content-length"]?.toIntOrNull()
        val text = when {
            encoding.contains("chunked", true) -> readChunked(input)
            length != null -> readExactly(input, length)
            status == 204 || status == 304 -> ""
            else -> input.readBytes().toString(Charsets.UTF_8)
        }
        DataResult.Success(HttpResponse(status, text, headers))
    } catch (io: IOException) {
        DataResult.Failure(
            DataError.Transport(reason = "$label did not complete", cause = io.message ?: io.javaClass.simpleName),
        )
    } catch (failure: Exception) {
        // URL() throws IllegalArgumentException for a malformed url, and a bad response can throw
        // from the parsers below. Both are transport failures, not reasons to take the app down.
        DataResult.Failure(
            DataError.Transport(reason = "$label failed", cause = failure.message ?: failure.javaClass.simpleName),
        )
    } finally {
        try {
            socket?.close()
        } catch (ignored: Exception) {
            // Already gone.
        }
    }
}

private fun isLineBreak(character: Char): Boolean = character == '\r' || character == '\n'

private fun isLoopback(host: String): Boolean =
    host == "127.0.0.1" || host == "::1" || host.equals("localhost", true)

private fun readLine(input: InputStream): String? {
    val builder = StringBuilder()
    while (true) {
        val byte = input.read()
        if (byte < 0) return if (builder.isEmpty()) null else builder.toString()
        if (byte == '\n'.code) return builder.toString()
        if (byte != '\r'.code) builder.append(byte.toChar())
    }
}

private fun readExactly(input: InputStream, length: Int): String {
    val bytes = ByteArray(length)
    var read = 0
    while (read < length) {
        val count = input.read(bytes, read, length - read)
        if (count < 0) break
        read += count
    }
    return String(bytes, 0, read, Charsets.UTF_8)
}

private fun readChunked(input: InputStream): String {
    val out = StringBuilder()
    while (true) {
        val sizeLine = readLine(input) ?: break
        val size = sizeLine.substringBefore(';').trim().toIntOrNull(16) ?: break
        if (size == 0) break
        out.append(readExactly(input, size))
        readLine(input)
    }
    return out.toString()
}
