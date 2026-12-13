package com.ramadanplus.data.calls

import com.ramadanplus.data.net.ChatSocket
import com.ramadanplus.data.net.WebSocketChatSocket
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.concurrent.thread

/** Whether the calls socket is up, so a screen can say "لايف" or stay quiet. */
enum class CallLinkState { Closed, Open }

/**
 * The calls realtime channel: `GET /v1/ws?token=…` for the events, `GET /v1/relay/ws?token=…` for the
 * relay's own control frames.
 *
 * One instance per process. Two sockets per instance, each with its own [CallSocketLoop], so a relay
 * route that is down or slow cannot take the ringing channel with it - which is the failure that
 * matters, because a call that does not ring is worse than a call whose audio path is degraded.
 *
 * What this class does not do, said plainly because a patch note is worth less than the code:
 * - it carries **no audio and no video**. [ChatSocket] is a text socket, and the relay route's media
 *   frames are binary. So the signalling half of a call is here and the media half is not, and no
 *   screen may claim otherwise.
 * - it does not decide what an event means. Every frame is parsed into a [CallSocketEvent] and
 *   handed on; the view model decides, and the server is the only thing that decides a call's state.
 */
class CallRealtime(
    private val callUrl: () -> String?,
    private val relayUrl: () -> String? = { null },
    private val socketFactory: () -> ChatSocket = { WebSocketChatSocket() },
    private val threadFactory: (String, () -> Unit) -> Thread = { name, body ->
        thread(name = name, isDaemon = true, block = body)
    },
    private val backoffMillis: (Int) -> Long = { attempt -> CallBackoff.withJitter(attempt) },
    private val sleep: (Long) -> Unit = { millis -> Thread.sleep(millis) },
) {

    private val _events = MutableSharedFlow<CallSocketEvent>(
        replay = 0,
        extraBufferCapacity = 64,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    /** Every call event the socket delivered, in arrival order. */
    val events: SharedFlow<CallSocketEvent> = _events.asSharedFlow()

    private val _link = MutableStateFlow(CallLinkState.Closed)

    /** The ringing channel's state. The relay's is deliberately not folded in: it is not the ring. */
    val link: StateFlow<CallLinkState> = _link.asStateFlow()

    @Volatile
    private var callLoop: CallSocketLoop? = null

    @Volatile
    private var relayLoop: CallSocketLoop? = null

    @Volatile
    private var running = false

    /** True once the ringing loop has returned (no session, or the attempts ran out). */
    @Volatile
    private var callsExited = false

    val isRunning: Boolean get() = running

    /**
     * Starts the loops, or starts them again if they had already returned.
     *
     * This is the resume path: an app that comes back from the background, a phone that regained a
     * network, or a sign-in after a cold start all call this, and it is a no-op when the socket is
     * already up. [start] alone would not do, because a loop that returned leaves `running` true
     * and would be skipped for ever.
     */
    fun ensureRunning() {
        if (running && !callsExited) return
        stop()
        start()
    }

    /**
     * Starts both loops once. A second call is a no-op, so two entry points cannot race a second
     * socket into existence and double every event.
     */
    fun start() {
        if (running) return
        synchronized(this) {
            if (running) return
            running = true
            val calls = CallSocketLoop(
                socket = socketFactory(),
                url = callUrl,
                onFrame = { text ->
                    val event = CallFrames.parse(text)
                    if (event == null) {
                        _dropped.incrementAndGet()
                    } else {
                        _events.tryEmit(event)
                    }
                },
                onConnection = { open -> _link.value = if (open) CallLinkState.Open else CallLinkState.Closed },
                backoffMillis = backoffMillis,
                sleep = sleep,
            )
            callLoop = calls
            callsExited = false
            threadFactory("calls-realtime") {
                calls.run()
                callsExited = true
            }

            // Only start the relay loop when there is a relay URL to open. The loop asks the
            // provider on every attempt, so a relay that appears later still gets picked up by a
            // restart; there is no point spinning a thread that can only exit.
            if (relayUrl() != null) {
                val relay = CallSocketLoop(
                    socket = socketFactory(),
                    url = relayUrl,
                    onFrame = { _relayFrames.incrementAndGet() },
                    backoffMillis = backoffMillis,
                    sleep = sleep,
                )
                relayLoop = relay
                threadFactory("calls-relay") { relay.run() }
            }
        }
    }

    fun stop() {
        synchronized(this) {
            running = false
            callLoop?.stop()
            relayLoop?.stop()
            callLoop = null
            relayLoop = null
            _link.value = CallLinkState.Closed
        }
    }

    /** Frames the parser could not read. A number, not a log line: it exists for a diagnostic screen. */
    private val _dropped = java.util.concurrent.atomic.AtomicInteger(0)
    val droppedFrames: Int get() = _dropped.get()

    private val _relayFrames = java.util.concurrent.atomic.AtomicInteger(0)

    /** Text frames seen on the relay socket. Binary media frames are not carried; see the class doc. */
    val relayFrames: Int get() = _relayFrames.get()

    /** The loop objects, for a test that needs to inspect connects or force a stop. */
    internal fun loops(): Pair<CallSocketLoop?, CallSocketLoop?> = callLoop to relayLoop
}
