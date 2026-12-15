package com.ramadanplus.data.sync

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The behaviour Ahmed will test by turning his data off and on.
 *
 * Every case here starts offline, does something that needs the network, and then brings the
 * connection back - because that is the actual sequence, and a coordinator that only works when it
 * starts online would pass a test written the other way round and fail on his phone.
 *
 * The scope is [Dispatchers.Unconfined] on purpose: a state change runs the collector on the thread
 * that changed it, so these tests assert order rather than wait for a scheduler.
 */
class SyncCoordinatorTest {

    private class FakeConnectivity(online: Boolean) : Connectivity {
        val state = MutableStateFlow(online)
        override val isOnline = state
    }

    private class RecordingTask(
        override val name: String,
        private val succeed: Boolean = true,
        private val runs: MutableList<String>? = null,
    ) : SyncTask {
        var attempts = 0
            private set

        override suspend fun run(): Boolean {
            attempts++
            runs?.add(name)
            return succeed
        }
    }

    private fun coordinator(connectivity: Connectivity) =
        SyncCoordinator(connectivity, CoroutineScope(Dispatchers.Unconfined))

    @Test
    fun `work queued offline runs the moment the connection comes back`() = runBlocking {
        val connectivity = FakeConnectivity(online = false)
        val order = mutableListOf<String>()
        val sync = coordinator(connectivity)
        sync.start()

        sync.enqueue(RecordingTask("message-1", runs = order))
        sync.enqueue(RecordingTask("gift-1", runs = order))
        assertEquals("nothing runs while offline", emptyList<String>(), order)
        assertEquals(2, sync.pendingCount)

        connectivity.state.value = true

        assertEquals(listOf("message-1", "gift-1"), order)
        assertEquals("both are done and forgotten", 0, sync.pendingCount)
    }

    @Test
    fun `work that still fails stays queued for the next reconnect`() = runBlocking {
        val connectivity = FakeConnectivity(online = false)
        val sync = coordinator(connectivity)
        sync.start()

        val flaky = RecordingTask("points-reconcile", succeed = false)
        val good = RecordingTask("message-1")
        sync.enqueue(flaky)
        sync.enqueue(good)

        connectivity.state.value = true

        assertEquals("the failed one is retried, not lost", 1, flaky.attempts)
        assertEquals(listOf("points-reconcile"), sync.pendingNames)

        connectivity.state.value = false
        connectivity.state.value = true

        assertEquals("the second reconnect tries again", 2, flaky.attempts)
        assertTrue("and it is still queued while it keeps failing", sync.pendingNames.contains("points-reconcile"))
    }

    @Test
    fun `a task that throws is a failure, not a crash`() = runBlocking {
        val connectivity = FakeConnectivity(online = false)
        val sync = coordinator(connectivity)
        sync.start()

        sync.enqueue(object : SyncTask {
            override val name = "explodes"
            override suspend fun run(): Boolean = throw IllegalStateException("boom")
        })

        connectivity.state.value = true

        assertEquals(listOf("explodes"), sync.pendingNames)
    }

    @Test
    fun `stale reads refresh on every reconnect and are not queued`() = runBlocking {
        val connectivity = FakeConnectivity(online = false)
        val sync = coordinator(connectivity)
        sync.start()

        var chats = 0
        var gifts = 0
        sync.registerRefresh("chats") { chats++ }
        sync.registerRefresh("gifts") { gifts++ }
        assertEquals("nothing refreshes offline", 0, chats)

        connectivity.state.value = true
        assertEquals(1, chats)
        assertEquals(1, gifts)

        connectivity.state.value = false
        connectivity.state.value = true
        assertEquals("a read has no outcome to remember, so it runs again", 2, chats)
        assertEquals(2, gifts)
        assertEquals("a refresh is never 'pending'", 0, sync.pendingCount)
    }

    @Test
    fun `registering the same re-read twice replaces it instead of adding another`() = runBlocking {
        val connectivity = FakeConnectivity(online = false)
        val sync = SyncCoordinator(connectivity, CoroutineScope(Dispatchers.Unconfined))
        // Started, because it is the reconnect edge that runs the re-reads: without the watcher this
        // would assert that a callback nobody asked to run had not run, which is not the rule.
        sync.start()
        var first = 0
        var second = 0

        // A screen registers every time it opens: the name is what stops forty opens leaving forty
        // callbacks behind, and the newest one is the one that runs because it holds the newest state.
        sync.registerRefresh("chats") { first++ }
        sync.registerRefresh("chats") { second++ }
        connectivity.state.value = true

        assertEquals(1, sync.refreshCount)
        assertEquals(0, first)
        assertEquals(1, second)
    }

    @Test
    fun `a refresh that fails does not stop the ones after it`() = runBlocking {
        val connectivity = FakeConnectivity(online = false)
        val sync = coordinator(connectivity)
        sync.start()

        var reached = false
        sync.registerRefresh("broken") { throw IllegalStateException("server said no") }
        sync.registerRefresh("after") { reached = true }

        connectivity.state.value = true

        assertTrue("the second screen still refreshed", reached)
    }

    @Test
    fun `work added while online runs immediately instead of waiting for a reconnect`() = runBlocking {
        val connectivity = FakeConnectivity(online = true)
        val sync = coordinator(connectivity)
        sync.start()

        val task = RecordingTask("message-2")
        sync.enqueue(task)

        assertEquals(1, task.attempts)
        assertEquals(0, sync.pendingCount)
    }

    @Test
    fun `the same task is not queued twice`() = runBlocking {
        val connectivity = FakeConnectivity(online = false)
        val sync = coordinator(connectivity)
        sync.start()

        sync.enqueue(RecordingTask("message-1"))
        sync.enqueue(RecordingTask("message-1"))

        assertEquals(listOf("message-1"), sync.pendingNames)
    }

    @Test
    fun `going offline and back online once more does not lose a task that succeeded`() = runBlocking {
        val connectivity = FakeConnectivity(online = false)
        val sync = coordinator(connectivity)
        sync.start()

        val done = RecordingTask("message-1")
        sync.enqueue(done)
        connectivity.state.value = true
        assertEquals(1, done.attempts)

        connectivity.state.value = false
        connectivity.state.value = true

        assertEquals("a finished task is not re-sent", 1, done.attempts)
        assertFalse(sync.pendingNames.contains("message-1"))
    }
}
