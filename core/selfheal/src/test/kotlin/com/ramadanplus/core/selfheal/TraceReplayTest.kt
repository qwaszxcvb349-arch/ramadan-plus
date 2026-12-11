package com.ramadanplus.core.selfheal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TraceReplayTest {

    @Test
    fun `replay keeps the replayable actions and reports the rest as skipped`() {
        val registry = HealActionRegistry()
            .register(HealActionSpec("cache.clear", "clears", HealScope.USER) { "cleared" })
            .register(HealActionSpec("notify.repost", "posts", HealScope.USER, confirmation = true, replayable = false) { "posted" })
        val tracer = Tracer()
        val executor = HealExecutor(registry, tracer)
        val traceId = tracer.start("test")
        executor.execute(HealAction("cache.clear"), HealPermissions.of(HealScope.USER), traceId)
        executor.execute(HealAction("notify.repost"), HealPermissions.of(HealScope.USER), traceId, confirmed = true)

        val replay = Replay.actionsOf(tracer.events(traceId), registry)
        assertEquals(listOf("cache.clear"), replay.actions.map { it.name })
        assertEquals(1, replay.skipped.size)
        assertTrue(replay.skipped[0].contains("not replayable"))
    }

    @Test
    fun `replay reports an action the registry no longer knows instead of dropping it`() {
        val tracer = Tracer()
        val traceId = tracer.start("test")
        tracer.record(traceId, "action_start", mapOf("name" to "removed.action", "param.channel" to "adhan"))

        val replay = Replay.actionsOf(tracer.events(traceId), HealActionRegistry())
        assertTrue(replay.actions.isEmpty())
        assertTrue(replay.skipped[0].contains("not registered"))
    }

    @Test
    fun `replay rebuilds the parameters an action was called with`() {
        val registry = HealActionRegistry()
            .register(HealActionSpec("notification.ensure-channel", "creates", HealScope.USER) { "ok" })
        val tracer = Tracer()
        val executor = HealExecutor(registry, tracer)
        val traceId = tracer.start("test")
        executor.execute(HealAction("notification.ensure-channel", mapOf("channel" to "adhan")), HealPermissions.of(HealScope.USER), traceId)

        val replay = Replay.actionsOf(tracer.events(traceId), registry)
        assertEquals(mapOf("channel" to "adhan"), replay.actions[0].params)
    }
}
