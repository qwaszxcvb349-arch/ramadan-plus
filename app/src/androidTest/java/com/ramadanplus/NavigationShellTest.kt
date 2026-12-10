package com.ramadanplus

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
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
        // The worship tab now opens the prayer times, so its root tag is the screen's own rather
        // than screen_worship. The rest still carry one tag per destination.
        val rootFor = mapOf(
            "quran" to "screen_quran",
            "worship" to "screen_prayer_times",
            "challenges" to "screen_challenges",
            "account" to "screen_account",
            "home" to "screen_home",
        )
        rootFor.forEach { (route, root) ->
            rule.onNodeWithTag("tab_$route").performClick()
            rule.waitForIdle()
            rule.onNodeWithTag(root).assertExists()
        }
    }

    // The assistant button is hidden until Phase 14 gives it something to do: a button that
    // does nothing is a placeholder, and it used to cover the reader's playback controls.
    @Test
    fun theAssistantButtonIsHiddenUntilItHasSomethingToDo() {
        rule.onNodeWithTag("fab_assistant").assertDoesNotExist()
    }
}
