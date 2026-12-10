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
}
