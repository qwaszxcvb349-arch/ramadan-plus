package com.ramadanplus

import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.ramadanplus.data.model.Tokens
import com.ramadanplus.ui.chat.ChatRealtimeService
import com.ramadanplus.ui.nav.AppDeps
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The chat service starts for a session and not without one.
 *
 * This is the other half of the launch-crash fix of 15 December: the service no longer starts blindly
 * from onCreate, so the thing that must be proved on a device is that a person with a session still
 * gets it. A fix that trades a launch crash for a dead chat is not a fix, and only a device can show
 * the foreground notification actually being posted.
 *
 * The tokens written here are the app's own shape but not a real session: the service posts its
 * notification before it opens any socket, so what this asserts - that a session makes the service
 * come up - does not depend on the server answering.
 */
@RunWith(AndroidJUnit4::class)
class ChatRealtimeServiceStartTest {

    // An activity, because a foreground service may only be started from the foreground on the
    // Android versions this app runs on. The run of 15 December died inside the version of this test
    // that started and stopped the service with no screen up, which Android treats as a violation.
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @After
    fun stopService() {
        context.stopService(Intent(context, ChatRealtimeService::class.java))
    }

    private fun posted(): Boolean = NotificationManagerCompat.from(context)
        .activeNotifications
        .any { it.notification.channelId == "chat_connection" }

    @Test
    fun noSessionNeverEvenAsksTheServiceToStart() {
        AppDeps.session(context).tokens.clear()
        ChatRealtimeService.resetStartCounterForTest()

        ChatRealtimeService.startIfSignedIn(context)

        // The gate itself, not the system's reaction to it: with no session the service is never
        // asked to start, so a guest with no account cannot leave a foreground service behind.
        assertEquals(0, ChatRealtimeService.startsRequested)
        assertTrue("no session must mean no chat notification", !posted())
    }

    @Test
    fun aSessionStartsTheServiceAndItPostsItsOwnNotification() {
        context.stopService(Intent(context, ChatRealtimeService::class.java))
        AppDeps.session(context).tokens.save(
            Tokens(
                accessToken = "test-access",
                accessExpiresAt = "2030-01-01T00:00:00Z",
                refreshToken = "test-refresh",
                refreshExpiresAt = "2030-01-01T00:00:00Z",
                accountKind = "guest",
            ),
        )
        ChatRealtimeService.resetStartCounterForTest()

        ChatRealtimeService.startIfSignedIn(context)

        assertEquals("a session must ask the service to start", 1, ChatRealtimeService.startsRequested)
        assertTrue(
            "a session must still get the chat service, or the launch fix would leave chat dead",
            waitFor(20_000) { posted() },
        )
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
