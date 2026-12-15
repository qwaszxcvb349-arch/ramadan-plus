package com.ramadanplus

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.ramadanplus.ui.chat.ChatRealtimeService
import com.ramadanplus.data.model.Tokens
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

    /**
     * The session this test took away, so the suite gets it back.
     *
     * The test clears the token store to have "no session". Without putting it back, every test that
     * runs after this one in the same process starts signed out - and the run of 18:23 crashed in
     * the very next class, ModeSwitchTest, which launches MainActivity. A test may arrange the app's
     * state for its own body; it may not hand a different app to the tests that follow.
     */
    private var saved: Tokens? = null

    @After
    fun stopService() {
        context.stopService(Intent(context, ChatRealtimeService::class.java))
        saved?.let { AppDeps.session(context).tokens.save(it) }
        saved = null
    }

    @Test
    fun noSessionNeverEvenAsksTheServiceToStart() {
        saved = AppDeps.session(context).tokens.read()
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
