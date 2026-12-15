package com.ramadanplus

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ramadanplus.core.design.RamadanPlusTheme
import com.ramadanplus.ui.statuses.StatusComposerScreen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The audience row on the status composer.
 *
 * §3.2 asks for a privacy line where a person posts, and the server keeps exactly two values for it:
 * friends and nobody. So the test asserts the two that exist and the absence of a third - the spec's
 * «جهات اتصالي باستثناء...» and «مشاركة مع... فقط» need a server that stores those lists, and a chip
 * that cannot save anything would be a control that lies.
 *
 * It also pins the two states a person can actually land in: the value the server confirmed, and the
 * moment before it answers, which must not be drawn as either value.
 */
@RunWith(AndroidJUnit4::class)
class StatusComposerAudienceTest {

    @get:Rule
    val rule = createComposeRule()

    private fun draw(visibility: String?, onChoose: (String) -> Unit) {
        rule.setContent {
            RamadanPlusTheme {
                StatusComposerScreen(
                    busy = false,
                    onClose = {},
                    onPostText = {},
                    visibility = visibility,
                    onChooseVisibility = onChoose,
                )
            }
        }
    }

    @Test
    fun theComposerOffersTheTwoValuesTheServerKeepsAndNoThird() {
        draw("friends") {}

        rule.onNodeWithTag("status_composer_audience").assertExists()
        rule.onNodeWithTag("status_composer_audience_friends").assertExists()
        rule.onNodeWithTag("status_composer_audience_nobody").assertExists()
        // And nothing for the two modes the server cannot store yet: the tags are named here so that
        // the day the except-list and the only-list are built, this test is the one that notices a
        // third chip appearing without the server behind it.
        rule.onAllNodesWithTag("status_composer_audience_except").assertCountEquals(0)
        rule.onAllNodesWithTag("status_composer_audience_only").assertCountEquals(0)
    }

    @Test
    fun tappingTheOtherValueAsksTheServerForIt() {
        val asked = mutableListOf<String>()
        draw("friends") { asked += it }

        rule.onNodeWithTag("status_composer_audience_nobody").performClick()

        assertEquals(listOf("nobody"), asked)
    }

    @Test
    fun theChosenValueIsNotATargetBecauseTappingItWouldChangeNothing() {
        draw("friends") {}

        rule.onNodeWithTag("status_composer_audience_friends").assertIsNotEnabled()
        rule.onNodeWithTag("status_composer_audience_nobody").assertIsEnabled()
    }

    @Test
    fun beforeTheServerAnswersNeitherValueIsDrawnAsChosen() {
        draw(null) {}

        // The unknown marker is the honest state: the row is there, but nothing claims to be the
        // current audience until the server has said what it is.
        rule.onNodeWithTag("status_composer_audience_unknown").assertExists()
    }
}
