package com.ramadanplus.data.sync

import kotlinx.coroutines.flow.StateFlow

/**
 * Whether the phone currently has a network the app can use.
 *
 * An interface rather than a ConnectivityManager call inside the screens, for one reason that
 * matters: the behaviour Ahmed asked for - the app catches up by itself the moment the connection
 * comes back - is only worth having if it can be tested without a device. A test supplies its own
 * [StateFlow] and flips it.
 */
interface Connectivity {
    val isOnline: StateFlow<Boolean>
}

/**
 * Something that has to talk to the server and may be waiting for a connection.
 *
 * [name] is for the log and for a test's assertion, never for a screen. [run] returns true when the
 * work is done and can be forgotten, false when it should stay queued for the next time the network
 * comes back. It may throw; a throw is treated as a failure, not as done.
 */
interface SyncTask {
    val name: String
    suspend fun run(): Boolean
}

/**
 * Data that has to be re-read when the connection returns.
 *
 * Separate from [SyncTask] because nothing is "pending": the app is not holding a write, it is
 * holding a stale copy. A refresh is always safe to run and is never queued by outcome.
 */
fun interface SyncRefresh {
    suspend fun refresh()
}
