package com.ramadanplus

import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.ramadanplus.data.model.Tokens
import com.ramadanplus.ui.chat.ChatRealtimeService
import com.ramadanplus.ui.nav.AppDeps
import org.junit.After
import org.junit.Assert.assertTrue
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

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @After
    fun stopService() {
        context.stopService(Intent(context, ChatRealtimeService::class.java))
    }

    private fun posted(): Boolean = NotificationManagerCompat.from(context)
        .activeNotifications
        .any { it.notification.channelId == "chat_connection" }

    @Test
    fun aSessionStartsTheServiceAndNoSessionDoesNot() {
        // First the negative: with no session nothing is started, which is what a guest with no
        // account looks like. The service may already be running from an earlier test's app launch,
        // so it is stopped and waited out first: the 11:30 run asserted on a notification another
        // test had posted and failed the app for something it had not done.
        context.stopService(Intent(context, ChatRealtimeService::class.java))
        assertTrue(
            "the chat service must be gone before the negative half is measured",
            waitFor(15_000) { !posted() },
        )
        AppDeps.session(context).tokens.clear()
        ChatRealtimeService.startIfSignedIn(context)
        assertTrue(
            "no session must mean no chat service: a foreground service with no job is what killed " +
                "the app at launch on 15 December",
            !posted(),
        )

        // Then the positive: the same call with a session posts the service's own notification.
        AppDeps.session(context).tokens.save(
            Tokens(
                accessToken = "test-access",
                accessExpiresAt = "2030-01-01T00:00:00Z",
                refreshToken = "test-refresh",
                refreshExpiresAt = "2030-01-01T00:00:00Z",
                accountKind = "guest",
            ),
        )
        ChatRealtimeService.startIfSignedIn(context)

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
