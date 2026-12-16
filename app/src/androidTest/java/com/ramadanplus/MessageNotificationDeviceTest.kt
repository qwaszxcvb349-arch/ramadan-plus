package com.ramadanplus

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.ramadanplus.data.chat.ChatEvent
import com.ramadanplus.data.model.Message
import com.ramadanplus.notifications.AndroidNotificationPrefs
import com.ramadanplus.notifications.NotificationKind
import com.ramadanplus.notifications.NotificationSettingsStore
import com.ramadanplus.ui.chat.MessageNotifier
import org.junit.After
import org.junit.Before
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A message notification on the device it has to appear on.
 *
 * The chat rows rest on a poster that honours the «الرسائل» switch and the system permission, and
 * until now that was asserted in the JVM: no run had ever seen Android draw one. This posts through
 * the real poster and reads the notification the system actually holds, so the title and the line
 * come from the notification itself and not from the model that fed it.
 *
 * Two of the three rules are here because each one is a way to be silently wrong: a switch that
 * does not stop the buzz, and a conversation on screen that buzzes anyway.
 */
@RunWith(AndroidJUnit4::class)
class MessageNotificationDeviceTest {

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

    private val manager: NotificationManager
        get() = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    private val settings: NotificationSettingsStore
        get() = NotificationSettingsStore(AndroidNotificationPrefs(context))

    private fun message(conversationId: String, body: String = "السلام عليكم") = Message(
        id = "m-" + conversationId,
        conversationId = conversationId,
        seq = 1,
        senderId = "user-2",
        senderName = "سارة",
        type = "text",
        body = body,
        replyToMessageId = null,
        state = "sent",
        createdAt = "2026-12-16T06:00:00Z",
        deletedAt = null,
    )

    /** What the system is actually holding on the app's own messages channel. */
    private fun onMessagesChannel(): List<Notification> {
        // A channel id is an API 26 field, and below that this app has no channels at all: the
        // first test asserts the level rather than letting an empty list pass as a green check.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return emptyList()
        return manager.activeNotifications
            .map { it.notification }
            .filter { it.channelId == MessageNotifier.CHANNEL_ID }
    }

    private fun waitForMessagesChannel(millis: Long): List<Notification> {
        val deadline = System.currentTimeMillis() + millis
        var found = onMessagesChannel()
        while (found.isEmpty() && System.currentTimeMillis() < deadline) {
            Thread.sleep(100)
            found = onMessagesChannel()
        }
        return found
    }

    @Before
    fun grantAndStartFromASaneState() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            InstrumentationRegistry.getInstrumentation().uiAutomation
                .grantRuntimePermission(context.packageName, Manifest.permission.POST_NOTIFICATIONS)
        }
        MessageNotifier.openConversationId = null
        settings.set(NotificationKind.Messages, true)
        manager.cancelAll()
    }

    @After
    fun leaveTheSwitchOnAndTheChannelClean() {
        MessageNotifier.openConversationId = null
        settings.set(NotificationKind.Messages, true)
        manager.cancelAll()
    }

    @Test
    fun aPushedMessageDrawsTheSendersNameAndTheLineOnTheMessagesChannel() {
        assertTrue(
            "this check reads a notification channel, so it needs API 26 or newer",
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O,
        )
        val posted = MessageNotifier.notify(context, ChatEvent.NewMessage(message("conv-notify")))
        assertTrue("the poster refused a message with the switch on and the permission granted", posted)

        val found = waitForMessagesChannel(5_000)
        assertTrue(
            "nothing appeared on the " + MessageNotifier.CHANNEL_ID + " channel in five seconds",
            found.isNotEmpty(),
        )
        val extras = found.first().extras
        assertEquals("سارة", extras.getCharSequence(NotificationCompat.EXTRA_TITLE)?.toString())
        assertEquals("السلام عليكم", extras.getCharSequence(NotificationCompat.EXTRA_TEXT)?.toString())
    }

    @Test
    fun theSwitchOffStopsTheNotification() {
        settings.set(NotificationKind.Messages, false)
        val posted = MessageNotifier.notify(context, ChatEvent.NewMessage(message("conv-switch-off")))
        assertFalse("the poster posted with the messages switch off", posted)
        Thread.sleep(500)
        assertTrue(
            "a notification appeared with the messages switch off",
            onMessagesChannel().isEmpty(),
        )
    }

    @Test
    fun theConversationOnScreenDoesNotBuzz() {
        MessageNotifier.openConversationId = "conv-open"
        val posted = MessageNotifier.notify(context, ChatEvent.NewMessage(message("conv-open")))
        assertFalse("the poster buzzed for the conversation that is already open", posted)
        Thread.sleep(500)
        assertTrue("a notification appeared for the open conversation", onMessagesChannel().isEmpty())
    }
}
