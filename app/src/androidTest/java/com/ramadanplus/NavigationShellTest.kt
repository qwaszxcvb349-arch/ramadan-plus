package com.ramadanplus

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Real instrumented checks on an Android device/emulator: the shell renders, the five
 * tabs exist, and switching tabs actually swaps the screen.
 */
@RunWith(AndroidJUnit4::class)
class NavigationShellTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    @Test
    fun homeScreenIsTheStartDestination() {
        rule.onNodeWithTag("screen_home").assertExists()
    }

    @Test
    fun allFiveTabsExist() {
        listOf("home", "quran", "worship", "challenges", "account").forEach { route ->
            rule.onNodeWithTag("tab_$route").assertExists()
        }
    }

    @Test
    fun tappingEachTabOpensItsScreen() {
        // The worship tab opens the prayer times and the challenges tab opens the worship loop, so
        // both roots are the screen's own tag rather than screen_worship / screen_challenges.
        val rootFor = mapOf(
            "quran" to "screen_quran",
            "worship" to "screen_prayer_times",
            "challenges" to "screen_deeds",
            "account" to "screen_account",
            "home" to "screen_home",
        )
        rootFor.forEach { (route, root) ->
            // Every slot shares the bar's width equally, so all of them are on screen; the test taps
            // the node it asserts on, with no scroll in between to hide a slot that fell off the edge.
            rule.onNodeWithTag("tab_$route").performClick()
            rule.waitForIdle()
            rule.onNodeWithTag(root).assertExists()
        }
    }

    /**
     * Nothing floats over the content, and the assistant is still reachable.
     *
     * It used to be a disc in the bottom corner, drawn by the scaffold, sitting on top of whatever
     * card was under it. The approved design has no floating assistant, so the button is gone from
     * every screen and the assistant keeps its own row on the account tab. Both halves are asserted:
     * a removed control that silently took the feature with it would be the worse bug.
     */
    @Test
    fun nothingFloatsOverTheContentAndTheAssistantIsReachedFromTheAccountTab() {
        rule.onNodeWithTag("fab_assistant").assertDoesNotExist()
        rule.onNodeWithTag("tab_account").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("fab_assistant").assertDoesNotExist()
        rule.onNodeWithTag("account_row_assistant").performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("screen_assistant").assertExists()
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
