package com.ramadanplus

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Credits, privacy and terms are reachable from the account tab and come back. Their content is
 * checked by the unit tests; this proves the screens open on a real device.
 */
@RunWith(AndroidJUnit4::class)
class AboutScreensTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    @Test
    fun everyAboutPageOpensFromTheAccountTabAndReturns() {
        // The tab starts a navigation, which lands a frame later than the click; without this wait
        // the assertion runs against the screen that is still leaving and the test fails on timing.
        rule.onNodeWithTag("tab_account").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("screen_account").assertExists()
        listOf(
            "about_row_credits" to "screen_credits",
            "about_row_privacy" to "screen_privacy",
            "about_row_terms" to "screen_terms",
        ).forEach { (row, screen) ->
            rule.onNodeWithTag(row).performClick()
            rule.waitForIdle()
            rule.onNodeWithTag(screen).assertExists()
            rule.onNodeWithTag("about_back").performClick()
            rule.waitForIdle()
            rule.onNodeWithTag("screen_account").assertExists()
        }
    }
}
