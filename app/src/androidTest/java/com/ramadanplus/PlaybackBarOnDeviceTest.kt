package com.ramadanplus

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.net.HttpURLConnection
import java.net.URL
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The playback bar on a real device: it exists under the text, a tap on an ayah selects that
 * ayah, and when the device can reach the recitation host the ayah actually starts sounding.
 */
@RunWith(AndroidJUnit4::class)
class PlaybackBarOnDeviceTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    // The player is one object for the whole app process, so a previous test's ayah can still be
    // sounding when the next test starts. The log of run 48594842299 showed exactly that: playback
    // began before this test clicked, so its single click on play/pause paused a running player.
    @org.junit.Before
    fun startFromSilence() {
        rule.runOnUiThread { com.ramadanplus.playback.QuranPlaybackHolder.playback.stop() }
    }

    private fun openFatiha() {
        rule.onNodeWithTag("tab_quran").performClick()
        // The audio mode asks for the reciter first, then what to read.
        rule.onNodeWithTag("mode_audio_only").performClick()
        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodesWithTag("screen_reciter_picker").fetchSemanticsNodes().isNotEmpty()
        }
        // The picker is a lazy list of 44 reciters, so the wanted row is not composed until the list
        // is filtered down to it. Tapping it directly found no node in run 48631398661.
        rule.onNodeWithTag("reciter_search").performTextInput("العفاسي")
        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodesWithTag("reciter_alafasy").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithTag("reciter_alafasy").performClick()
        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodesWithText("الفاتحة").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onAllNodesWithText("الفاتحة")[0].performClick()
        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodesWithTag("playback_bar").fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun barLabel(): String =
        rule.onNodeWithTag("playback_ayah_label").fetchSemanticsNode()
            .config[SemanticsProperties.Text].joinToString(" ") { it.text }

    // Position and total are one node now, written as one sentence: «٠:٠٦ من ٠:٠٨». Two numbers at
    // the two ends of a row could be read backwards, which is what the design review reported.
    private fun barTimes(): String =
        rule.onNodeWithTag("playback_times").fetchSemanticsNode()
            .config[SemanticsProperties.Text].joinToString(" ") { it.text }
            .replace("\u2066", "").replace("\u2069", "")

    /** The bar's «position من total» text as milliseconds. */
    private fun times(): Pair<Int, Int> {
        fun ms(text: String): Int {
            val parts = text.trim().map { character ->
                if (character in '٠'..'٩') ('0' + (character - '٠')) else character
            }.joinToString("").split(":")
            if (parts.size != 2) return 0
            return (parts[0].toIntOrNull() ?: 0) * 60_000 + (parts[1].toIntOrNull() ?: 0) * 1_000
        }
        val halves = barTimes().split("من")
        if (halves.size != 2) return 0 to 0
        return ms(halves[0]) to ms(halves[1])
    }

    @Test
    fun theBarSitsBelowTheTextAndStartsIdle() {
        openFatiha()
        rule.onNodeWithTag("playback_bar").assertExists()
        rule.onNodeWithTag("playback_slider").assertExists()
        rule.onNodeWithTag("playback_play_pause").assertExists()
        rule.onNodeWithTag("playback_stop").assertExists()
        rule.onNodeWithTag("playback_previous").assertExists()
        rule.onNodeWithTag("playback_next").assertExists()
        assertTrue("bar label was: ${barLabel()}", barLabel().contains("لم تبدأ التلاوة"))
    }

    @Test
    fun tappingAnAyahSelectsItInTheBar() {
        openFatiha()
        // Near the top of the text rather than the node's centre: the node fills the screen
        // height, so its centre is empty space under the last line.
        // Audio-only starts with the text hidden, so the text has to be brought back before it can
        // be tapped. That switch is part of the mode, not a test hook.
        rule.onNodeWithTag("reader_toggle_text").performClick()
        rule.onNodeWithTag("ayah_flow").performTouchInput { click(Offset(width * 0.85f, 30f)) }
        rule.waitUntil(timeoutMillis = 10_000) { barLabel().contains("آية") }
    }

    @Test
    fun theSelectedAyahSoundsWithARealDurationAndKeepsAdvancing() {
        assumeTrue("no route to the recitation hosts from this device", hostsReachable())
        openFatiha()
        // Start through the play control, not a tap on the text: a coordinate tap depends on where
        // the line happens to break, and after the ayah markers were glued to their ayahs the same
        // point landed in the gap between two ayahs and nothing played. Tapping the text is covered
        // by its own test; this one is about a real duration and a moving position.
        android.util.Log.i("RamadanPlayback", "TEST performing its one click on play_pause")
        rule.onNodeWithTag("playback_play_pause").performClick()
        android.util.Log.i("RamadanPlayback", "TEST click returned")
        // A total greater than zero is the assertion the first version of this test was missing:
        // it only checked that the text was no longer "0:00 / 0:00", which a moving position with a
        // zero total satisfied, so a player that never reported a duration passed.
        rule.waitUntil(timeoutMillis = 30_000) { times().second > 0 }
        val (firstPosition, total) = times()
        assertTrue("total duration was $total", total > 0)
        // Keep the last pair the bar showed, so a failure says what the bar actually said instead of
        // only that a condition was not met.
        var lastSeen = firstPosition to total
        val advanced = runCatching {
            rule.waitUntil(timeoutMillis = 15_000) {
                lastSeen = times()
                lastSeen.first >= firstPosition + 700
            }
        }.isSuccess
        val label = runCatching { barLabel() }.getOrDefault("<no label node>")
        assertTrue(
            "position did not advance: first read $firstPosition, last read ${lastSeen.first} of " +
                "${lastSeen.second}, bar label was: $label",
            advanced,
        )
        val secondPosition = times().first
        assertTrue(
            "position went backwards: $firstPosition then $secondPosition",
            secondPosition >= firstPosition,
        )
        assertTrue("position stayed at $secondPosition", secondPosition > 0)
        rule.onNodeWithTag("playback_error").assertDoesNotExist()
    }

    private fun hostsReachable(): Boolean = listOf(
        "https://api.quran.com/api/v4/verses/by_key/1:1",
        "https://audio.qurancdn.com/Alafasy/mp3/001002.mp3",
    ).all { url ->
        try {
            val connection = URL(url).openConnection() as HttpURLConnection
            connection.connectTimeout = 8_000
            connection.readTimeout = 8_000
            connection.requestMethod = "HEAD"
            val code = connection.responseCode
            connection.disconnect()
            code in 200..399
        } catch (failure: Exception) {
            false
        }
    }

    /**
     * The mode is remembered across launches, which is what he asked for and is exactly why the suite
     * has to reset it: a test that walks into وضع واتساب leaves the app there for every test that runs
     * after it, and those tests then fail looking for the religious bar. That is what "19 failures,
     * Failed to inject touch input" was - the node it could not find was `tab_whatsapp`, because the
     * bar on screen was the messaging bar.
     */
    companion object {
        @JvmStatic
        @org.junit.BeforeClass
        fun startOnTheReligiousSide() {
            com.ramadanplus.ui.nav.AppModeStore.write(
                androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext,
                com.ramadanplus.ui.nav.AppMode.Religious,
            )
        }
    }

}
