package com.ramadanplus

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * الحالات on a real device.
 *
 * The screen is the server's now: the tray, the rings and the counts come from one call, and there is
 * no local copy of anybody's status. So this test asserts what is true on a phone with no session and
 * on a phone with one - the screen opens, and it either draws the trays or says in Arabic what went
 * wrong and offers to retry. It never asserts an empty list, because an empty list is what a failure
 * would look like if the screen lied.
 */
@RunWith(AndroidJUnit4::class)
class StatusesScreenTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    /** Which of these tags the screen is showing right now, for a failure message. */
    private fun shown(vararg tags: String): String =
        tags.filter { rule.onAllNodesWithTag(it).fetchSemanticsNodes().isNotEmpty() }
            .joinToString(", ")
            .ifEmpty { "none of the tags this test knows" }

    private fun waitFor(tag: String, millis: Long): Boolean {
        val deadline = System.currentTimeMillis() + millis
        while (System.currentTimeMillis() < deadline) {
            if (rule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()) return true
            Thread.sleep(150)
        }
        return false
    }

    private fun openStatuses() {
        rule.onNodeWithTag("tab_home").performClick()
        rule.waitUntil(timeoutMillis = 20_000) {
            rule.onAllNodesWithTag("home_friends_open").fetchSemanticsNodes().isNotEmpty()
        }
        // The card is item 2 of the friends list, and a lazy list only composes what is on screen.
        // An earlier run timed out here waiting for a card that existed one scroll below the fold -
        // the screen was right and the check was wrong. Scroll the list to the node instead of
        // waiting for the node to appear on its own.
        //
        // 6:07 on 16 December: the card was on screen and the friends screen still never opened
        // inside 20s, while the same navigation worked for the other test in this class. A tap that
        // lands while the list is still settling is a miss in the harness, not a broken screen, so
        // tap again before calling it a failure - and say what was on screen if it stays closed.
        var opened = false
        for (attempt in 0 until 3) {
            rule.onNodeWithTag("home_friends_open").performScrollTo().performClick()
            if (waitFor("friends_screen", 8_000)) {
                opened = true
                break
            }
        }
        assertTrue(
            "the friends screen did not open after three taps; on screen: " +
                shown("tab_home", "home_friends_open", "friends_screen", "screen_statuses", "statuses_failed"),
            opened,
        )
        rule.onNodeWithTag("friends_screen")
            .performScrollToNode(hasTestTag("friends_open_statuses"))
        rule.onNodeWithTag("friends_open_statuses").performScrollTo().performClick()
        rule.waitUntil(timeoutMillis = 20_000) {
            rule.onAllNodesWithTag("screen_statuses").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun theScreenOpensAndSaysWhatHappenedInsteadOfShowingAnEmptyList() {
        openStatuses()

        // Once loading ends the screen must say something: the trays, my own row, an empty line, or
        // the reason it could not read them. The first version of this assertion only accepted the
        // trays or the failure, so a phone with a session and no statuses - which draws the empty
        // line - failed the test while the screen was behaving exactly as designed. Four states, not
        // two, because four is how many the screen actually has.
        rule.waitUntil(timeoutMillis = 25_000) {
            val settled = rule.onAllNodesWithTag("statuses_loading").fetchSemanticsNodes().isEmpty()
            fun shown(tag: String) = rule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
            settled && (
                shown("statuses_failed") ||
                    shown("status_tray_mine") ||
                    shown("statuses_empty") ||
                    shown("statuses_message")
                )
        }
    }

    @Test
    fun theComposeDialogOpensWithItsTextAndItsPictureChoice() {
        openStatuses()
        rule.onNodeWithTag("statuses_write").performScrollTo().performClick()
        rule.onNodeWithTag("status_text_field").assertExists()
        rule.onNodeWithTag("status_pick_picture").assertExists()
        rule.onNodeWithTag("status_cancel").performClick()
        rule.onNodeWithTag("status_text_field").assertDoesNotExist()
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
