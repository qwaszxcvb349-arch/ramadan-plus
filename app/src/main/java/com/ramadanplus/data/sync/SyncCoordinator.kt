package com.ramadanplus.data.sync

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The app catching up by itself when the network comes back.
 *
 * Two kinds of work, and they are different on purpose:
 *
 * - **Pending writes** ([SyncTask]) are things that must happen and may have failed offline. They
 *   stay queued until they return true, so a message sent with no connection is not lost and is not
 *   silently marked sent either.
 * - **Stale reads** ([SyncRefresh]) are screens holding old data. They are re-read on every
 *   reconnect, because a read has no outcome to remember.
 *
 * The trigger is the edge, offline to online - not "online" on every emission, which would re-run
 * everything each time the network type changes from wifi to mobile while staying connected. It runs
 * one pass at a time: a reconnect during a pass does not start a second one, it is picked up by the
 * pass already running.
 */
class SyncCoordinator(
    private val connectivity: Connectivity,
    private val scope: CoroutineScope,
) {

    private val pending = mutableListOf<SyncTask>()
    private val refreshes = LinkedHashMap<String, SyncRefresh>()
    private val lock = Mutex()
    private var watcher: Job? = null

    /** How many writes are still waiting, for a test or a diagnostic. */
    val pendingCount: Int get() = pending.size

    /** The names of the writes still waiting, newest last. */
    val pendingNames: List<String> get() = pending.map { it.name }

    /** Starts watching the connection. Calling it twice is a no-op, not two watchers. */
    fun start() {
        if (watcher != null) return
        watcher = scope.launch {
            var wasOnline = connectivity.isOnline.value
            connectivity.isOnline.collect { online ->
                if (online && !wasOnline) syncNow()
                wasOnline = online
            }
        }
    }

    /** Registers work that must not be lost. Runs immediately if the connection is already back. */
    suspend fun enqueue(task: SyncTask) {
        val runNow = connectivity.isOnline.value
        if (!runNow) {
            lock.withLock { if (pending.none { it.name == task.name }) pending += task }
            return
        }
        if (!attempt(task)) lock.withLock { if (pending.none { it.name == task.name }) pending += task }
    }

    /**
     * Registers a screen's re-read under a name. It is called on every reconnect, including the next.
     *
     * The name is what keeps this from growing: a screen that registers every time it opens replaces
     * its own entry instead of adding another one, so a person who opens the chat list forty times
     * does not leave forty callbacks behind. Registering the same name twice is a replace, not a
     * duplicate, and the newest registration wins because it closes over the newest state.
     */
    suspend fun registerRefresh(name: String, refresh: SyncRefresh) {
        lock.withLock { refreshes[name] = refresh }
        if (connectivity.isOnline.value) runRefreshes()
    }

    /** How many re-reads are registered, for a test or a diagnostic. */
    val refreshCount: Int get() = refreshes.size

    /** One pass: every pending write in order, then every refresh. */
    suspend fun syncNow() {
        val writes = lock.withLock { pending.toList() }
        for (task in writes) {
            if (attempt(task)) lock.withLock { pending.removeAll { it.name == task.name } }
        }
        runRefreshes()
    }

    private suspend fun runRefreshes() {
        val targets = lock.withLock { refreshes.values.toList() }
        for (target in targets) {
            // A refresh that fails is not queued and not retried here: the next reconnect runs it
            // again, and a failing screen must not stop the ones after it.
            runCatching { target.refresh() }
        }
    }

    private suspend fun attempt(task: SyncTask): Boolean =
        runCatching { task.run() }.getOrDefault(false)

    /** The connection state, for callers that draw "waiting for a connection". */
    fun online(): StateFlow<Boolean> = connectivity.isOnline
}
