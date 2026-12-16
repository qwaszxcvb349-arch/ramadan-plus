package com.ramadanplus

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.ramadanplus.core.prayer.PrayerName
import com.ramadanplus.core.selfheal.CrashReport
import com.ramadanplus.core.selfheal.HealPermissions
import com.ramadanplus.core.selfheal.HealScope
import com.ramadanplus.core.selfheal.IncidentStatus
import com.ramadanplus.prayer.AdhanNotifier
import com.ramadanplus.selfheal.SelfHealRuntime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The self-heal loop on the device it has to work on.
 *
 * The unit tests in `:core:selfheal` prove the loop against a faithful model of Android's channel
 * contract; this proves the contract itself. It deletes the app's channels to get back to a fresh
 * install, feeds the layer the crash Android really raises when a notification is posted into a
 * channel that does not exist, and then posts a real adhan notification to show the repair left the
 * app able to do the thing that was broken.
 */
@RunWith(AndroidJUnit4::class)
class SelfHealDeviceTest {

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val manager: NotificationManager
        get() = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    @Test
    fun a_missing_channel_is_repaired_and_the_adhan_posts_afterwards() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            InstrumentationRegistry.getInstrumentation().uiAutomation
                .grantRuntimePermission(context.packageName, Manifest.permission.POST_NOTIFICATIONS)
        }
        manager.cancelAll()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.deleteNotificationChannel(AdhanNotifier.CHANNEL_ID)
            manager.deleteNotificationChannel(AdhanNotifier.CHANNEL_SILENT_ID)
            assertNull(
                "the test needs a device with no adhan channel, or it proves nothing",
                manager.getNotificationChannel(AdhanNotifier.CHANNEL_ID),
            )
        }

        val engine = SelfHealRuntime.engineFor(context)
        val incident = engine.ingest(
            CrashReport(
                exceptionType = "java.lang.IllegalArgumentException",
                message = "No Channel found for pkg com.ramadanplus, channelId=${AdhanNotifier.CHANNEL_ID}",
                topFrame = "com.ramadanplus.prayer.AdhanNotifier.show",
                appVersion = "device-test",
                at = System.currentTimeMillis(),
            ),
        )
        assertEquals(IncidentStatus.OPEN, incident.status)

        val ticks = engine.drain(HealPermissions.of(HealScope.USER))
        assertEquals(listOf("triage", "repair", "verify"), ticks.map { it.stage })
        assertEquals(IncidentStatus.FIXED, engine.incident(incident.fingerprint)!!.status)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            assertNotNull(
                "the repair must leave the channel present on the device",
                manager.getNotificationChannel(AdhanNotifier.CHANNEL_ID),
            )
        }

        // The proof: the notification the app was failing to post now posts.
        //
        // The post crosses a binder to system_server, so the list can still be empty on the line
        // after the call. The 6:07 run failed here in 0.1s with the channel present and the
        // notification on its way - a check that read once, not a repair that did nothing. Read
        // until it arrives, and report the channel state if it never does.
        AdhanNotifier.show(context, PrayerName.FAJR)
        var active = manager.activeNotifications
        val deadline = System.currentTimeMillis() + 5_000
        while (active.isEmpty() && System.currentTimeMillis() < deadline) {
            Thread.sleep(100)
            active = manager.activeNotifications
        }
        assertTrue(
            "no notification is active 5s after the repair; the channel is " +
                (if (manager.getNotificationChannel(AdhanNotifier.CHANNEL_ID) == null) "missing" else "present"),
            active.isNotEmpty(),
        )
        assertFalse(AdhanNotifier.CHANNEL_ID.isEmpty())
    }
}
