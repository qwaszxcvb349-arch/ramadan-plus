package com.ramadanplus

import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.ramadanplus.ui.statuses.StatusStore
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * الحالات on a real device: written, kept, reopened after a restart, and deleted - all without a
 * server, because there is no status endpoint yet. The screen must say that rather than pretend.
 */
@RunWith(AndroidJUnit4::class)
class StatusesScreenTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private val context
        get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Before
    fun clearStatuses() {
        context.getSharedPreferences("statuses", android.content.Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    private fun openStatuses() {
        rule.onNodeWithTag("tab_home").performClick()
        // The home screen composes its blocks as its model answers, so the door is waited for
        // rather than assumed: the first version of this test asked for it immediately and found
        // nothing on a cold start.
        rule.waitUntil(timeoutMillis = 20_000) {
            rule.onAllNodesWithTag("home_friends_open").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithTag("home_friends_open").performScrollTo().performClick()
        rule.waitUntil(timeoutMillis = 20_000) {
            rule.onAllNodesWithTag("friends_open_statuses").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithTag("friends_open_statuses").performScrollTo().performClick()
        rule.waitUntil(timeoutMillis = 20_000) {
            rule.onAllNodesWithTag("screen_statuses").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun aStatusIsWrittenKeptAcrossARestartAndDeleted() {
        val text = "الحمد لله على نعمة رمضان"
        openStatuses()

        rule.onNodeWithTag("status_tray_mine").performClick()
        rule.onNodeWithTag("status_text_field").performTextInput(text)
        rule.onNodeWithTag("status_post").performClick()

        // Written, shown, and honest about not having reached a server.
        rule.onNodeWithText(text).assertExists()
        rule.onNodeWithText("لم تُرفع بعد").assertExists()

        // Kept on the device rather than in the composable: a fresh activity still has it.
        rule.activityRule.scenario.recreate()
        openStatuses()
        rule.onNodeWithText(text).assertExists()

        // Opened as its author and deleted for real.
        rule.onNodeWithTag("status_tray_mine").performClick()
        rule.onNodeWithTag("screen_status_viewer").assertExists()
        rule.onNodeWithTag("status_viewer_text").assertTextContains(text)
        rule.onNodeWithTag("status_delete").performClick()
        rule.onNodeWithTag("screen_statuses").assertExists()
        rule.onNodeWithText(text).assertDoesNotExist()
    }

    @Test
    fun aStatusWrittenYesterdayIsNotShown() {
        val store = StatusStore(context)
        val yesterday = System.currentTimeMillis() - 25L * 60L * 60L * 1000L
        store.add(authorId = "me", authorName = "أنا", text = "حالة قديمة", nowMs = yesterday)
        assertTrue(
            "a status past its day must not be readable back",
            store.load().none { it.text == "حالة قديمة" },
        )

        openStatuses()
        rule.onNodeWithText("حالة قديمة").assertDoesNotExist()
    }
}
