package com.ramadanplus

import android.app.Application
import com.ramadanplus.monitoring.ErrorLog

/**
 * Exists for one reason: the crash handler has to be in place before anything else runs.
 *
 * A crash on the first screen is the one worth having, and it is exactly the one a handler installed
 * from an activity would miss. Nothing else belongs here; playback, the backend and the session are
 * all built where they are used.
 */
class RamadanPlusApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        ErrorLog.install(this)
        // §25: the call channel is created at process start, before any call could arrive, so a
        // ringing push never falls back to the default channel.
        com.ramadanplus.notifications.CallNotificationChannel.ensure(this)
        // The polling channel, scheduled once. Enqueueing is idempotent (KEEP), so a process start
        // cannot stack a second chain of work.
        com.ramadanplus.notifications.PushPollScheduler.schedule(this)
        // And the address: a session that exists gets its push token handed to the server without
        // waiting for the next poll. Enqueueing is idempotent (REPLACE), so a start cannot stack them.
        com.ramadanplus.notifications.PushRegisterWorker.enqueue(this)
    }
}
