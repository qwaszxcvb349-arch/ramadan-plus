package com.ramadanplus

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.ramadanplus.adhan.AdhanSettingsStore
import com.ramadanplus.adhan.AdhanSound
import com.ramadanplus.adhan.AdhanSoundFiles
import com.ramadanplus.adhan.resolveAdhanSound
import com.ramadanplus.core.prayer.PrayerName
import com.ramadanplus.prayer.AdhanNotifier
import com.ramadanplus.prayer.AdhanPlaybackService
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The adhan the person chose, played by the real service on a real device.
 *
 * The unit tests prove the settings resolve and the picker draws; this proves the half that only a
 * device can: the service comes up in the foreground, the chosen recording is the one the player
 * starts, the position moves while it plays, and stopping the service stops both the sound and the
 * notification. The position is what makes the proof independent of the device's audio output - an
 * emulator with no speaker still advances it.
 */
@RunWith(AndroidJUnit4::class)
class AdhanPlaybackServiceTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context: Context = instrumentation.targetContext

    private fun waitFor(timeoutMs: Long, condition: () -> Boolean): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (condition()) return true
            Thread.sleep(100)
        }
        return condition()
    }

    private fun serviceNotificationPosted(): Boolean =
        NotificationManagerCompat.from(context).activeNotifications
            .any { it.id == AdhanNotifier.SERVICE_NOTIFICATION_ID }

    @After
    fun stopTheService() {
        context.stopService(Intent(context, AdhanPlaybackService::class.java))
    }

    @Test
    fun theChosenRecordingStartsAdvancesAndStops() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            instrumentation.uiAutomation
                .executeShellCommand("pm grant ${context.packageName} ${Manifest.permission.POST_NOTIFICATIONS}")
                .close()
        }

        val store = AdhanSettingsStore(context)
        store.saveSound(AdhanSound.Bundled("makkah_2013"))

        assertEquals(
            "the saved choice resolves to the recording that was chosen, not a fallback",
            AdhanSound.Bundled("makkah_2013"),
            resolveAdhanSound(store.loadSound(), AdhanSoundFiles::exists, AdhanSoundFiles::sizeOf).sound,
        )

        AdhanPlaybackService.start(context, PrayerName.MAGHRIB)

        assertTrue(
            "the service comes up in the foreground with its own notification",
            waitFor(20_000) { serviceNotificationPosted() },
        )

        val posted = NotificationManagerCompat.from(context).activeNotifications
            .firstOrNull { it.id == AdhanNotifier.SERVICE_NOTIFICATION_ID }
        assertTrue(
            "the adhan notification offers no way to stop the sound: " +
                "${posted?.notification?.actions?.map { it.title }}",
            posted?.notification?.actions?.any { it.title == "إيقاف الأذان" } == true,
        )

        assertTrue(
            "the player is playing",
            waitFor(20_000) { AdhanPlaybackService.runningPlayer?.isPlaying == true },
        )

        // -1 is the player's "not prepared yet", not a position, and it is what this assertion
        // read on the run of 2026-12-12 03:09 - after isPlaying had already gone true. A player that
        // is playing and a player that has a position are two different facts, and the second one
        // arrives later on a loaded emulator, so this waits for it instead of sampling once.
        var first = -1
        assertTrue(
            "the recording has a position",
            waitFor(10_000) {
                first = AdhanPlaybackService.runningPlayer?.positionMillis ?: -1
                first >= 0
            },
        )
        // The assertion is unchanged - a later position larger than the first one - but the evidence
        // and the patience are not. On the run of 2026-12-12 18:03 this waited fifteen seconds after
        // reading a position and then failed with a message that said nothing about what the player
        // did in that time: no sample, no state, nothing to diagnose from. So every sample is kept
        // now and printed on failure, and the window is long enough for a loaded emulator to get its
        // decoder going. A position that never moves still fails, and the message says why.
        val positions = mutableListOf(first)
        val moved = waitFor(60_000) {
            val position = AdhanPlaybackService.runningPlayer?.positionMillis ?: -1
            positions += position
            position > first
        }
        assertTrue(
            "the position moves, so the recording is being played and not merely loaded. " +
                "First position $first; samples ${positions.size} " +
                "(${positions.take(12)}${if (positions.size > 12) " …" else ""}); " +
                "last ${positions.last()}; " +
                "player ${if (AdhanPlaybackService.runningPlayer == null) "gone" else "present"}, " +
                "playing ${AdhanPlaybackService.runningPlayer?.isPlaying}",
            moved,
        )

        context.stopService(Intent(context, AdhanPlaybackService::class.java))

        // One wait for the whole shutdown, not two assertions in a row: onDestroy is asynchronous,
        // so checking the player in the same breath as the notification is a race the first run of
        // this test lost - the notification was gone a moment before the service was destroyed.
        assertTrue(
            "stopping the service stops the sound, takes its notification away and clears the player",
            waitFor(15_000) {
                !serviceNotificationPosted() && AdhanPlaybackService.runningPlayer == null
            },
        )
        assertNull("nothing is left playing", AdhanPlaybackService.runningPlayer)
    }
}
