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
import com.ramadanplus.prayer.AdhanFireLog
import com.ramadanplus.prayer.AdhanScheduler
import org.junit.Assert.assertEquals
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
     * The alarm is put on a real clock minute, the way a prayer time lands. The app's own receiver
     * records when the broadcast arrived, and this reads that record: the gap between the two is the
     * answer, printed so it can be read rather than trusted.
     *
     * Not measured with a receiver registered here: the alarm's broadcast is addressed to
     * AdhanReceiver by name, so an extra receiver in the test never sees it. That mistake cost a run
     * on 2026-12-11 ("the alarm never arrived") while the app's own receiver was logging deliveries.
     */
    @Test
    fun theAlarmFiresOnTheMinuteItWasGiven() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context: Context = instrumentation.targetContext
        val shell = instrumentation.uiAutomation
        var appopsState = ""
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            shell.executeShellCommand("appops set ${context.packageName} SCHEDULE_EXACT_ALARM allow").close()
            // Read the appop back, so a refusal says why instead of only saying that it refused.
            val out = java.io.ByteArrayOutputStream()
            val fd = shell.executeShellCommand("appops get ${context.packageName} SCHEDULE_EXACT_ALARM")
            try {
                java.io.FileInputStream(fd.fileDescriptor).use { input -> input.copyTo(out) }
            } finally {
                fd.close()
            }
            appopsState = out.toString("UTF-8").trim()
        }
        val manager = context.getSystemService(android.app.AlarmManager::class.java)
        // The write above is asynchronous, and the 07:49 run read the permission on the very next
        // line, got false, and failed a check the emulator could have granted. Wait for it.
        var exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || manager.canScheduleExactAlarms()
        val exactDeadline = System.currentTimeMillis() + 5_000
        while (!exact && System.currentTimeMillis() < exactDeadline) {
            Thread.sleep(200)
            exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || manager.canScheduleExactAlarms()
        }

        AdhanFireLog.clear(context)
        val at = ((System.currentTimeMillis() / 60_000) + 1) * 60_000 + 2_000
        AdhanScheduler.scheduleAt(context, PrayerName.MAGHRIB, at)

        var fired = AdhanFireLog.last(context)
        val deadline = at + 120_000
        while (fired == null && System.currentTimeMillis() < deadline) {
            Thread.sleep(200)
            fired = AdhanFireLog.last(context)
        }
        assertTrue("the alarm set for $at never arrived; the app recorded nothing", fired != null)
        val delay = fired!!.lateBy
        println(
            "adhan delivery: exact=$exact scheduledAt=${fired.scheduledAt} firedAt=${fired.firedAt} " +
                "delayMs=$delay name=${fired.name}",
        )
        assertEquals("the record is this alarm, not an older one", at, fired.scheduledAt)
        // Asserted, not branched on: this check exists to prove an exact firing, so an emulator that
        // cannot grant the permission has to fail it rather than pass it silently. The run of
        // 2026-12-11 22:20 did exactly that, and a green line proved nothing.
        assertTrue(
            "the exact-alarm permission could not be granted within five seconds, so this run " +
                "proves nothing about timing; the appop reads: " + appopsState.ifEmpty { "not read" },
            exact,
        )
        assertTrue(
            "the alarm arrived $delay ms after its time, which is not a minute-accurate firing",
            delay in -1_000L..3_000L,
        )
    }
}
