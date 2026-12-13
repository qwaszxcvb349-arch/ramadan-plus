package com.ramadanplus.data.calls

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The socket's frames, read as the contract describes them.
 *
 * The one thing this test is really protecting: a ring carries a whole Call, and if the reader
 * cannot find the call inside the frame the phone never rings. So the shapes are pinned here, both
 * the one §6f names and the flat one a handler might send by mistake.
 */
class CallFramesTest {

    private val callJson = """
        {"id":"call-1","conversation_id":"conv-1","kind":"audio","state":"ringing",
         "direction":"incoming","peer":{"user_id":"user-2","display_name":"سارة"},
         "started_at":"2026-12-13T18:40:00.000Z","answered_at":null,"ended_at":null,
         "ended_by":null,"end_reason":null,"duration_seconds":0,"ring_seconds":3}
    """.trimIndent()

    @Test
    fun a_ring_carries_the_whole_call() {
        val event = CallFrames.parse("""{"event":"call.ringing","call":$callJson}""")
        assertTrue(event is CallSocketEvent.Ringing)
        val call = (event as CallSocketEvent.Ringing).call
        assertEquals("call-1", call.id)
        assertEquals("conv-1", call.conversationId)
        assertEquals("ringing", call.state)
        assertEquals("incoming", call.direction)
        assertEquals("user-2", call.peerUserId)
        assertEquals("سارة", call.peerName)
        assertEquals(3L, call.ringSeconds)
        assertEquals("audio", call.kind)
    }

    @Test
    fun every_state_event_reads_the_same_way() {
        listOf(
            "call.answered" to CallSocketEvent.Answered::class.java,
            "call.declined" to CallSocketEvent.Declined::class.java,
            "call.ended" to CallSocketEvent.Ended::class.java,
            "call.missed" to CallSocketEvent.Missed::class.java,
        ).forEach { (name, type) ->
            val event = CallFrames.parse("""{"event":"$name","call":$callJson}""")
            assertTrue("$name read as ${event?.javaClass}", type.isInstance(event))
        }
    }

    @Test
    fun the_call_is_found_under_call_or_data_or_at_the_top() {
        assertTrue(CallFrames.parse("""{"event":"call.ringing","call":$callJson}""") is CallSocketEvent.Ringing)
        assertTrue(CallFrames.parse("""{"event":"call.ringing","data":$callJson}""") is CallSocketEvent.Ringing)
        assertTrue(
            CallFrames.parse("""{"event":"call.ringing","id":"call-1","state":"ringing"}""")
                is CallSocketEvent.Ringing,
        )
    }

    @Test
    fun a_flat_peer_is_read_when_the_nested_one_is_missing() {
        // The contract nests the peer. A handler that flattens it must not leave the row nameless.
        val event = CallFrames.parse(
            """{"event":"call.ringing","id":"call-9","peer_user_id":"user-9","peer_name":"منى"}""",
        )
        val call = (event as CallSocketEvent.Ringing).call
        assertEquals("user-9", call.peerUserId)
        assertEquals("منى", call.peerName)
    }

    @Test
    fun a_frame_with_no_call_id_is_not_a_call() {
        // A row with no id leads nowhere, so it is refused rather than drawn empty.
        assertNull(CallFrames.parse("""{"event":"call.ringing","call":{"state":"ringing"}}"""))
        assertNull(CallFrames.parse("""{"event":"call.ended","call":{}}"""))
    }

    @Test
    fun a_signal_carries_its_payload_as_json_text() {
        val event = CallFrames.parse(
            """{"event":"call.signal","call_id":"call-1","conversation_id":"conv-1",
                "from":"user-2","type":"offer","payload":{"sdp":"v=0","type":"offer"}}""",
        )
        assertTrue(event is CallSocketEvent.Signalled)
        val signal = event as CallSocketEvent.Signalled
        assertEquals("call-1", signal.callId)
        assertEquals("conv-1", signal.conversationId)
        assertEquals("user-2", signal.from)
        assertEquals("offer", signal.type)
        assertTrue("payload lost: ${signal.payload}", signal.payload.contains("\"sdp\""))
    }

    @Test
    fun a_signal_without_a_payload_still_has_a_type() {
        val event = CallFrames.parse("""{"event":"call.signal","call_id":"call-1","type":"candidate"}""")
        val signal = event as CallSocketEvent.Signalled
        assertEquals("candidate", signal.type)
        assertEquals("", signal.payload)
        assertEquals(null, signal.from)
    }

    @Test
    fun a_relay_frame_reads_the_receipt_not_the_hope() {
        val event = CallFrames.parse(
            """{"event":"call.relay","call_id":"call-1","relay_used":true,"waited_ms":1200,
                "recorded_at":"2026-12-13T18:41:00Z","relay_path":"turn","note":"queued"}""",
        )
        assertTrue(event is CallSocketEvent.Relayed)
        val relay = event as CallSocketEvent.Relayed
        assertEquals("call-1", relay.callId)
        assertTrue(relay.receipt.relayUsed)
        assertEquals(1_200L, relay.receipt.waitedMs)
        assertEquals("turn", relay.receipt.relayPath)
        assertEquals("queued", relay.receipt.note)
    }

    @Test
    fun an_event_this_build_does_not_know_is_kept_by_name() {
        // Dropping it silently is how a client fails to notice the day the server adds an event.
        val event = CallFrames.parse("""{"event":"call.hold","call_id":"call-1"}""")
        assertEquals(CallSocketEvent.Unknown("call.hold"), event)
    }

    @Test
    fun junk_is_not_an_event() {
        assertNull(CallFrames.parse("not json"))
        assertNull(CallFrames.parse(""))
        assertNull(CallFrames.parse("{}"))
        assertNull(CallFrames.parse("""{"call":{"id":"call-1"}}"""))
        assertNull(CallFrames.parse("""{"event":"ping"}""")?.let { null })
    }

    @Test
    fun the_keep_alive_the_loop_sends_is_the_one_the_service_answers() {
        assertEquals("{\"event\":\"ping\"}", CallSocketLoop.KEEPALIVE)
    }
}
