package com.ramadanplus.data

import java.io.BufferedInputStream
import java.io.IOException
import java.io.InputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket

/**
 * A real HTTP server on a loopback port, so the client is exercised over an actual socket with
 * actual headers and an actual body instead of a mocked transport that could agree with a bug.
 *
 * It is built on `java.net.ServerSocket` and `java.io` only, because Android unit tests compile
 * against `android.jar`, which has neither `com.sun.net.httpserver` nor any other JDK-internal
 * package. One request per connection, answered with `Connection: close`.
 */
internal class LocalApiServer : AutoCloseable {

    data class Recorded(
        val method: String,
        val path: String,
        val query: String?,
        val headers: Map<String, List<String>>,
        val body: String,
        /** The same body as bytes, which is what a multipart upload or a picture has to be read as. */
        val bodyBytes: ByteArray = body.toByteArray(Charsets.UTF_8),
    ) {
        /** The value of a request header, matched case-insensitively. */
        fun header(name: String): List<String>? = headers[name.lowercase()]
    }

    private data class Scripted(
        val status: Int,
        val body: String,
        val bodyBytes: ByteArray = body.toByteArray(Charsets.UTF_8),
        val contentType: String = "application/json",
    )

    private val socket: ServerSocket = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
    private val responses = HashMap<String, MutableList<Scripted>>()
    private val served = HashMap<String, Int>()
    private val recorded = mutableListOf<Recorded>()

    val baseUrl: String get() = "http://127.0.0.1:${socket.localPort}/v1"

    val requests: List<Recorded> get() = synchronized(recorded) { recorded.toList() }

    fun start(): LocalApiServer {
        val worker = Thread({ acceptLoop() }, "local-api-server")
        worker.isDaemon = true
        worker.start()
        return this
    }

    /** Answers the next call to this method and path; repeated calls queue in order. */
    fun respond(method: String, path: String, status: Int, body: String): LocalApiServer {
        synchronized(responses) {
            responses.getOrPut("$method $path") { mutableListOf() } += Scripted(status, body)
        }
        return this
    }

    /**
     * Answers with raw bytes instead of JSON text.
     *
     * A picture or a recording is not UTF-8, so a harness that only ever handed back a string
     * could not prove the client keeps the bytes it downloaded intact.
     */
    fun respondBytes(
        method: String,
        path: String,
        status: Int,
        bytes: ByteArray,
        contentType: String = "application/octet-stream",
    ): LocalApiServer {
        synchronized(responses) {
            responses.getOrPut("$method $path") { mutableListOf() } += Scripted(
                status = status,
                body = String(bytes, Charsets.UTF_8),
                bodyBytes = bytes,
                contentType = contentType,
            )
        }
        return this
    }

    fun requestsTo(method: String, path: String): List<Recorded> =
        requests.filter { it.method == method && it.path == path }

    override fun close() {
        try {
            socket.close()
        } catch (ignored: IOException) {
            // Closing twice is fine; the accept loop is already unwinding.
        }
    }

    private fun acceptLoop() {
        while (!socket.isClosed) {
            val client = try {
                socket.accept()
            } catch (closed: IOException) {
                return
            }
            try {
                serve(client)
            } catch (ignored: IOException) {
                // A client that hangs up mid-request is the test's problem, not the harness's.
            } finally {
                try {
                    client.close()
                } catch (ignored: IOException) {
                    // Nothing left to close.
                }
            }
        }
    }

    private fun serve(client: Socket) {
        val input = BufferedInputStream(client.getInputStream())
        val requestLine = readLine(input) ?: return
        val parts = requestLine.split(' ')
        if (parts.size < 2) return
        val method = parts[0]
        val target = parts[1]

        val headers = LinkedHashMap<String, MutableList<String>>()
        while (true) {
            val line = readLine(input) ?: break
            if (line.isEmpty()) break
            val colon = line.indexOf(':')
            if (colon <= 0) continue
            val name = line.substring(0, colon).trim().lowercase()
            val value = line.substring(colon + 1).trim()
            headers.getOrPut(name) { mutableListOf() } += value
        }

        val length = headers["content-length"]?.firstOrNull()?.toIntOrNull() ?: 0
        val bodyBytes = if (length > 0) {
            val bytes = ByteArray(length)
            var read = 0
            while (read < length) {
                val count = input.read(bytes, read, length - read)
                if (count < 0) break
                read += count
            }
            bytes.copyOf(read)
        } else {
            ByteArray(0)
        }
        val body = String(bodyBytes, Charsets.UTF_8)

        val path = target.substringBefore('?')
        val query = target.substringAfter('?', "").ifEmpty { null }
        val request = Recorded(
            method = method,
            path = path,
            query = query,
            headers = headers.mapValues { (_, values) -> values.toList() },
            body = body,
            bodyBytes = bodyBytes,
        )
        synchronized(recorded) { recorded += request }

        val key = "$method $path"
        // Each answer in a key's list is used once, in order; after the last one the last answer
        // repeats, so a test can script "401 then 200" and keep calling.
        val scripted = synchronized(responses) {
            val list = responses[key]
            if (list.isNullOrEmpty()) {
                Scripted(404, """{"error":{"code":"not_found","message":"no scripted answer for $key"}}""")
            } else {
                val index = served[key] ?: 0
                served[key] = index + 1
                list[minOf(index, list.size - 1)]
            }
        }

        write(client, scripted)
    }

    private fun write(client: Socket, scripted: Scripted) {
        val bytes = scripted.bodyBytes
        val head = "HTTP/1.1 ${scripted.status} ${reason(scripted.status)}\r\n" +
            "Content-Type: ${scripted.contentType}\r\n" +
            "Content-Length: ${bytes.size}\r\n" +
            "Connection: close\r\n" +
            "\r\n"
        val output = client.getOutputStream()
        output.write(head.toByteArray(Charsets.US_ASCII))
        if (bytes.isNotEmpty()) output.write(bytes)
        output.flush()
    }

    private fun readLine(input: InputStream): String? {
        val builder = StringBuilder()
        while (true) {
            val byte = input.read()
            if (byte < 0) return if (builder.isEmpty()) null else builder.toString()
            if (byte == '\n'.code) return builder.toString()
            if (byte != '\r'.code) builder.append(byte.toChar())
        }
    }

    private fun reason(status: Int): String = when (status) {
        200 -> "OK"
        201 -> "Created"
        204 -> "No Content"
        400 -> "Bad Request"
        401 -> "Unauthorized"
        403 -> "Forbidden"
        404 -> "Not Found"
        409 -> "Conflict"
        422 -> "Unprocessable Entity"
        429 -> "Too Many Requests"
        500 -> "Internal Server Error"
        503 -> "Service Unavailable"
        else -> "Status"
    }
}
