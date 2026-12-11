package com.ramadanplus.data.chat

import com.ramadanplus.data.net.ChatSocket

/**
 * The realtime receive loop: connect, read events, reconnect when the socket goes away.
 *
 * It is deliberately dumb. It holds no conversation state, decides nothing about what a message
 * means, and never writes: it hands every frame to [onEvent] and lets the screen's controller
 * apply it. A reconnect is not a recovery by itself - the caller reloads over REST when
 * [onConnection] says the socket is back, because the events sent while it was down are gone.
 *
 * Backoff grows from one second to thirty. The loop stops when [stop] is called, when there is no
 * session to connect with, or when the socket cannot be opened at all and the app is closing.
 */
class ChatRealtime(
    private val socket: ChatSocket,
    private val url: () -> String?,
    private val onEvent: (ChatEvent) -> Unit,
    private val onConnection: (Boolean) -> Unit = {},
    private val backoffMillis: (Int) -> Long = { attempt -> minOf(30_000L, 1_000L shl minOf(attempt, 5)) },
    private val sleep: (Long) -> Unit = { millis -> Thread.sleep(millis) },
) {

    @Volatile
    private var stopped = false

    /** The number of successful connections so far, so a test can see a reconnect happened. */
    @Volatile
    var connects: Int = 0
        private set

    fun stop() {
        stopped = true
        socket.close()
    }

    /** Runs until [stop]. Blocking by design: the caller owns the thread. */
    fun run() {
        var attempt = 0
        var connected = false
        try {
            while (!stopped) {
                val target = url()
                // No session means nothing to listen to. The caller starts the loop again when
                // there is one, rather than this loop polling the token store forever.
                if (target == null) return
                if (socket.open(target)) {
                    attempt = 0
                    connects += 1
                    connected = true
                    onConnection(true)
                    // The service answers pong; a socket that cannot carry this is already dead.
                    socket.send(KEEPALIVE)
                    while (!stopped) {
                        val text = socket.receive() ?: break
                        val event = ChatFrames.parse(text) ?: continue
                        runCatching { onEvent(event) }
                    }
                    if (connected) {
                        connected = false
                        onConnection(false)
                    }
                } else {
                    attempt += 1
                }
                if (stopped) break
                sleep(backoffMillis(attempt))
            }
        } finally {
            socket.close()
            if (connected) onConnection(false)
        }
    }

    internal companion object {
        /** The one message this client sends on a socket; the service replies `pong`. */
        const val KEEPALIVE = "{\"event\":\"ping\"}"
    }
}
