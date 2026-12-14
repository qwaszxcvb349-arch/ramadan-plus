package com.ramadanplus.chat

import com.ramadanplus.data.model.ChatMember
import com.ramadanplus.ui.chat.ChatMentions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * §3.1's two triggers, and the folding that makes an Arabic name findable.
 *
 * The case that matters is the fullwidth ＠: it is what an Arabic keyboard can produce, it looks like
 * an @, and when it was not accepted the list simply never opened - a silent failure a person reads
 * as the mention feature being broken.
 */
class ChatMentionTriggerTest {

    @Test
    fun theLatinAtOpensTheList() {
        assertEquals("", ChatMentions.query("@"))
        assertEquals("اح", ChatMentions.query("سلام @اح"))
        assertEquals("اح", ChatMentions.query("@اح"))
    }

    @Test
    fun theFullwidthAtOpensTheSameList() {
        assertEquals("", ChatMentions.query("\uFF20"))
        assertEquals("اح", ChatMentions.query("سلام \uFF20اح"))
    }

    @Test
    fun anAtInsideAWordIsTextAndNotAMention() {
        assertNull(ChatMentions.query("mail@example"))
        assertNull(ChatMentions.query("سلام"))
        assertNull(ChatMentions.query("سلام @احمد "))
    }

    @Test
    fun aNameWrittenWithAHamzaIsFoundWithoutOne() {
        val members = listOf(
            ChatMember(userId = "u1", name = "أحمد"),
            ChatMember(userId = "u2", name = "فاطمة"),
            ChatMember(userId = "u3", name = "سارة"),
        )
        assertEquals(listOf("u1"), ChatMentions.filter(members, "احمد").map { it.userId })
        assertEquals(listOf("u2"), ChatMentions.filter(members, "فاطمه").map { it.userId })
        // A bare @ keeps everybody, which is what the list has to show before a letter is typed.
        assertEquals(3, ChatMentions.filter(members, "").size)
    }
}
