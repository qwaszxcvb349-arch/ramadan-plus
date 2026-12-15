package com.ramadanplus

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ramadanplus.core.design.RamadanPlusTheme
import com.ramadanplus.data.api.StatusViewer
import com.ramadanplus.data.model.PublicUser
import com.ramadanplus.ui.statuses.SeenBySheet
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * §3.2's seen-by sheet, drawn from the server's own list.
 *
 * The three states are three different facts and the sheet must not blur them: people the server
 * named, nobody having looked, and the server refusing to say. An empty list drawn for a refusal
 * would tell a person nobody saw their status when the truth is that the app was not allowed to ask.
 */
@RunWith(AndroidJUnit4::class)
class SeenBySheetTest {

    @get:Rule
    val rule = createComposeRule()

    private fun person(id: String, name: String) = PublicUser(
        id = id,
        displayName = name,
        username = null,
        avatarUrl = null,
        bio = null,
        level = 1,
        badgesCount = 0,
        isFriend = true,
        friendRequestState = null,
    )

    private fun draw(
        viewers: List<StatusViewer> = emptyList(),
        loading: Boolean = false,
        failed: String? = null,
        more: Boolean = false,
    ) {
        rule.setContent {
            RamadanPlusTheme {
                SeenBySheet(
                    viewers = viewers,
                    loading = loading,
                    failed = failed,
                    more = more,
                    onLoadMore = {},
                    onClose = {},
                )
            }
        }
    }

    @Test
    fun thePeopleTheServerNamedAreTheRows() {
        draw(
            viewers = listOf(
                StatusViewer(person("u3", "منى"), "2026-12-15T06:00:00Z"),
                StatusViewer(person("u4", "خالد"), "2026-12-15T05:30:00Z"),
            ),
        )

        rule.onNodeWithTag("seen_by_header").assertExists()
        rule.onNodeWithTag("seen_by_count").assertExists()
        rule.onNodeWithTag("seen_by_row_u3").assertExists()
        rule.onNodeWithTag("seen_by_row_u4").assertExists()
        rule.onNodeWithText("منى").assertExists()
        rule.onNodeWithText("خالد").assertExists()
        // Nobody invented: two viewers, two rows.
        rule.onAllNodesWithTag("seen_by_empty").assertCountEquals(0)
    }

    @Test
    fun nobodyLookedIsSaidInWordsRatherThanAnEmptySheet() {
        draw(viewers = emptyList(), loading = false)

        rule.onNodeWithTag("seen_by_empty").assertExists()
        rule.onNodeWithText("محدش شاف الحالة دي لسه.").assertExists()
    }

    @Test
    fun aRefusalIsNeverDrawnAsNobodyLooked() {
        draw(viewers = emptyList(), failed = "الحالة دي مش موجودة أو مش بتاعتك.")

        rule.onNodeWithTag("seen_by_failed").assertExists()
        // The empty sentence must not appear: it would be the app's own claim about people.
        rule.onAllNodesWithTag("seen_by_empty").assertCountEquals(0)
    }
}
