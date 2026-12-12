package com.ramadanplus

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.ramadanplus.core.prayer.PrayerName
import com.ramadanplus.playback.QuranPlaybackService
import com.ramadanplus.prayer.AdhanNotifier
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Every notification channel this app posts on, checked from the state a fresh install is in.
 *
 * This exists because of a real bug: the adhan service went to the foreground on a channel that was
 * only created by a function it had not called yet, so on a fresh install the first prayer crashed
 * the service instead of ringing. A notification that names a channel which does not exist is
 * refused, and for a foreground service that refusal is a crash. The pattern to catch is "the
 * channel is created inside the same function that posts, and something else posts first", so the
 * test deletes the channels and then posts the way the app does, with nothing having run before it.
 */
@RunWith(AndroidJUnit4::class)
class NotificationChannelsTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context: Context = instrumentation.targetContext
    private val manager: NotificationManager get() = context.getSystemService(NotificationManager::class.java)

    private val appChannelIds = listOf(
        AdhanNotifier.CHANNEL_ID,
        AdhanNotifier.CHANNEL_SILENT_ID,
        QuranPlaybackService.CHANNEL_ID,
    )

    @Before
    fun allowNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            instrumentation.uiAutomation
                .executeShellCommand("pm grant ${context.packageName} ${Manifest.permission.POST_NOTIFICATIONS}")
                .close()
        }
        // The grant lands asynchronously, and a notify() that arrives first is simply dropped, which
        // reads as "the system refused the notification". This check failed exactly that way on the
        // run of 2026-12-11 23:32 and took the whole device job with it, so it waits for the grant
        // rather than assuming it.
        val deadline = System.currentTimeMillis() + 10_000
        while (System.currentTimeMillis() < deadline &&
            !NotificationManagerCompat.from(context).areNotificationsEnabled()
        ) {
            Thread.sleep(200)
        }
    }

    /**
     * The same wait the adhan service test uses: a notification that has just been posted is not
     * always in `activeNotifications` on the next line, and reading it once turned that into "the
     * system refused the notification" on the run of 2026-12-12 03:10.
     */
    private fun waitFor(timeoutMs: Long, condition: () -> Boolean): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (condition()) return true
            Thread.sleep(100)
        }
        return condition()
    }

    @Test
    fun buildingTheAdhanNotificationIsEnoughToCreateTheChannelItNames() {
        appChannelIds.forEach { manager.deleteNotificationChannel(it) }
        assertNull(
            "the test starts from a fresh install for these channels",
            manager.getNotificationChannel(AdhanNotifier.CHANNEL_SILENT_ID),
        )

        // The service's path exactly: build the notification first, with nothing else having run.
        val notification = AdhanNotifier.build(context, PrayerName.FAJR, silent = true)
        assertNotNull(
            "building the notification creates the channel it names",
            manager.getNotificationChannel(AdhanNotifier.CHANNEL_SILENT_ID),
        )

        val id = 9911
        NotificationManagerCompat.from(context).notify(id, notification)
        assertTrue(
            "the notification is accepted by the system",
            waitFor(5_000) {
                NotificationManagerCompat.from(context).activeNotifications.any { it.id == id }
            },
        )
        NotificationManagerCompat.from(context).cancel(id)
    }

    /**
     * The recitation service creates its channel in `onCreate`, before it ever calls
     * `startForeground`, which is the correct order. The test cannot see that ordering, so it does
     * the next honest thing: it deletes the channel and calls the function `onCreate` calls, which
     * fails if that function ever stops creating it.
     *
     * It deliberately does not start the service: `startForegroundService` on a service that has
     * nothing to play makes the system kill the process with
     * `ForegroundServiceDidNotStartInTimeException`, which broke an unrelated test on the first
     * attempt. A channel check is not worth a crash in another test's run.
     */
    @Test
    fun theRecitationChannelIsCreatedByTheFunctionTheServiceCallsOnCreate() {
        manager.deleteNotificationChannel(QuranPlaybackService.CHANNEL_ID)
        assertNull(manager.getNotificationChannel(QuranPlaybackService.CHANNEL_ID))

        QuranPlaybackService.ensureChannel(context)

        assertNotNull(
            "the recitation channel exists once its creator has run",
            manager.getNotificationChannel(QuranPlaybackService.CHANNEL_ID),
        )
    }
}
