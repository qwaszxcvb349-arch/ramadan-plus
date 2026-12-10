package com.ramadanplus.data

import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress

/**
 * A real HTTP server on a loopback port, so the client is exercised over an actual socket with
 * actual headers and an actual body instead of a mocked transport that could agree with a bug.
 */
internal class LocalApiServer : AutoCloseable {

    data class Recorded(
        val method: String,
        val path: String,
        val query: String?,
        val headers: Map<String, List<String>>,
        val body: String,
    ) {
        /** The value of a request header, matched case-insensitively. */
        fun header(name: String): List<String>? = headers[name.lowercase()]
    }

    private data class Scripted(val status: Int, val body: String)

    private val server: HttpServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    private val responses = HashMap<String, MutableList<Scripted>>()
    private val served = HashMap<String, Int>()
    private val recorded = mutableListOf<Recorded>()

    val baseUrl: String get() = "http://127.0.0.1:${server.address.port}/v1"

    val requests: List<Recorded> get() = synchronized(recorded) { recorded.toList() }

    fun start(): LocalApiServer {
        server.createContext("/") { exchange ->
            val body = exchange.requestBody.use { it.readBytes().toString(Charsets.UTF_8) }
            val request = Recorded(
                method = exchange.requestMethod,
                path = exchange.requestURI.path,
                query = exchange.requestURI.rawQuery,
                headers = exchange.requestHeaders.entries.associate { (name, values) -> name.lowercase() to values.toList() },
                body = body,
            )
            synchronized(recorded) { recorded += request }

            val key = "${exchange.requestMethod} ${exchange.requestURI.path}"
            // Each answer in a key's list is used once, in order; after the last one the last
            // answer repeats, so a test can script "401 then 200" and keep calling.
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
            val bytes = scripted.body.toByteArray(Charsets.UTF_8)
            exchange.responseHeaders.add("Content-Type", "application/json")
            if (bytes.isEmpty()) {
                exchange.sendResponseHeaders(scripted.status, -1)
            } else {
                exchange.sendResponseHeaders(scripted.status, bytes.size.toLong())
                exchange.responseBody.use { it.write(bytes) }
            }
        }
        server.start()
        return this
    }

    /** Answers the next call to this method and path; repeated calls queue in order. */
    fun respond(method: String, path: String, status: Int, body: String): LocalApiServer {
        synchronized(responses) {
            responses.getOrPut("$method $path") { mutableListOf() } += Scripted(status, body)
        }
        return this
    }

    fun requestsTo(method: String, path: String): List<Recorded> =
        requests.filter { it.method == method && it.path == path }

    override fun close() {
        server.stop(0)
    }
}
