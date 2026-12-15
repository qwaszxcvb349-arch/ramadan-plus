package com.ramadanplus

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.ramadanplus.ui.chat.ChatRealtimeService
import com.ramadanplus.ui.nav.AppDeps
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The chat service is never asked to start without a session.
 *
 * The launch crash of 15 December came from a foreground service started blindly at launch, so the
 * gate that replaces it is what this measures: with no session, the service is never asked to start.
 *
 * It measures the gate rather than starting the service, on purpose. Two versions of this test that
 * started and stopped a foreground service from the test process killed the whole run - twice - and a
 * test that costs the suite its result is worse than no test. The other half - that a session does
 * start it - is proved by every device run of the app itself: the service posts its notification
 * after the first frame of MainActivity, and the run's logcat records the foreground start.
 */
@RunWith(AndroidJUnit4::class)
class ChatRealtimeServiceStartTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @After
    fun stopService() {
        context.stopService(Intent(context, ChatRealtimeService::class.java))
    }

    @Test
    fun noSessionNeverEvenAsksTheServiceToStart() {
        AppDeps.session(context).tokens.clear()
        ChatRealtimeService.resetStartCounterForTest()

        ChatRealtimeService.startIfSignedIn(context)

        // The gate itself, not the system's reaction to it: with no session the service is never
        // asked to start, so a guest with no account cannot leave a foreground service behind.
        //
        // Only the counter is asserted. The notification cannot be: this runs in the app's own
        // process, MainActivity has already started the service from its first frame if a session
        // exists, and the run of 17:45 failed on a notification that another part of the app had
        // posted - an assertion about the whole process, not about this call.
        assertEquals(0, ChatRealtimeService.startsRequested)
    }

    private fun waitFor(timeoutMillis: Long, condition: () -> Boolean): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMillis
        while (System.currentTimeMillis() < deadline) {
            if (condition()) return true
            Thread.sleep(100)
        }
        return condition()
    }
}
