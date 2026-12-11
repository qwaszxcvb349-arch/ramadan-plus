package com.ramadanplus.core.selfheal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * The gauntlet, in the order ARTEMIS enforced it: unknown name, then permission, then confirmation,
 * then the handler. A test for each gate, because the value of the gate is that nothing can go
 * around it.
 */
class ExecutorTest {

    private fun registry(): HealActionRegistry = HealActionRegistry()

    @Test
    fun `an unregistered action fails before anything runs`() {
        val executor = HealExecutor(registry())
        try {
            executor.execute(HealAction("nothing.here"), HealPermissions.of(HealScope.ADMIN))
            fail("expected ActionNotFound")
        } catch (expected: HealError.ActionNotFound) {
            assertEquals("action_not_found", expected.code)
        }
    }

    @Test
    fun `a readonly caller cannot run an action that writes`() {
        var ran = 0
        val registry = registry().register(
            HealActionSpec("cache.clear", "clears", HealScope.USER) { ran++; "cleared" },
        )
        val action = HealAction("cache.clear")
        try {
            HealExecutor(registry).execute(action, HealPermissions.of(HealScope.READONLY))
            fail("expected PermissionDenied")
        } catch (expected: HealError.PermissionDenied) {
            assertEquals("permission_denied", expected.code)
        }
        assertEquals(0, ran)
        assertEquals(ActionStatus.PENDING, action.status)
    }

    @Test
    fun `a sensitive action is blocked until that run is confirmed`() {
        var ran = 0
        val registry = registry().register(
            HealActionSpec("notify.repost", "posts a notification", HealScope.USER, confirmation = true) {
                ran++; "posted"
            },
        )
        val executor = HealExecutor(registry)
        val blocked = HealAction("notify.repost")
        try {
            executor.execute(blocked, HealPermissions.of(HealScope.ADMIN))
            fail("expected ConfirmationRequired")
        } catch (expected: HealError.ConfirmationRequired) {
            assertEquals("confirmation_required", expected.code)
        }
        assertEquals(ActionStatus.BLOCKED, blocked.status)
        assertEquals(0, ran)

        val confirmed = HealAction("notify.repost")
        executor.execute(confirmed, HealPermissions.of(HealScope.ADMIN), confirmed = true)
        assertEquals(ActionStatus.DONE, confirmed.status)
        assertEquals(1, ran)
    }

    @Test
    fun `a transient failure is retried once and the retry is recorded as a fix`() {
        var attempts = 0
        val registry = registry().register(
            HealActionSpec("net.flush", "flushes", HealScope.USER) {
                attempts++
                if (attempts == 1) throw java.io.IOException("connection reset by peer")
                "flushed on attempt $attempts"
            },
        )
        val monitor = HealMonitor()
        val action = HealAction("net.flush")
        HealExecutor(registry, monitor = monitor).execute(action, HealPermissions.of(HealScope.USER))

        assertEquals(ActionStatus.DONE, action.status)
        assertEquals(2, attempts)
        assertEquals(1, monitor.fixCount())
        assertEquals(0, monitor.errorCount())
    }

    @Test
    fun `a failure that is not transient is not retried and is recorded as an error`() {
        var attempts = 0
        val registry = registry().register(
            HealActionSpec("cache.clear", "clears", HealScope.USER) {
                attempts++
                throw IllegalStateException("the cache directory is not writable")
            },
        )
        val monitor = HealMonitor()
        val action = HealAction("cache.clear")
        HealExecutor(registry, monitor = monitor).execute(action, HealPermissions.of(HealScope.USER))

        assertEquals(ActionStatus.FAILED, action.status)
        assertEquals(1, attempts)
        assertEquals(0, monitor.fixCount())
        assertEquals(1, monitor.errorCount())
        assertTrue(action.error!!.contains("IllegalStateException"))
    }

    @Test
    fun `a replay-safe action is not retried when the failure survives the retry`() {
        var attempts = 0
        val registry = registry().register(
            HealActionSpec("net.flush", "flushes", HealScope.USER) {
                attempts++
                throw java.io.IOException("timeout talking to the server")
            },
        )
        val monitor = HealMonitor()
        val action = HealAction("net.flush")
        HealExecutor(registry, monitor = monitor).execute(action, HealPermissions.of(HealScope.USER))

        assertEquals(2, attempts)
        assertEquals(ActionStatus.FAILED, action.status)
        assertEquals(0, monitor.fixCount())
        assertEquals(1, monitor.errorCount())
    }

    @Test
    fun `an action that is not replayable is never retried`() {
        var attempts = 0
        val registry = registry().register(
            HealActionSpec("report.send", "sends", HealScope.USER, replayable = false) {
                attempts++
                throw java.io.IOException("timeout")
            },
        )
        val action = HealAction("report.send")
        HealExecutor(registry).execute(action, HealPermissions.of(HealScope.USER))
        assertEquals(1, attempts)
    }

    @Test
    fun `the trace keeps a start and an end for every action`() {
        val registry = registry().register(
            HealActionSpec("cache.readable", "reads", HealScope.READONLY) { "cache readable" },
        )
        val tracer = Tracer()
        val traceId = tracer.start("test")
        HealExecutor(registry, tracer).execute(HealAction("cache.readable"), HealPermissions.of(HealScope.READONLY), traceId)
        tracer.end(traceId, "done")

        val types = tracer.events(traceId).map { it.type }
        assertEquals(listOf("trace_start", "action_start", "action_end", "trace_end"), types)
        assertNull(tracer.events(traceId)[2].data["error"]?.takeIf { it.isNotEmpty() })
    }
}
