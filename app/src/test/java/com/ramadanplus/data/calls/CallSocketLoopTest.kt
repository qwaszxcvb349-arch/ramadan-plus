package com.ramadanplus.data.calls

import com.ramadanplus.data.net.ChatSocket
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The socket loop, on a fake socket.
 *
 * The frames here are real strings and the socket is an in-process one, so what is exercised is the
 * loop's own behaviour: what it sends on open, what it does with a frame nobody can read, that it
 * reconnects after a drop, and that it stops when there is no session to connect with.
 */
class CallSocketLoopTest {

    /** A socket that plays a script of frames and counts what was done to it. */
    private class ScriptedSocket(private val frames: MutableList<String?>) : ChatSocket {
        var opens = 0
        var closes = 0
        val sent = mutableListOf<String>()

        override fun open(url: String, headers: Map<String, String>): Boolean {
            opens += 1
            return true
        }

        override fun send(text: String): Boolean {
            sent += text
            return true
        }

        override fun receive(): String? = if (frames.isEmpty()) null else frames.removeAt(0)

        override fun close() {
            closes += 1
        }
    }

    @Test
    fun it_sends_the_keep_alive_on_open_and_hands_every_frame_on() {
        val socket = ScriptedSocket(mutableListOf("frame-a", "frame-b"))
        val seen = mutableListOf<String>()
        var target: String? = "ws://host/v1/ws"
        val loop = CallSocketLoop(
            socket = socket,
            url = { target.also { target = null } },
            onFrame = { seen += it },
            backoffMillis = { 0L },
            sleep = { },
        )
        loop.run()

        assertEquals(listOf("frame-a", "frame-b"), seen)
        assertEquals(CallSocketLoop.KEEPALIVE, socket.sent.first())
        assertEquals(1, loop.connects)
    }

    @Test
    fun a_frame_that_throws_does_not_take_the_loop_down() {
        val socket = ScriptedSocket(mutableListOf("bad", "good"))
        val seen = mutableListOf<String>()
        var target: String? = "ws://host/v1/ws"
        val loop = CallSocketLoop(
            socket = socket,
            url = { target.also { target = null } },
            onFrame = { text ->
                if (text == "bad") error("cannot read this")
                seen += text
            },
            backoffMillis = { 0L },
            sleep = { },
        )
        loop.run()

        // The bad frame is counted, not fatal: the next one is still delivered.
        assertEquals(listOf("good"), seen)
        assertEquals(1, loop.dropped)
    }

    @Test
    fun it_reconnects_after_a_drop_and_waits_the_backoff() {
        val socket = ScriptedSocket(mutableListOf("frame-a"))
        val seen = mutableListOf<String>()
        val sleeps = mutableListOf<Long>()
        var opens = 0

        val loop = CallSocketLoop(
            socket = socket,
            url = {
                opens += 1
                // Two connections, then no session: the loop must return rather than spin.
                if (opens <= 2) "ws://host/v1/ws" else null
            },
            onFrame = { seen += it },
            backoffMillis = { 100L },
            sleep = { millis -> sleeps += millis },
        )
        loop.run()

        // Both opens succeeded, so the loop connected twice: the second time after a drop.
        assertEquals(2, loop.connects)
        assertEquals(listOf("frame-a"), seen)
        // And it waited between the attempts instead of hammering the service.
        assertEquals(listOf(100L, 100L), sleeps)
    }

    @Test
    fun it_stops_before_opening_anything_when_there_is_no_session() {
        val socket = ScriptedSocket(mutableListOf("frame-a"))
        val loop = CallSocketLoop(
            socket = socket,
            url = { null },
            onFrame = { },
            backoffMillis = { 0L },
            sleep = { },
        )
        loop.run()

        assertEquals(0, socket.opens)
        assertEquals(0, loop.connects)
    }

    @Test
    fun stop_closes_the_socket() {
        val socket = ScriptedSocket(mutableListOf<String?>(null))
        val loop = CallSocketLoop(
            socket = socket,
            url = { "ws://host/v1/ws" },
            onFrame = { },
            backoffMillis = { 0L },
            sleep = { },
        )
        loop.stop()
        loop.run()
        assertTrue("the socket was never closed", socket.closes >= 1)
    }
}
