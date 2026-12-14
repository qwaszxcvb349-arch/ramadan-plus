package com.ramadanplus

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The mode switch, asserted by tags rather than by a picture.
 *
 * This exists because the first real phone test of the mode was a person tapping «واتساب» and seeing
 * nothing change, and a screenshot could not say why: a silent no-op and a mode that renders
 * identically both look like "nothing happened". These cases fail the run when the tap does nothing,
 * and each failure names the condition that was false.
 *
 * The rule for every case here: assert what the shell can legitimately show. A WhatsApp tab may land
 * on a screen that is still loading or empty - the chat list with no conversations is still the chat
 * list - so the assertions are on the bar's own tags and on the destination tags, never on content.
 */
@RunWith(AndroidJUnit4::class)
class ModeSwitchTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private val messagingBar = listOf(
        "wa_tab_updates",
        "wa_tab_calls",
        "wa_tab_contacts",
        "wa_tab_chats",
        "wa_tab_you",
        "wa_exit",
    )

    @org.junit.After
    fun leaveTheMode() {
        com.ramadanplus.ui.nav.AppModeStore.write(
            androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext,
            com.ramadanplus.ui.nav.AppMode.Religious,
        )
    }

    @Test
    fun theReligiousBarCarriesTheModeDoor() {
        // The door has to be on screen: a slot outside the screen edge is a destination that does
        // not exist, which is exactly how the mode was unreachable on 0.17.
        rule.onNodeWithTag("tab_whatsapp").assertIsDisplayed()
    }

    @Test
    fun tappingTheDoorShowsTheMessagingBar() {
        rule.onNodeWithTag("tab_whatsapp").performClick()
        rule.waitForIdle()
        messagingBar.forEach { tag ->
            rule.onNodeWithTag(tag).assertExists()
        }
        // And the religious bar is gone: the swap is a swap, not an addition.
        rule.onNodeWithTag("tab_home").assertDoesNotExist()
    }

    @Test
    fun theModeLandsOnTheChatsTab() {
        rule.onNodeWithTag("tab_whatsapp").performClick()
        rule.waitForIdle()
        // A guest session is not an account, so on a test phone with no phone account the door opens
        // the signup flow, not a conversation list. Before 14 December it opened the list for a
        // guest, and the walk photographed «لا محادثات بعد» on a phone that had never signed in.
        // With a phone account the same tap lands on the chats tab, which the walk proves on a
        // device; this test asserts the rule that holds without one.
        // The door opens on the number field itself: signing in and creating an account are the
        // same action here, because the number is the account.
        rule.onNodeWithTag("phone_field").assertExists()
        rule.onNodeWithTag("screen_chat_list").assertDoesNotExist()
    }

    @Test
    fun exitReturnsToTheReligiousSide() {
        rule.onNodeWithTag("tab_whatsapp").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("wa_exit").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("tab_home").assertExists()
        rule.onNodeWithTag("wa_tab_chats").assertDoesNotExist()
    }

    @Test
    fun eachMessagingTabOpensItsOwnScreen() {
        rule.onNodeWithTag("tab_whatsapp").performClick()
        rule.waitForIdle()
        // The root tag each tab is expected to draw. A screen that reports its own failure still
        // draws its root, so a refused request does not read as a broken tab.
        val rootFor = mapOf(
            "wa_tab_chats" to "screen_chat_list",
            "wa_tab_calls" to "screen_calls",
            "wa_tab_contacts" to "contacts_list",
            // حسابي was rebuilt on 14 December and its root tag is now screen_mode_you
            // (ModeYouScreen.kt:96). This test went on expecting the old screen_account and failed
            // inside a green job, because the gate read the runner's exit code instead of its
            // summary. The tab still opens its own screen; the tag is the one the screen draws.
            "wa_tab_you" to "screen_mode_you",
        )
        rootFor.forEach { (tab, root) ->
            rule.onNodeWithTag(tab).performClick()
            rule.waitForIdle()
            rule.onNodeWithTag(root).assertExists()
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
