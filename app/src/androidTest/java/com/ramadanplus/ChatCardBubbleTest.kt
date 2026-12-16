package com.ramadanplus

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ramadanplus.core.design.RamadanPlusTheme
import com.ramadanplus.ui.chat.ChatBubble
import com.ramadanplus.ui.chat.ChatBubbleState
import com.ramadanplus.ui.chat.ChatCardBubble
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A greeting card in a chat thread, drawn on a device.
 *
 * The card arrives as a message of type `card` with its design's title in the metadata, and the
 * thread used to draw it as a line of text with «بطاقة تهنئة:» in front of it. This holds the two
 * things that make it a card instead: the design's title is on the screen, and the sender's own line
 * is under it. A card whose design this build does not know still draws the line - the words are
 * what the sender wrote even when the title is missing.
 */
@RunWith(AndroidJUnit4::class)
class ChatCardBubbleTest {

    @get:Rule
    val rule = createComposeRule()

    private fun card(title: String?, line: String) = ChatBubble(
        key = "m1",
        clientId = null,
        body = line,
        deleted = false,
        mine = false,
        senderName = "سارة",
        senderDeleted = false,
        timeLabel = "٩:٤١ ص",
        state = ChatBubbleState.Sent,
        kind = "card",
        cardTitle = title,
    )

    @Test
    fun aCardDrawsItsDesignTitleAndTheSendersLine() {
        rule.setContent {
            RamadanPlusTheme { ChatCardBubble(bubble = card("رمضان كريم", "كل عام وأنت بخير يا أحمد")) }
        }

        rule.onNodeWithTag("chat_card_title_m1").assertExists()
        rule.onNodeWithText("رمضان كريم").assertExists()
        rule.onNodeWithTag("chat_card_line_m1").assertExists()
        rule.onNodeWithText("كل عام وأنت بخير يا أحمد").assertExists()
    }

    @Test
    fun aCardWithNoKnownDesignStillShowsWhatTheSenderWrote() {
        rule.setContent {
            RamadanPlusTheme { ChatCardBubble(bubble = card(null, "مبروك النجاح")) }
        }

        // No title node at all, and the line is still there: nothing is invented to fill the gap.
        rule.onNodeWithTag("chat_card_title_m1").assertDoesNotExist()
        rule.onNodeWithTag("chat_card_line_m1").assertExists()
        rule.onNodeWithText("مبروك النجاح").assertExists()
    }
}
