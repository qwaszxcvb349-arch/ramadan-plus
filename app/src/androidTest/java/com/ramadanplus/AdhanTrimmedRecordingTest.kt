package com.ramadanplus

import android.Manifest
import android.content.Context
import android.content.Intent
import android.media.MediaPlayer
import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.ramadanplus.adhan.AdhanSettingsStore
import com.ramadanplus.adhan.AdhanSound
import com.ramadanplus.adhan.AdhanSoundFiles
import com.ramadanplus.adhan.bundledAdhanResId
import com.ramadanplus.adhan.resolveAdhanSound
import com.ramadanplus.core.prayer.PrayerName
import com.ramadanplus.prayer.AdhanPlaybackService
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The recording the settings select, on a device, is the trimmed one and it starts at zero.
 *
 * The owner's complaint was that the adhan opened with a minute or two of noise before the call.
 * The noise was measured in the file and the file was trimmed from 291.0s to 114.4s. What this
 * test adds is the half a file measurement cannot say: that the APK on the device carries the
 * trimmed recording, that the settings resolve to it, and that the player the app actually uses
 * starts it at position zero.
 *
 * It cannot prove what the speaker sounds like - the emulator runs with no audio output - and it
 * does not pretend to. The chain it does prove is the one that matters: the file is clean, and the
 * app starts that file at the beginning.
 */
@RunWith(AndroidJUnit4::class)
class AdhanTrimmedRecordingTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context: Context = instrumentation.targetContext

    /**
     * The trimmed length, from docs/ADHAN_AUDIO_MEASUREMENTS.md: 291.0s became 176.6s after 114.4s
     * of noise was cut from the front. The first version of this test asserted the length that was
     * REMOVED and failed on a device for a recording that was correct - the number to hold is what
     * is left. Generous by 1.5s either way.
     */
    private val trimmedMillis = 176_600L
    private val toleranceMillis = 1_500L

    private fun waitFor(timeoutMs: Long, condition: () -> Boolean): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (condition()) return true
            Thread.sleep(100)
        }
        return condition()
    }

    @After
    fun stopTheService() {
        context.stopService(Intent(context, AdhanPlaybackService::class.java))
    }

    @Test
    fun theChosenRecordingIsTheTrimmedFileAndPlaybackStartsAtZero() {
        // 1. The sound the settings select, resolved the way the app resolves it.
        assertEquals(
            "the recording the settings ship with is the Makkah Maghrib one he picked by ear",
            AdhanSound.Bundled("makkah_maghrib"),
            AdhanSound.default,
        )
        // Written rather than read: another test in this suite leaves its own recording saved, and a
        // proof that depends on which test ran first is not a proof. This is the choice a phone that
        // has not been changed plays.
        val store = AdhanSettingsStore(context)
        store.saveSound(AdhanSound.default)
        val resolved = resolveAdhanSound(store.loadSound(), AdhanSoundFiles::exists, AdhanSoundFiles::sizeOf)
        assertEquals(
            "the settings select the Maghrib recording this complaint is about",
            AdhanSound.Bundled("makkah_maghrib"),
            resolved.sound,
        )

        // 2. The bytes inside this APK are the trimmed ones, read on the device rather than trusted
        //    from a file on a build machine.
        val resId = bundledAdhanResId("makkah_maghrib")
        assertNotNull("the bundled Maghrib recording is in the APK", resId)
        val asset = MediaPlayer.create(context, resId!!)
        assertNotNull("the bundled Maghrib recording opens", asset)
        val duration = asset!!.duration.toLong()
        asset.release()
        assertTrue(
            "the shipped recording is the trimmed one: duration ${duration}ms, expected " +
                "$trimmedMillis ± $toleranceMillis (the untrimmed original was 291000ms, and the " +
                "114.4s of noise in front of the call is what was cut)",
            duration in (trimmedMillis - toleranceMillis)..(trimmedMillis + toleranceMillis),
        )

        // 3. The service starts that recording at the beginning. Position, not sound: an emulator
        //    with no audio output still advances it, which is what makes this measurable here.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            instrumentation.uiAutomation
                .executeShellCommand("pm grant ${context.packageName} ${Manifest.permission.POST_NOTIFICATIONS}")
                .close()
        }
        AdhanPlaybackService.start(context, PrayerName.MAGHRIB)
        assertTrue(
            "the player comes up",
            waitFor(20_000) { AdhanPlaybackService.runningPlayer?.isPlaying == true },
        )
        var first = -1
        assertTrue(
            "the player reports a position",
            waitFor(10_000) {
                first = AdhanPlaybackService.runningPlayer?.positionMillis ?: -1
                first >= 0
            },
        )
        assertTrue(
            "the recording starts at the beginning: first position ${first}ms",
            first <= 2_500,
        )
    }
}
