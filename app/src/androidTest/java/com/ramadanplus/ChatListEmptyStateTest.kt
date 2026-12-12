package com.ramadanplus

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ramadanplus.core.design.RamadanPlusTheme
import com.ramadanplus.ui.chat.ChatFormat
import com.ramadanplus.ui.chat.ChatListContent
import com.ramadanplus.ui.chat.ChatListUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The empty conversation list on a real device.
 *
 * The server decides when the list is empty, so this draws the state itself rather than waiting for
 * an account with no conversations - which is the only way to see the state on a test phone. What it
 * asserts is the thing the 0.8 screenshot showed missing: an empty list that describes how
 * conversations start must also open the door it describes.
 */
@RunWith(AndroidJUnit4::class)
class ChatListEmptyStateTest {

    @get:Rule
    val rule = createComposeRule()

    @Test
    fun theEmptyListOffersTheFriendsScreen() {
        var opened = 0
        rule.setContent {
            RamadanPlusTheme {
                ChatListContent(
                    state = ChatListUiState.Empty,
                    onOpenThread = {},
                    onRetry = {},
                    onOpenFriends = { opened += 1 },
                )
            }
        }

        rule.onNodeWithTag("chat_list_empty").assertExists()
        rule.onNodeWithText(ChatFormat.EMPTY_LIST_TITLE).assertExists()
        rule.onNodeWithTag("chat_list_open_friends").assertExists().performClick()
        assertEquals("the empty state must open the friends screen", 1, opened)
    }
}
