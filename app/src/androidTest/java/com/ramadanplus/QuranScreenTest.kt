package com.ramadanplus

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Loads the Quran screen on a real device/emulator and proves the bundled Tanzil text is
 * readable from the APK's assets: 114 surahs and Al-Fatiha at the top.
 */
@RunWith(AndroidJUnit4::class)
class QuranScreenTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    @Test
    fun quranTabShowsTheThreeModesFirst() {
        rule.onNodeWithTag("tab_quran").performClick()
        rule.onNodeWithTag("mode_reading").assertExists()
        rule.onNodeWithTag("mode_kids").assertExists()
        rule.onNodeWithTag("mode_audio_only").assertExists()
    }

    // The written page used to be reachable only through a deep link the tests use; from inside the
    // app there was no way to it at all.
    // The khatma screen: progress, the juz index, and a juz that opens the page it starts on.
    @Test
    fun theJuzIndexOpensThePageItStartsOn() {
        rule.onNodeWithTag("tab_quran").performClick()
        rule.onNodeWithTag("mode_reading").performClick()
        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodesWithTag("reading_progress").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithTag("reading_progress").assertExists()
        rule.onNodeWithTag("index_juzs").performClick()
        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodesWithTag("juz_1").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithTag("juz_1").performClick()
        rule.waitUntil(timeoutMillis = 15_000) {
            rule.onAllNodesWithTag("screen_mushaf_page").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithTag("screen_mushaf_page").assertExists()
    }

    @Test
    fun theWrittenPageOpensFromInsideTheApp() {
        rule.onNodeWithTag("tab_quran").performClick()
        rule.onNodeWithTag("mode_reading").performClick()
        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodesWithTag("open_mushaf_page").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithTag("open_mushaf_page").performClick()
        rule.onNodeWithTag("page_picker_field").performTextInput("3")
        rule.onNodeWithTag("page_picker_open").performClick()
        rule.waitUntil(timeoutMillis = 15_000) {
            rule.onAllNodesWithTag("screen_mushaf_page").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithTag("screen_mushaf_page").assertExists()
    }

    @Test
    fun quranTabShowsTheBundledMushafIndex() {
        rule.onNodeWithTag("tab_quran").performClick()
        // Reading mode has no reciter, so it goes straight to the index.
        rule.onNodeWithTag("mode_reading").performClick()
        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodesWithText("المصحف — 114 سورة").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithText("المصحف — 114 سورة").assertExists()
        rule.onNodeWithText("الفاتحة").assertExists()
    }
}
