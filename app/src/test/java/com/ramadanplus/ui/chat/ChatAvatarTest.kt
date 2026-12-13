package com.ramadanplus.ui.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The initials the chat list draws in place of a picture.
 *
 * The rule that matters: the circle is never blank. A conversation whose title the server did not
 * give a name for still has to show something, and "؟" says "unknown" where an empty circle says
 * "this row is broken".
 */
class ChatAvatarTest {

    @Test
    fun `one word yields its first letter`() {
        assertEquals("س", ChatFormat.initials("سارة"))
    }

    @Test
    fun `a full name yields one letter, not two`() {
        // The disc is 32.dp and the frame draws one letter: two initials sat on top of each other.
        assertEquals("أ", ChatFormat.initials("أحمد محمد"))
        assertEquals("أ", ChatFormat.initials("أحمد محمد علي"))
    }

    @Test
    fun `extra spaces are ignored`() {
        assertEquals("س", ChatFormat.initials("   سارة   "))
        assertEquals("أ", ChatFormat.initials("  أحمد   محمد  "))
    }

    @Test
    fun `an empty or blank name yields the fallback, never a blank circle`() {
        assertEquals("؟", ChatFormat.initials(""))
        assertEquals("؟", ChatFormat.initials("   "))
        assertTrue(ChatFormat.initials("").isNotEmpty())
    }

    @Test
    fun `a group row is labelled as a group and a direct row is not`() {
        assertEquals("مجموعة", ChatFormat.rowKindLabel(true))
        assertNull(ChatFormat.rowKindLabel(false))
    }
}
