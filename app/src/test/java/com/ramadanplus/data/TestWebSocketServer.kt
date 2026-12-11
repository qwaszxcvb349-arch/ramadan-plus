package com.ramadanplus.data

import com.ramadanplus.data.net.Base64
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest

/**
 * A real WebSocket server on a loopback port, for the realtime tests.
 *
 * It performs the RFC 6455 handshake, sends unmasked text frames the way a server does, and reads
 * the masked frames the client sends. Nothing here imitates the client's parser: the bytes go over
 * a socket in both directions, which is the only way to prove a hand-rolled client works.
 */
internal class TestWebSocketServer : AutoCloseable {

    private val socket: ServerSocket = ServerSocket(0, 20, InetAddress.getByName("127.0.0.1"))
    private val scripts = mutableListOf<(Connection) -> Unit>()
    private var nextScript = 0

    @Volatile
    var accepted: Int = 0
        private set

    /** The frames the client sent, in order, across every connection. */
    val received: MutableList<String> = java.util.Collections.synchronizedList(mutableListOf<String>())

    val url: String get() = "ws://127.0.0.1:${socket.localPort}/v1/ws?token=test-token"

    /** What to do with the n-th connection. The last script repeats for later connections. */
    fun onConnection(script: (Connection) -> Unit): TestWebSocketServer {
        scripts += script
        return this
    }

    fun start(): TestWebSocketServer {
        val worker = Thread({ acceptLoop() }, "test-websocket-server")
        worker.isDaemon = true
        worker.start()
        return this
    }

    private fun acceptLoop() {
        while (!socket.isClosed) {
            val client = try {
                socket.accept()
            } catch (closed: IOException) {
                return
            }
            accepted += 1
            val script = synchronized(scripts) {
                if (scripts.isEmpty()) return@synchronized null
                val index = minOf(nextScript, scripts.size - 1)
                nextScript += 1
                scripts[index]
            }
            try {
                val connection = Connection(client)
                if (connection.handshake()) {
                    script?.invoke(connection)
                }
                connection.close()
            } catch (ignored: IOException) {
                // A test that hangs up early is the test's business.
            }
        }
    }

    override fun close() {
        try {
            socket.close()
        } catch (ignored: IOException) {
            // Already closed.
        }
    }

    internal inner class Connection(private val client: Socket) {

        private val input = BufferedInputStream(client.getInputStream())
        private val output = BufferedOutputStream(client.getOutputStream())

        fun handshake(): Boolean {
            val requestLine = readLine(input) ?: return false
            if (!requestLine.startsWith("GET ")) return false
            var key: String? = null
            while (true) {
                val line = readLine(input) ?: break
                if (line.isEmpty()) break
                val colon = line.indexOf(':')
                if (colon <= 0) continue
                if (line.substring(0, colon).trim().equals("Sec-WebSocket-Key", true)) {
                    key = line.substring(colon + 1).trim()
                }
            }
            if (key == null) return false
            val digest = MessageDigest.getInstance("SHA-1")
                .digest((key + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").toByteArray(Charsets.US_ASCII))
            val accept = Base64.encode(digest)
            val response = "HTTP/1.1 101 Switching Protocols\r\n" +
                "Upgrade: websocket\r\n" +
                "Connection: Upgrade\r\n" +
                "Sec-WebSocket-Accept: $accept\r\n\r\n"
            output.write(response.toByteArray(Charsets.US_ASCII))
            output.flush()
            return true
        }

        /** Sends one unmasked text frame, the way a server does. */
        fun sendText(text: String) {
            val payload = text.toByteArray(Charsets.UTF_8)
            output.write(0x81)
            when {
                payload.size < 126 -> output.write(payload.size)
                payload.size < 65_536 -> {
                    output.write(126)
                    output.write((payload.size shr 8) and 0xFF)
                    output.write(payload.size and 0xFF)
                }
                else -> {
                    output.write(127)
                    for (shift in 7 downTo 0) output.write(((payload.size.toLong() shr (8 * shift)) and 0xFF).toInt())
                }
            }
            output.write(payload)
            output.flush()
        }

        /** Reads one client frame, unmasks it, and records it. Null when the client went away. */
        fun readText(): String? {
            val first = input.read()
            if (first < 0) return null
            val second = input.read()
            if (second < 0) return null
            val masked = second and 0x80 != 0
            var length = (second and 0x7F).toLong()
            if (length == 126L) length = ((input.read() shl 8) or input.read()).toLong()
            if (length == 127L) {
                var value = 0L
                repeat(8) { value = (value shl 8) or input.read().toLong() }
                length = value
            }
            val mask = if (masked) ByteArray(4).also { input.readFully(it) } else ByteArray(4)
            val payload = ByteArray(length.toInt())
            input.readFully(payload)
            if (masked) {
                for (index in payload.indices) {
                    payload[index] = (payload[index].toInt() xor mask[index % 4].toInt()).toByte()
                }
            }
            val text = String(payload, Charsets.UTF_8)
            received += text
            return text
        }

        fun close() {
            try {
                client.close()
            } catch (ignored: IOException) {
                // Already gone.
            }
        }

        private fun readLine(stream: InputStream): String? {
            val builder = StringBuilder()
            while (true) {
                val byte = stream.read()
                if (byte < 0) return if (builder.isEmpty()) null else builder.toString()
                if (byte == '\n'.code) return builder.toString()
                if (byte != '\r'.code) builder.append(byte.toChar())
            }
        }

        private fun InputStream.readFully(target: ByteArray) {
            var read = 0
            while (read < target.size) {
                val count = read(target, read, target.size - read)
                if (count < 0) throw IOException("the client closed mid-frame")
                read += count
            }
        }
    }
}
