package com.ramadanplus

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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
    fun quranTabShowsTheBundledMushafIndex() {
        rule.onNodeWithTag("tab_quran").performClick()
        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodesWithText("المصحف — 114 سورة").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithText("المصحف — 114 سورة").assertExists()
        rule.onNodeWithText("الفاتحة").assertExists()
    }
}
