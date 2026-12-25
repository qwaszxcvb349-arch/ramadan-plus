package com.ramadanplus.web.social

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import java.security.MessageDigest
import java.security.SecureRandom
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

/**
 * A text socket, as the realtime loop needs it.
 *
 * The app has no HTTP library, so this is an interface with one real implementation and one
 * in-process server used by tests: the frames on the wire are real in both cases, which is the
 * point. A fake here would prove only that the loop agrees with the fake.
 */
interface ChatSocket {

    /** Performs the opening handshake. False means the server refused, or there is no route. */
    fun open(url: String, headers: Map<String, String> = emptyMap()): Boolean

    /** Sends one text message. False means the socket is gone. */
    fun send(text: String): Boolean

    /** Blocks for the next text message. Null means the server closed the socket. */
    fun receive(): String?

    fun close()
}

/**
 * RFC 6455 over a plain or TLS socket, written by hand for the same reason the PATCH calls are
 * (`RawHttp.kt`): the app carries no HTTP library, and a realtime channel is one socket and a
 * handful of frames.
 *
 * What it does: the opening handshake with `Sec-WebSocket-Accept` checked, masked client frames,
 * fragmented text reassembled, ping answered with pong, close honoured. What it does not do:
 * extensions, compression, binary payloads (the service sends JSON text and nothing else).
 */
