package com.ramadanplus.ui.calls

import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The gateway's shape, held still.
 *
 * Two jobs:
 *
 * 1. A build with no calls client must refuse every route the same way, in one sentence. That is the
 *    promise the whole slice rests on - no screen may show a connected call on this build - so it is
 *    asserted route by route rather than trusted.
 * 2. The call site that builds the view model is compiled here against the real signature. The
 *    statuses slice lost a CI round to a trailing lambda binding to the last parameter of a factory
 *    with several lambdas; `factory` here takes three as well, so the shapes are spelled out with
 *    names in this test, where a wrong one is a compile error and not a runtime surprise.
 */
class CallsGatewayContractTest {

    private fun refusal(result: DataResult<*>): DataError? = (result as? DataResult.Failure)?.error

    @Test
    fun a_build_with_no_calls_client_refuses_every_route_the_same_way() {
        val gateway: CallsGateway = NotConnectedCalls
        val routes: List<Pair<String, suspend () -> DataResult<*>>> = listOf(
            "start" to { gateway.start("conv-1", false) },
            "answer" to { gateway.answer("call-1") },
            "decline" to { gateway.decline("call-1") },
            "end" to { gateway.end("call-1") },
            "call" to { gateway.call("call-1") },
            "history" to { gateway.history(50, null) },
            "signal" to { gateway.signal("call-1", "offer", "{}") },
            "relay" to { gateway.relay("call-1", "media_failed", 1_000L) },
        )
        routes.forEach { (name, route) ->
            val error = runBlocking { refusal(route()) }
            assertTrue("$name did not refuse with NotConfigured: $error", error is DataError.NotConfigured)
        }
    }

    @Test
    fun a_refusal_names_the_route_it_could_not_reach() {
        // The sentence the screens show is one thing; this is the diagnostic behind it, and it must
        // name the route so a log says which piece is missing rather than "calls do not work".
        val error = runBlocking { refusal(NotConnectedCalls.start("conv-1", true)) }
        assertTrue(error is DataError.NotConfigured)
        assertEquals("POST /calls", (error as DataError.NotConfigured).operation)
    }

    @Test
    fun the_view_model_factory_takes_its_three_lambdas_by_name() {
        // The shape CI cares about: a gateway, a conversation resolver and a user-id provider, each
        // named. Compiling this line is the assertion.
        val factory = CallsViewModel.factory(
            gateway = NotConnectedCalls,
            conversationFor = { userId: String -> DataResult.Failure(DataError.NotFound(userId)) },
            myUserIdProvider = { "user-1" },
        )
        // And it builds the view model, which is the only thing a factory is for.
        assertEquals(CallsViewModel::class.java, factory.create(CallsViewModel::class.java).javaClass)
    }

    @Test
    fun the_factory_defaults_are_refusals_not_silence() {
        // A screen that builds the view model with only a gateway must still not invent a call.
        val factory = CallsViewModel.factory(gateway = NotConnectedCalls)
        val model = factory.create(CallsViewModel::class.java)
        assertEquals(CallsViewModel::class.java, model.javaClass)
        // Nothing was rung, so there is no call on screen and no clock running.
        assertEquals(null, model.state.value.active)
        assertEquals(0L, model.state.value.elapsedSeconds)
    }

    @Test
    fun a_fake_gateway_satisfies_the_interface_without_touching_the_network() {
        val fake = RecordingGateway()
        val answer = runBlocking { fake.start("conv-1", false) }
        assertTrue(answer is DataResult.Failure)
        assertEquals(1, fake.starts)
    }

    /** A gateway that records what it was asked, for tests that need the interface filled in. */
    private class RecordingGateway : CallsGateway {
        var starts = 0

        override fun events(): Flow<CallEvent> = emptyFlow()

        override suspend fun start(conversationId: String, video: Boolean): DataResult<CallInfo> {
            starts += 1
            return DataResult.Failure(DataError.NotConfigured("POST /calls"))
        }

        override suspend fun answer(callId: String): DataResult<CallInfo> =
            DataResult.Failure(DataError.NotConfigured("POST /calls/{id}/answer"))

        override suspend fun signal(callId: String, type: String, payload: String): DataResult<Unit> =
            DataResult.Failure(DataError.NotConfigured("POST /calls/{id}/signal"))

        override suspend fun decline(callId: String): DataResult<CallInfo> =
            DataResult.Failure(DataError.NotConfigured("POST /calls/{id}/decline"))

        override suspend fun end(callId: String): DataResult<CallInfo> =
            DataResult.Failure(DataError.NotConfigured("POST /calls/{id}/end"))

        override suspend fun relay(callId: String, reason: String, waitedMs: Long): DataResult<RelayReceipt> =
            DataResult.Failure(DataError.NotConfigured("POST /calls/{id}/relay"))

        override suspend fun call(callId: String): DataResult<CallInfo> =
            DataResult.Failure(DataError.NotConfigured("GET /calls/{id}"))

        override suspend fun history(limit: Int, cursor: String?): DataResult<CallPage> =
            DataResult.Failure(DataError.NotConfigured("GET /calls"))
    }
}
