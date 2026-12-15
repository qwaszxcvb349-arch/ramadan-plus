package com.ramadanplus

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.ramadanplus.ui.chat.ChatRealtimeService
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
 *
 * The "no session" is arranged through the service's own seam and not by clearing the app's token
 * store. Clearing it left the process signed out for every test after this one, and the run of 20:56
 * hung in ModeSwitchTest - the very class that then passed on its own in seventeen seconds. A test
 * may arrange its own inputs; it may not hand a different app to the tests that follow.
 */
@RunWith(AndroidJUnit4::class)
class ChatRealtimeServiceStartTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @After
    fun restore() {
        ChatRealtimeService.sessionReaderForTest = null
    }

    @Test
    fun noSessionNeverEvenAsksTheServiceToStart() {
        ChatRealtimeService.resetStartCounterForTest()
        ChatRealtimeService.sessionReaderForTest = { null }

        ChatRealtimeService.startIfSignedIn(context)

        // The gate itself, not the system's reaction to it: with no session the service is never
        // asked to start, so a guest with no account cannot leave a foreground service behind.
        assertEquals(0, ChatRealtimeService.startsRequested)
    }
}
