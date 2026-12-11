package com.ramadanplus.ui.account

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The username rules the screen applies before it asks the server anything.
 *
 * These exist so a person is told what is wrong while they are typing rather than after a round
 * trip, and so the one thing that would make them unfindable - an empty or malformed name - never
 * reaches the server. The server remains the authority: a name that passes here and is refused there
 * shows its own sentence on the screen.
 */
class UsernameRulesTest {

    @Test
    fun `a plain lowercase name with a digit is accepted`() {
        assertNull(UsernameRules.problem("ahmed_95"))
        assertNull(UsernameRules.problem("sara"))
        assertNull(UsernameRules.problem("a1b"))
    }

    @Test
    fun `an empty name is refused before anything is sent`() {
        assertEquals("اكتب اسم المستخدم", UsernameRules.problem(""))
        assertEquals("اكتب اسم المستخدم", UsernameRules.problem("   "))
    }

    @Test
    fun `the length bounds are the ones the message names`() {
        assertEquals(
            "الاسم لازم يكون 3 حروف على الأقل",
            UsernameRules.problem("ab"),
        )
        assertEquals(
            "الاسم لازم يكون 20 حرف على الأكثر",
            UsernameRules.problem("a".repeat(21)),
        )
        assertNull(UsernameRules.problem("a".repeat(20)))
    }

    @Test
    fun `characters outside lowercase letters, digits and underscore are refused`() {
        assertEquals("حروف إنجليزية صغيرة وأرقام و _ بس", UsernameRules.problem("Ahmed"))
        assertEquals("حروف إنجليزية صغيرة وأرقام و _ بس", UsernameRules.problem("أحمد"))
        assertEquals("حروف إنجليزية صغيرة وأرقام و _ بس", UsernameRules.problem("ah med"))
        assertEquals("حروف إنجليزية صغيرة وأرقام و _ بس", UsernameRules.problem("ah-med"))
    }

    @Test
    fun `a name cannot start with a digit or hold an underscore at either end`() {
        assertEquals("الاسم ما يبدأش برقم", UsernameRules.problem("9ahmed"))
        assertEquals("الاسم ما يبدأش ولا ينتهي بـ _", UsernameRules.problem("_ahmed"))
        assertEquals("الاسم ما يبدأش ولا ينتهي بـ _", UsernameRules.problem("ahmed_"))
    }

    @Test
    fun `the name is sent trimmed and lowercased, never as typed`() {
        assertEquals("ahmed_95", UsernameRules.normalise("  AHMED_95  "))
        assertNull("the normalised form is what the rules judge", UsernameRules.problem(UsernameRules.normalise("  AHMED_95  ")))
    }
}
