package com.ramadanplus.ui.account

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The checks the email screen makes before it asks the server. */
class EmailAccountRulesTest {

    @Test
    fun aGoodAddressPassesAndIsLowercased() {
        assertNull(EmailAccountRules.emailProblem("Ahmed@Example.COM"))
        assertEquals("ahmed@example.com", EmailAccountRules.normalise("  Ahmed@Example.COM "))
    }

    @Test
    fun theObviousMistakesAreNamedInArabic() {
        assertEquals("اكتب بريدك الإلكتروني", EmailAccountRules.emailProblem(""))
        assertEquals("البريد لازم يحتوي على @", EmailAccountRules.emailProblem("ahmed.example.com"))
        assertEquals("البريد لازم يحتوي على نقطة بعد @", EmailAccountRules.emailProblem("ahmed@example"))
        assertEquals("البريد ما فيهوش مسافات", EmailAccountRules.emailProblem("ah med@example.com"))
    }

    @Test
    fun thePasswordHasAMinimumTheServerAlsoHas() {
        assertEquals("اكتب كلمة السر", EmailAccountRules.passwordProblem(""))
        assertEquals(
            "كلمة السر لازم تكون ${EmailAccountRules.MIN_PASSWORD_LENGTH} حروف على الأقل",
            EmailAccountRules.passwordProblem("1234567"),
        )
        assertNull(EmailAccountRules.passwordProblem("12345678"))
    }

    @Test
    fun theDisplayNameIsRequiredAndNotUnlimited() {
        assertEquals("اكتب الاسم اللي يظهر للناس", EmailAccountRules.displayNameProblem("   "))
        assertNull(EmailAccountRules.displayNameProblem("أحمد"))
        assertEquals("الاسم طويل، خليه ٤٠ حرف على الأكثر", EmailAccountRules.displayNameProblem("ا".repeat(41)))
    }
}
