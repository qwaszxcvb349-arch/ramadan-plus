package com.ramadanplus

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.printToString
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

    /**
     * Waits for a tagged screen, and when it never comes, fails with the tree that is actually on
     * screen instead of "could not find any node". A bare assertExists on a real device tells you
     * nothing about whether the click missed, the navigation was slow, or the screen is different.
     */
    private fun awaitScreen(tag: String) {
        try {
            rule.waitUntil(timeoutMillis = 10_000) {
                rule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
            }
        } catch (timeout: Throwable) {
            throw AssertionError(
                "screen '$tag' never appeared; the tree on screen was:\n" +
                    rule.onRoot().printToString(maxDepth = 12),
                timeout,
            )
        }
    }

    @Test
    fun everyAboutPageOpensFromTheAccountTabAndReturns() {
        rule.onNodeWithTag("tab_account").performClick()
        awaitScreen("screen_account")
        listOf(
            "about_row_credits" to "screen_credits",
            "about_row_privacy" to "screen_privacy",
            "about_row_terms" to "screen_terms",
        ).forEach { (row, screen) ->
            // The account tab scrolls: the guest-account card and the four social rows push the about
            // pages below the fold, and a click on a node that is off screen lands on nothing.
            rule.onNodeWithTag(row).performScrollTo().performClick()
            awaitScreen(screen)
            rule.onNodeWithTag("about_back").performClick()
            awaitScreen("screen_account")
        }
    }
}
