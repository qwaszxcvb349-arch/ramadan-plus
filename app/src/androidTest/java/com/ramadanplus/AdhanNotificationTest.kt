package com.ramadanplus

import android.Manifest
import android.app.Notification
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.ramadanplus.core.prayer.PrayerName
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
        // Without this the check would pass on a build that never posts anything.
        assumeTrue(
            "notifications are still blocked for the app, so this check would prove nothing",
            NotificationManagerCompat.from(context).areNotificationsEnabled(),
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

    /**
     * The timing claim, measured rather than assumed.
     *
     * The alarm is put on a real clock minute, the way a prayer time lands, and the test records
     * when the notification actually appeared. With the exact-alarm permission granted the gap has
     * to be seconds; the log line carries the numbers so the evidence can be read rather than
     * trusted. When the permission is refused the test says so and does not pretend to have proved
     * an exact firing.
     */
    @Test
    fun theAlarmFiresOnTheMinuteItWasGiven() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context: Context = instrumentation.targetContext
        val shell = instrumentation.uiAutomation
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            shell.executeShellCommand("pm grant ${context.packageName} ${Manifest.permission.POST_NOTIFICATIONS}").close()
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            shell.executeShellCommand("appops set ${context.packageName} SCHEDULE_EXACT_ALARM allow").close()
        }
        assumeTrue(
            "notifications are still blocked for the app, so this check would prove nothing",
            NotificationManagerCompat.from(context).areNotificationsEnabled(),
        )
        val manager = context.getSystemService(android.app.AlarmManager::class.java)
        val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || manager.canScheduleExactAlarms()
        val at = ((System.currentTimeMillis() / 60_000) + 1) * 60_000 + 2_000
        AdhanScheduler.scheduleAt(context, PrayerName.MAGHRIB, at)

        var appeared = 0L
        val deadline = at + 90_000
        while (appeared == 0L && System.currentTimeMillis() < deadline) {
            Thread.sleep(200)
            val hit = NotificationManagerCompat.from(context).activeNotifications.firstOrNull {
                it.notification.extras.getString(Notification.EXTRA_TITLE)?.contains("المغرب") == true
            }
            if (hit != null) appeared = System.currentTimeMillis()
        }
        NotificationManagerCompat.from(context).cancelAll()
        assertTrue("no adhan notification appeared for the alarm at $at", appeared != 0L)
        val delay = appeared - at
        println("adhan delivery: exact=$exact scheduledAt=$at appearedAt=$appeared delayMs=$delay")
        if (exact) {
            assertTrue("the alarm rang $delay ms after its time, which is not a minute-accurate firing", delay in -2_000L..5_000L)
        }
    }
}
