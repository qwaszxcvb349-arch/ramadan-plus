package com.ramadanplus.ui.calls

import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.CallPageRecord
import com.ramadanplus.data.api.CallRecord
import com.ramadanplus.data.api.CallsApi
import com.ramadanplus.data.api.RelayRecord
import com.ramadanplus.data.calls.CallSocketEvent
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The seam between the wire and the screens: a record becomes a row, a socket frame becomes an event.
 *
 * This is the piece that decides whether a ring reaches the UI, so it is tested where it can be: the
 * mapping is pure, and a fake [CallsApi] stands in for the network.
 */
class CallsWireTest {

    private fun record(
        id: String = "call-1",
        state: String = "ringing",
        direction: String = "incoming",
        peerName: String = "سارة",
    ) = CallRecord(
        id = id,
        conversationId = "conv-1",
        kind = "audio",
        state = state,
        direction = direction,
        peerUserId = "user-2",
        peerName = peerName,
        startedAt = "2026-12-13T18:40:00.000Z",
        answeredAt = null,
        endedAt = null,
        endedBy = null,
        endReason = null,
        durationSeconds = 0L,
        ringSeconds = 3L,
    )

    private class FakeSocket : com.ramadanplus.data.net.ChatSocket {
        override fun open(url: String, headers: Map<String, String>): Boolean = false
        override fun send(text: String): Boolean = false
        override fun receive(): String? = null
        override fun close() {}
    }

    private class FakeCallsApi(private val page: CallPageRecord) : CallsApi {
        override suspend fun history(limit: Int, cursor: String?): DataResult<CallPageRecord> =
            DataResult.Success(page)

        override suspend fun call(callId: String): DataResult<CallRecord> =
            DataResult.Failure(DataError.NotFound(callId))
    }

    @Test
    fun the_history_becomes_rows_with_the_servers_own_fields() {
        val api = FakeCallsApi(CallPageRecord(listOf(record(), record(id = "call-2", state = "missed")), null))
        val gateway = HttpCallsGateway(api)
        val page = runBlocking { gateway.history(50, null) }
        val items = (page as DataResult.Success).value.items
        assertEquals(2, items.size)
        assertEquals("سارة", items[0].peerName)
        assertEquals("conv-1", items[0].conversationId)
        assertEquals(CallDirection.Incoming, items[0].directionWord)
        assertEquals(CallDirection.Missed, items[1].directionWord)
        assertEquals(3L, items[0].ringSeconds)
    }

    @Test
    fun a_ring_frame_becomes_the_event_the_screen_waits_for() {
        val event = CallSocketEvent.Ringing(record()).toCallEvent()
        assertTrue(event is CallEvent.Ringing)
        val call = (event as CallEvent.Ringing).call
        assertEquals("call-1", call.id)
        assertEquals("سارة", call.peerName)
        assertTrue(call.isRinging)
        assertEquals("incoming", call.direction)
    }

    @Test
    fun every_call_event_maps_and_an_unknown_one_is_dropped() {
        val call = record()
        assertTrue(CallSocketEvent.Answered(call).toCallEvent() is CallEvent.Answered)
        assertTrue(CallSocketEvent.Declined(call).toCallEvent() is CallEvent.Declined)
        assertTrue(CallSocketEvent.Ended(call).toCallEvent() is CallEvent.Ended)
        assertTrue(CallSocketEvent.Missed(call).toCallEvent() is CallEvent.Missed)
        // A screen draws none of the unknown events, so they are not turned into noise.
        assertNull(CallSocketEvent.Unknown("call.hold").toCallEvent())
    }

    @Test
    fun a_signal_keeps_its_payload_for_the_peer_to_read() {
        val event = CallSocketEvent.Signalled(
            callId = "call-1",
            conversationId = "conv-1",
            from = "user-2",
            type = "offer",
            payload = "{\"sdp\":\"v=0\"}",
        ).toCallEvent()
        val signal = event as CallEvent.Signalled
        assertEquals("call-1", signal.callId)
        assertEquals("offer", signal.type)
        assertTrue(signal.payload.contains("sdp"))
    }

    @Test
    fun a_relay_frame_becomes_the_receipt_the_screen_shows() {
        val event = CallSocketEvent.Relayed(
            callId = "call-1",
            receipt = RelayRecord(
                relayUsed = true,
                waitedMs = 1_200L,
                recordedAt = "2026-12-13T18:41:00Z",
                relayPath = "turn",
                note = "queued",
            ),
        ).toCallEvent()
        val relayed = event as CallEvent.Relayed
        assertEquals("call-1", relayed.callId)
        assertTrue(relayed.receipt.relayUsed)
        assertEquals(1_200L, relayed.receipt.waitedMs)
    }

    @Test
    fun a_gateway_with_no_socket_reports_no_link_and_resumes_nothing() {
        val gateway = HttpCallsGateway(FakeCallsApi(CallPageRecord(emptyList(), null)))
        // No flow at all: the screens treat that as "nothing to report", not as "down".
        assertNull(runBlocking { gateway.link().firstOrNull() })
        gateway.resume()
    }

    @Test
    fun a_real_socket_reports_its_state_and_starts_closed() {
        val realtime = com.ramadanplus.data.calls.CallRealtime(
            callUrl = { null },
            socketFactory = { FakeSocket() },
        )
        val gateway = HttpCallsGateway(FakeCallsApi(CallPageRecord(emptyList(), null)), realtime)
        val first = runBlocking { gateway.link().firstOrNull() }
        assertEquals(com.ramadanplus.data.calls.CallLinkState.Closed, first)
        // Resume with no session is a no-op that does not throw and does not invent a socket.
        gateway.resume()
    }

    @Test
    fun a_gateway_with_no_socket_emits_nothing_and_says_so_by_being_empty() {
        // The honest default: the HTTP half works, no ring can arrive.
        val gateway = HttpCallsGateway(FakeCallsApi(CallPageRecord(emptyList(), null)))
        val first = runBlocking { gateway.events().firstOrNull() }
        assertNull(first)
    }
}
