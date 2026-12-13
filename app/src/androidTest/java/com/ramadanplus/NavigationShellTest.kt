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
            // The bar carries seven destinations now and scrolls by hand, so a tab can be outside
            // the visible strip. A person scrolls to it before tapping; the test does the same rather
            // than clicking a node that is not on screen.
            rule.onNodeWithTag("tab_$route").performScrollTo().performClick()
            rule.waitForIdle()
            rule.onNodeWithTag(root).assertExists()
        }
    }

    /**
     * The prompt asks for the assistant as a floating button, and it now has a screen to open.
     *
     * It used to be asserted absent: at that time there was no assistant screen, and a button that
     * opens nothing is a placeholder. Both of those have changed.
     */
    @Test
    fun theAssistantFloatsOnTheHomeScreenAndOpensItsScreen() {
        rule.onNodeWithTag("fab_assistant").assertExists()
        rule.onNodeWithTag("fab_assistant").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("screen_assistant").assertExists()
    }

    /** Not on the Quran tab: that is where the player bar lives, and the button would sit on it. */
    @Test
    fun theAssistantButtonStaysOffTheQuranTab() {
        rule.onNodeWithTag("tab_quran").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("fab_assistant").assertDoesNotExist()
    }
}
