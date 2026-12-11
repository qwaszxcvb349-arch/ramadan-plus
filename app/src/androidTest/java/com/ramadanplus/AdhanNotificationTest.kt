package com.ramadanplus

import android.Manifest
import android.app.Notification
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.ramadanplus.core.prayer.PrayerName
import android.content.Intent
import com.ramadanplus.prayer.AdhanScheduler
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The adhan path end to end on a device: a real AlarmManager alarm, the real receiver, the real
 * notification.
 *
 * The alarm is set a few seconds ahead instead of waiting for an actual prayer time, so what this
 * proves is that the scheduling, the receiver and the notification work. It does not prove that the
 * times themselves are right - the prayer module's tests do that against published timetables.
 */
@RunWith(AndroidJUnit4::class)
class AdhanNotificationTest {

    @Test
    fun thePrayerAlarmPostsItsNotification() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context: Context = instrumentation.targetContext
        val shell = instrumentation.uiAutomation
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            shell.executeShellCommand("pm grant ${context.packageName} ${Manifest.permission.POST_NOTIFICATIONS}").close()
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            shell.executeShellCommand("appops set ${context.packageName} SCHEDULE_EXACT_ALARM allow").close()
        }
        // The grant lands asynchronously, so wait for it instead of asking once and skipping: the
        // 21:30 run skipped both notification checks because it asked too early.
        assumeTrue(
            "notifications are still blocked for the app after granting them, so this check would " +
                "prove nothing",
            waitForNotifications(context, 10_000),
        )

        val at = System.currentTimeMillis() + 4_000
        AdhanScheduler.scheduleAt(context, PrayerName.FAJR, at)

        var found: android.service.notification.StatusBarNotification? = null
        val deadline = System.currentTimeMillis() + 45_000
        while (found == null && System.currentTimeMillis() < deadline) {
            Thread.sleep(500)
            found = NotificationManagerCompat.from(context).activeNotifications.firstOrNull {
                it.notification.extras.getString(Notification.EXTRA_TITLE)?.contains("الفجر") == true
            }
        }
        assertNotNull("no adhan notification appeared within 45 s of the alarm", found)
    }

    /** True once the app's notifications are on, waiting up to [timeoutMs] for a grant to land. */
    private fun waitForNotifications(context: Context, timeoutMs: Long): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (NotificationManagerCompat.from(context).areNotificationsEnabled()) return true
            Thread.sleep(200)
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    /**
     * The timing claim, measured rather than assumed.
     *
     * The alarm is put on a real clock minute, the way a prayer time lands, and a receiver registered
     * here records the moment the broadcast arrives. The gap between the two is the answer, printed
     * so it can be read rather than trusted, and asserted to be seconds when the exact-alarm
     * permission was granted.
     *
     * Deliberately not measured through the notification: this check answers "did the alarm fire on
     * its minute", and notification permission is a separate question that must not be able to turn
     * the answer into a skip. (The run of 2026-12-11 21:30 did exactly that: both notification checks
     * skipped themselves because the app's notifications were still off, and the timing question went
     * unanswered.)
     */
    @Test
    fun theAlarmFiresOnTheMinuteItWasGiven() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context: Context = instrumentation.targetContext
        val shell = instrumentation.uiAutomation
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            shell.executeShellCommand("appops set ${context.packageName} SCHEDULE_EXACT_ALARM allow").close()
        }
        val manager = context.getSystemService(android.app.AlarmManager::class.java)
        val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || manager.canScheduleExactAlarms()

        val arrivals = java.util.concurrent.CopyOnWriteArrayList<Long>()
        val receiver = object : android.content.BroadcastReceiver() {
            override fun onReceive(receiverContext: Context?, intent: Intent?) {
                if (intent?.action == AdhanScheduler.ACTION_ADHAN) arrivals += System.currentTimeMillis()
            }
        }
        val filter = android.content.IntentFilter(AdhanScheduler.ACTION_ADHAN)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            context.registerReceiver(receiver, filter)
        }

        try {
            val at = ((System.currentTimeMillis() / 60_000) + 1) * 60_000 + 2_000
            AdhanScheduler.scheduleAt(context, PrayerName.MAGHRIB, at)
            val deadline = at + 90_000
            while (arrivals.isEmpty() && System.currentTimeMillis() < deadline) {
                Thread.sleep(100)
            }
            assertTrue("the alarm set for $at never arrived", arrivals.isNotEmpty())
            val arrived = arrivals.first()
            val delay = arrived - at
            println("adhan delivery: exact=$exact scheduledAt=$at arrivedAt=$arrived delayMs=$delay")
            if (exact) {
                assertTrue(
                    "the alarm arrived $delay ms after its time, which is not a minute-accurate firing",
                    delay in -2_000L..5_000L,
                )
            }
        } finally {
            context.unregisterReceiver(receiver)
        }
    }
}