class WebSocketChatSocket(
    private val connectTimeoutMillis: Int = 15_000,
    private val readTimeoutMillis: Int = 300_000,
    private val random: SecureRandom = SecureRandom(),
) : ChatSocket {

    private var socket: Socket? = null
    private var input: InputStream? = null
    private var output: BufferedOutputStream? = null

    @Synchronized
    override fun open(url: String, headers: Map<String, String>): Boolean {
        close()
        val target = WsUrl.parse(url) ?: return false
        val plain = Socket()
        try {
            plain.connect(InetSocketAddress(target.host, target.port), connectTimeoutMillis)
            plain.soTimeout = readTimeoutMillis
            val connected: Socket = if (target.secure) {
                val ssl = (SSLSocketFactory.getDefault() as SSLSocketFactory)
                    .createSocket(plain, target.host, target.port, true) as SSLSocket
                ssl.sslParameters = ssl.sslParameters.apply { endpointIdentificationAlgorithm = "HTTPS" }
                ssl.startHandshake()
                ssl
            } else {
                plain
            }
            val keyBytes = ByteArray(16).also { random.nextBytes(it) }
            val key = Base64.encode(keyBytes)
            val request = buildString {
                append("GET ").append(target.path).append(" HTTP/1.1\r\n")
                append("Host: ").append(target.host)
                if (target.port != target.defaultPort) append(':').append(target.port)
                append("\r\n")
                append("Upgrade: websocket\r\n")
                append("Connection: Upgrade\r\n")
                append("Sec-WebSocket-Key: ").append(key).append("\r\n")
                append("Sec-WebSocket-Version: 13\r\n")
                for ((name, value) in headers) {
                    if (name.any(::isLineBreak) || value.any(::isLineBreak)) return false
                    append(name).append(": ").append(value).append("\r\n")
                }
                append("\r\n")
            }
            val bufferedIn = BufferedInputStream(connected.getInputStream())
            val bufferedOut = BufferedOutputStream(connected.getOutputStream())
            bufferedOut.write(request.toByteArray(Charsets.US_ASCII))
            bufferedOut.flush()

            val statusLine = readLine(bufferedIn) ?: return false
            if (!statusLine.contains(" 101")) return false
            var accept: String? = null
            while (true) {
                val line = readLine(bufferedIn) ?: break
                if (line.isEmpty()) break
                val colon = line.indexOf(':')
                if (colon <= 0) continue
                val name = line.substring(0, colon).trim().lowercase()
                val value = line.substring(colon + 1).trim()
                if (name == "sec-websocket-accept") accept = value
            }
            // The accept value proves the other end understood this handshake and holds the key.
            if (accept != expectedAccept(key)) return false

            socket = connected
            input = bufferedIn
            output = bufferedOut
            return true
        } catch (failure: IOException) {
            closeQuietly(plain)
            return false
        } catch (failure: Exception) {
            closeQuietly(plain)
            return false
        }
    }

    @Synchronized
    override fun send(text: String): Boolean {
        val out = output ?: return false
        return try {
            writeFrame(out, OPCODE_TEXT, text.toByteArray(Charsets.UTF_8))
            true
        } catch (failure: IOException) {
            close()
            false
        }
    }

    @Synchronized
    override fun receive(): String? {
        val stream = input ?: return null
        val buffer = StringBuilder()
        return try {
            while (true) {
                val frame = readFrame(stream) ?: return null
                when (frame.opcode) {
                    OPCODE_TEXT, OPCODE_CONTINUATION -> {
                        buffer.append(String(frame.payload, Charsets.UTF_8))
                        if (frame.fin) return buffer.toString()
                    }
                    OPCODE_PING -> output?.let { writeFrame(it, OPCODE_PONG, frame.payload) }
                    OPCODE_PONG -> Unit
                    OPCODE_CLOSE -> {
                        close()
                        return null
                    }
                    else -> Unit
                }
            }
            @Suppress("UNREACHABLE_CODE") null
        } catch (timeout: SocketTimeoutException) {
            // Silence for longer than the read timeout: the loop reconnects and catches up over REST.
            close()
            null
        } catch (failure: IOException) {
            close()
            null
        }
    }

    @Synchronized
    override fun close() {
        val current = socket
        socket = null
        input = null
        output = null
        if (current != null) closeQuietly(current)
    }

    private fun writeFrame(out: BufferedOutputStream, opcode: Int, payload: ByteArray) {
        out.write(0x80 or opcode)
        val mask = ByteArray(4).also { random.nextBytes(it) }
        val length = payload.size
        when {
            length < 126 -> out.write(0x80 or length)
            length < 65_536 -> {
                out.write(0x80 or 126)
                out.write((length shr 8) and 0xFF)
                out.write(length and 0xFF)
            }
            else -> {
                out.write(0x80 or 127)
                for (shift in 7 downTo 0) out.write(((length.toLong() shr (8 * shift)) and 0xFF).toInt())
            }
        }
        out.write(mask)
        for (index in payload.indices) {
            out.write((payload[index].toInt() xor mask[index % 4].toInt()) and 0xFF)
        }
        out.flush()
    }

    private fun readFrame(stream: InputStream): Frame? {
        val first = stream.read()
        if (first < 0) return null
        val fin = first and 0x80 != 0
        val opcode = first and 0x0F
        val second = stream.read()
        if (second < 0) return null
        val masked = second and 0x80 != 0
        var length = (second and 0x7F).toLong()
        if (length == 126L) {
            length = ((stream.read() shl 8) or stream.read()).toLong()
        } else if (length == 127L) {
            var value = 0L
            repeat(8) { value = (value shl 8) or stream.read().toLong() }
            length = value
        }
        if (length < 0 || length > MAX_FRAME_BYTES) return null
        val mask = if (masked) ByteArray(4).also { stream.readFully(it) } else null
        val payload = ByteArray(length.toInt())
        stream.readFully(payload)
        if (mask != null) {
            for (index in payload.indices) {
                payload[index] = (payload[index].toInt() xor mask[index % 4].toInt()).toByte()
            }
        }
        return Frame(fin, opcode, payload)
    }

    private fun InputStream.readFully(target: ByteArray) {
        var read = 0
        while (read < target.size) {
            val count = read(target, read, target.size - read)
            if (count < 0) throw IOException("the socket closed mid-frame")
            read += count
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

    private fun isLineBreak(character: Char): Boolean = character == '\r' || character == '\n'

    private fun closeQuietly(target: Socket) {
        try {
            target.close()
        } catch (ignored: IOException) {
            // Already gone.
        }
    }

    private data class Frame(val fin: Boolean, val opcode: Int, val payload: ByteArray)

    internal companion object {
        const val OPCODE_CONTINUATION = 0x0
        const val OPCODE_TEXT = 0x1
        const val OPCODE_PING = 0x9
        const val OPCODE_PONG = 0xA
        const val OPCODE_CLOSE = 0x8

        /** A frame larger than this is not a chat event; refusing it keeps a hostile server small. */
        const val MAX_FRAME_BYTES = 1L * 1024 * 1024

        private const val GUID = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11"

        fun expectedAccept(key: String): String {
            val digest = MessageDigest.getInstance("SHA-1").digest((key + GUID).toByteArray(Charsets.US_ASCII))
            return Base64.encode(digest)
        }
    }
}

/** Where a `ws://` or `wss://` URL points, split the way the handshake needs it. */
internal data class WsUrl(
    val secure: Boolean,
    val host: String,
    val port: Int,
    val path: String,
) {
    val defaultPort: Int get() = if (secure) 443 else 80

    companion object {
        fun parse(url: String): WsUrl? {
            val secure = when {
                url.startsWith("wss://", true) -> true
                url.startsWith("ws://", true) -> false
                else -> return null
            }
            val rest = url.substringAfter("://")
            val authority = rest.substringBefore('/')
            val path = "/" + rest.substringAfter('/', "")
            val host = authority.substringBefore(':')
            val port = authority.substringAfter(':', "").toIntOrNull() ?: if (secure) 443 else 80
            if (host.isBlank()) return null
            return WsUrl(secure, host, port, path.ifBlank { "/" })
        }
    }
}

/**
 * Base64 for the handshake key and its answer.
 *
 * `java.util.Base64` is API 26 and this app starts at 24, so the alphabet is spelled out here
 * instead of pulling in a dependency for two short strings.
 */
internal object Base64 {

    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"

    fun encode(bytes: ByteArray): String {
        val out = StringBuilder((bytes.size + 2) / 3 * 4)
        var index = 0
        while (index < bytes.size) {
            val b0 = bytes[index].toInt() and 0xFF
            val b1 = if (index + 1 < bytes.size) bytes[index + 1].toInt() and 0xFF else 0
            val b2 = if (index + 2 < bytes.size) bytes[index + 2].toInt() and 0xFF else 0
            out.append(ALPHABET[b0 shr 2])
            out.append(ALPHABET[((b0 and 0x03) shl 4) or (b1 shr 4)])
            out.append(if (index + 1 < bytes.size) ALPHABET[((b1 and 0x0F) shl 2) or (b2 shr 6)] else '=')
            out.append(if (index + 2 < bytes.size) ALPHABET[b2 and 0x3F] else '=')
            index += 3
        }
        return out.toString()
    }
}
