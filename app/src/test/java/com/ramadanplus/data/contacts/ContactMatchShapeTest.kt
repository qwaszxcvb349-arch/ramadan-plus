package com.ramadanplus.data.contacts

import com.ramadanplus.data.api.ContactMatch
import com.ramadanplus.data.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * `POST /contacts/match` parsed from the answer the live service actually sends.
 *
 * The body below is the shape main read off the deployed route on 14 December (backend commit
 * c7cf3b7): matches echo the phone exactly, a number nobody owns is absent rather than null, a
 * blocked pair and a suspended account are absent too, and a bad entry comes back in `rejected` by
 * its index while the rest of the call still answers. The test pins those rules, not a reading of a
 * document: if the route's shape changes, this fails rather than the tab quietly showing nobody.
 */
class ContactMatchShapeTest {

    private val live = """
        {
          "checked": 3,
          "matched": 1,
          "matches": [
            {"phone":"+201012345678","user_id":"usr_1","display_name":"أحمد","is_self":false,"is_friend":true}
          ],
          "rejected": [{"index":2,"reason":"not_e164"}],
          "rejected_count": 1
        }
    """.trimIndent()

    @Test
    fun `the answer is read as the route sends it`() {
        val match = ContactMatch.read(Json.parse(live))
        assertEquals(3, match.checked)
        assertEquals(1, match.matches.size)
        val one = match.matches.first()
        assertEquals("+201012345678", one.phone)
        assertEquals("usr_1", one.userId)
        assertEquals("أحمد", one.displayName)
        assertFalse(one.isSelf)
        assertTrue(one.isFriend)
        assertEquals(1, match.rejected.size)
        assertEquals(2, match.rejected.first().index)
        assertEquals("not_e164", match.rejected.first().reason)
    }

    @Test
    fun `a number nobody owns is absent and never an error`() {
        val none = ContactMatch.read(Json.parse("""{"checked":1,"matched":0,"matches":[],"rejected":[],"rejected_count":0}"""))
        assertEquals(0, none.matches.size)
        assertEquals(1, none.checked)
        assertTrue("absence is the only answer for an unknown, blocked or suspended number", none.rejected.isEmpty())
    }

    @Test
    fun `a match without a user id is dropped rather than shown as a person`() {
        val broken = ContactMatch.read(
            Json.parse("""{"checked":1,"matches":[{"phone":"+201012345678"}],"rejected":[]}"""),
        )
        assertTrue("a phone with no user id cannot open a conversation", broken.matches.isEmpty())
    }
}
