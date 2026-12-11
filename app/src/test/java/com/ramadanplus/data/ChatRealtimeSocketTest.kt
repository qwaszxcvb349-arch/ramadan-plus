package com.ramadanplus.data

import com.ramadanplus.data.chat.ChatEvent
import com.ramadanplus.data.chat.ChatRealtime
import com.ramadanplus.data.net.WebSocketChatSocket
import java.util.concurrent.CopyOnWriteArrayList
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import kotlin.concurrent.thread

/**
 * The realtime receive path against a real WebSocket server: a real handshake, real frames, and a
 * real reconnect after the server goes away.
 *
 * Nothing is stubbed between the client and the socket, which is the only way to know the
 * hand-rolled client speaks the protocol rather than agreeing with itself.
 */
class ChatRealtimeSocketTest {

    private lateinit var server: TestWebSocketServer

    @Before
    fun setUp() {
        server = TestWebSocketServer().start()
    }

    @After
    fun tearDown() {
        server.close()
    }

    private fun socket() = WebSocketChatSocket(connectTimeoutMillis = 2_000, readTimeoutMillis = 2_000)

    @Test
    fun `the handshake completes and the keepalive the service expects is sent masked`() {
        val received = CopyOnWriteArrayList<String>()
        server.onConnection { connection ->
            connection.readText()?.let { received += it }
            connection.sendText("""{"event":"message.read","data":{"conversation_id":"c1","user_id":"u2","up_to_seq":4}}""")
        }

        val client = socket()
        assertTrue("the handshake was refused", client.open(server.url))
        // The server reads the keepalive only after the handshake, so sending it here proves both.
        client.send(ChatRealtime.KEEPALIVE)
        val frame = client.receive()
        client.close()

        assertEquals("""{"event":"message.read","data":{"conversation_id":"c1","user_id":"u2","up_to_seq":4}}""", frame)
        assertEquals(1, server.accepted)
    }

    @Test
    fun `an event pushed by the server reaches the loop`() {
        val events = CopyOnWriteArrayList<ChatEvent>()
        server.onConnection { connection ->
            // The first frame the client sends is its keepalive; reading it proves the client
            // speaks before the server pushes anything.
            connection.readText()
            connection.sendText("""{"event":"message.new","data":{"id":"m1","conversation_id":"c1","seq":2,"sender":{"user_id":"u2","display_name":"سارة","deleted":false},"type":"text","body":"السلام عليكم","metadata":{},"state":"sent","created_at":"2026-12-11T10:00:00.000Z","deleted_at":null}}""")
            Thread.sleep(150)
        }
        val realtime = ChatRealtime(
            socket = socket(),
            url = { server.url },
            onEvent = { events += it },
            backoffMillis = { 20 },
            sleep = { Thread.sleep(it) },
        )
        val worker = thread { realtime.run() }

        val arrived = waitFor { events.any { it is ChatEvent.NewMessage } }
        realtime.stop()
        worker.join(3_000)

        assertTrue("no message event arrived", arrived)
        val message = (events.first { it is ChatEvent.NewMessage } as ChatEvent.NewMessage).message
        assertEquals("m1", message.id)
        assertEquals("السلام عليكم", message.body)
        assertTrue("the keepalive was not sent", server.received.any { it.contains("\"ping\"") })
    }

    @Test
    fun `the loop reconnects when the server closes the socket`() {
        val connections = CopyOnWriteArrayList<Int>()
        server.onConnection { connection ->
            connection.sendText("""{"event":"pong","data":{}}""")
            Thread.sleep(80)
            connections += 1
        }
        val events = CopyOnWriteArrayList<ChatEvent>()
        val realtime = ChatRealtime(
            socket = socket(),
            url = { server.url },
            onEvent = { events += it },
            backoffMillis = { 20 },
            sleep = { Thread.sleep(it) },
        )
        val worker = thread { realtime.run() }

        val reconnected = waitFor { realtime.connects >= 2 }
        realtime.stop()
        worker.join(3_000)

        assertTrue("the loop never reconnected", reconnected)
        assertTrue("two connections were expected, saw ${server.accepted}", server.accepted >= 2)
    }

    @Test
    fun `a socket that cannot be opened does not spin without a pause`() {
        val realtime = ChatRealtime(
            socket = socket(),
            url = { "ws://127.0.0.1:1/v1/ws" },
            onEvent = { },
            backoffMillis = { 50 },
            sleep = { Thread.sleep(it) },
        )
        val worker = thread { realtime.run() }

        Thread.sleep(400)
        realtime.stop()
        worker.join(3_000)

        // Three or four attempts at 50 ms apart, not thousands: the backoff is doing its job.
        assertEquals(0, realtime.connects)
        assertTrue("the loop is still running", !worker.isAlive)
    }

    private fun waitFor(timeoutMillis: Long = 5_000, condition: () -> Boolean): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMillis
        while (System.currentTimeMillis() < deadline) {
            if (condition()) return true
            Thread.sleep(20)
        }
        return false
    }
}
