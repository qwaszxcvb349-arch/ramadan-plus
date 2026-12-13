package com.ramadanplus.data.calls

import com.ramadanplus.data.net.ChatSocket

/**
 * One socket, connected and kept connected, for as long as the process wants it.
 *
 * The loop is deliberately dumb, the same way the chat's is: it opens the socket, sends the
 * keep-alive, hands every text frame to [onFrame], and reconnects when the socket goes away. It
 * decides nothing about what a frame means and writes nothing to disk. A reconnect is not a
 * recovery by itself - events sent while the socket was down are gone - so [onConnection] tells the
 * caller when the link came back, and the caller re-reads what it needs over REST.
 *
 * Two things it does that a bare `while (true)` would not:
 * - it asks [url] every attempt, so a sign-out or a token refresh is picked up instead of pinning a
 *   dead token for the life of the process;
 * - it stops retrying after [CallBackoff.MAX_ATTEMPTS_BEFORE_GIVING_UP], so a permanently broken
 *   configuration does not keep a radio awake for ever.
 */
class CallSocketLoop(
    private val socket: ChatSocket,
    private val url: () -> String?,
    private val onFrame: (String) -> Unit,
    private val onConnection: (Boolean) -> Unit = {},
    private val onDrop: (String) -> Unit = {},
    private val keepAlive: String = KEEPALIVE,
    private val keepAliveMillis: Long = 25_000L,
    private val backoffMillis: (Int) -> Long = { attempt -> CallBackoff.withJitter(attempt) },
    private val sleep: (Long) -> Unit = { millis -> Thread.sleep(millis) },
    private val nowMillis: () -> Long = { System.currentTimeMillis() },
) {

    @Volatile
    private var stopped = false

    /** Successful connections so far, so a test can see that a reconnect happened. */
    @Volatile
    var connects: Int = 0
        private set

    /** Frames handed to [onFrame] that no one could use. */
    @Volatile
    var dropped: Int = 0
        private set

    fun stop() {
        stopped = true
        socket.close()
    }

    /** Runs until [stop], or until the attempts run out. Blocking by design: the caller owns it. */
    fun run() {
        var attempt = 0
        var connected = false
        var lastKeepAlive = 0L
        try {
            while (!stopped) {
                val target = url()
                if (target == null) return
                if (socket.open(target)) {
                    attempt = 0
                    connects += 1
                    connected = true
                    lastKeepAlive = nowMillis()
                    onConnection(true)
                    keepAliveIfDue(lastKeepAlive)
                    while (!stopped) {
                        val text = socket.receive() ?: break
                        if (text.isBlank()) continue
                        runCatching { onFrame(text) }
                            .onFailure { dropped += 1 }
                        // A socket that carries no traffic for a while still needs to prove it is
                        // alive: the keep-alive is the cheapest proof, and the read timeout behind
                        // it is what eventually turns a dead link into a reconnect.
                        val now = nowMillis()
                        if (now - lastKeepAlive >= keepAliveMillis) {
                            lastKeepAlive = now
                            keepAliveIfDue(now)
                        }
                    }
                    if (connected) {
                        connected = false
                        onConnection(false)
                    }
                } else {
                    attempt += 1
                    if (!CallBackoff.shouldRetry(attempt, hasSession = true, stopping = stopped)) {
                        onDrop("gave up after $attempt attempts")
                        return
                    }
                }
                if (stopped) break
                sleep(backoffMillis(attempt))
            }
        } finally {
            socket.close()
            if (connected) onConnection(false)
        }
    }

    private fun keepAliveIfDue(now: Long) {
        // A failure here is the socket's own business: `receive()` returns null next and the loop
        // reconnects. Counting it as a dropped frame would blame the frame.
        socket.send(keepAlive)
    }

    internal companion object {
        /** The keep-alive the chat socket already proves the service answers. */
        const val KEEPALIVE = "{\"event\":\"ping\"}"
    }
}
