package com.ramadanplus

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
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

    private fun openFatiha() {
        rule.onNodeWithTag("tab_quran").performClick()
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

    private fun barTimes(): String =
        rule.onNodeWithTag("playback_times").fetchSemanticsNode()
            .config[SemanticsProperties.Text].joinToString(" ") { it.text }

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
        rule.onNodeWithTag("ayah_flow").performTouchInput { click(Offset(width * 0.85f, 30f)) }
        rule.waitUntil(timeoutMillis = 10_000) { barLabel().contains("آية") }
    }

    @Test
    fun theSelectedAyahStartsSoundingWhenTheHostIsReachable() {
        assumeTrue("no route to the recitation hosts from this device", hostsReachable())
        openFatiha()
        // Near the top of the text rather than the node's centre: the node fills the screen
        // height, so its centre is empty space under the last line.
        rule.onNodeWithTag("ayah_flow").performTouchInput { click(Offset(width * 0.85f, 30f)) }
        rule.waitUntil(timeoutMillis = 30_000) { barTimes() != "0:00 / 0:00" }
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
}
