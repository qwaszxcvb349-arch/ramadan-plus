package com.ramadanplus.ui.onboarding

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The rules the onboarding screens obey, tested without a device.
 *
 * Each case here is one thing a person can do wrong in a number field or a code box, and the answer
 * the screen gives them.
 */
class OnboardingRulesTest {

    private val egypt = PhoneCountries.byIso("EG")!!
    private val saudi = PhoneCountries.byIso("SA")!!

    @Test
    fun anEgyptianNumberIsGroupedThreeThreeFour() {
        assertEquals("104 168 8525", PhoneFormat.display(egypt, "1041688525"))
    }

    @Test
    fun aSaudiNumberIsGroupedTwoThreeFour() {
        assertEquals("50 123 4567", PhoneFormat.display(saudi, "501234567"))
    }

    @Test
    fun pastingAFullInternationalNumberKeepsTheNationalPart() {
        // "+20 104 168 8525" pasted into a field whose country is already Egypt must not become
        // 201041688525 in a ten-digit field.
        assertEquals("1041688525", PhoneFormat.nationalDigits(egypt, "+20 104 168 8525"))
    }

    @Test
    fun theServerOnlyEverSeesE164() {
        assertEquals("+201041688525", PhoneFormat.e164(egypt, "104 168 8525"))
    }

    @Test
    fun aNumberIsCompleteOnlyAtItsCountrysLength() {
        assertFalse(PhoneFormat.isComplete(egypt, "104168852"))
        assertTrue(PhoneFormat.isComplete(egypt, "1041688525"))
    }

    @Test
    fun aNumberLongerThanTheCountryAllowsIsCutAtItsLength() {
        // Ten digits typed into a nine-digit field: the field keeps nine, so a paste cannot leave a
        // number that is one digit too long sitting in the box looking complete.
        assertEquals(9, PhoneFormat.nationalDigits(saudi, "1041688525").length)
        assertTrue(PhoneFormat.isComplete(saudi, "1041688525"))
    }

    @Test
    fun theChipAboveTheCodeReadsLikeANumberAPersonWouldWrite() {
        assertEquals("+20 104 168 8525", PhoneFormat.pretty(egypt, "1041688525"))
    }

    @Test
    fun searchFindsACountryByItsArabicNameEnglishNameOrCode() {
        assertEquals(listOf("EG"), PhoneCountries.search("مصر").map { it.iso })
        assertEquals(listOf("EG"), PhoneCountries.search("egypt").map { it.iso })
        assertEquals(listOf("EG"), PhoneCountries.search("+20").map { it.iso })
        assertTrue(PhoneCountries.search("zzzz").isEmpty())
    }

    @Test
    fun theCodeBoxesTakeSixDigitsAndNoMore() {
        var state = OtpState()
        "1234567".forEach { state = state.withTyped(it) }
        assertEquals("123456", state.digits)
        assertTrue(state.isComplete)
        assertTrue(state.canConfirm)
    }

    @Test
    fun lettersAreNotDigitsAndAreIgnored() {
        val state = OtpState().withTyped('a')
        assertEquals("", state.digits)
    }

    @Test
    fun typingAfterARefusalClearsTheRefusal() {
        // A five-digit code that was refused: the person starts correcting it, and the old message
        // must go as soon as they do. A full six-digit code cannot take another digit at all, which
        // is the other half of the same rule and is covered above.
        val refused = OtpState(digits = "12345").refused("validation_failed")
        assertEquals(OnboardingCopy.OTP_WRONG, refused.errorText)
        assertNull(refused.withTyped('6').errorText)
    }

    @Test
    fun anExpiredCodeSaysItExpiredRatherThanThatItWasWrong() {
        assertEquals(OnboardingCopy.OTP_EXPIRED, OtpState().refused("expired").errorText)
    }

    @Test
    fun aServiceThatCannotSendCodesSaysSoInsteadOfShowingAWrongCode() {
        assertEquals(
            OnboardingCopy.OTP_NOT_CONFIGURED,
            OtpState().refused("not_configured").errorText,
        )
    }

    @Test
    fun theResendWaitsOutItsWindowAndThenOffersItself() {
        var state = OtpState(secondsLeft = 2)
        assertFalse(state.canResend)
        state = state.ticked().ticked()
        assertTrue(state.canResend)
        // It does not go negative while the screen is open.
        assertEquals(0, state.ticked().secondsLeft)
    }

    @Test
    fun aResendRestartsTheWindowAndClearsTheBoxes() {
        val state = OtpState(digits = "123456", secondsLeft = 0).resent()
        assertEquals("", state.digits)
        assertEquals(OtpState.RESEND_AFTER_SECONDS, state.secondsLeft)
        assertTrue(state.sending)
    }

    @Test
    fun usernamesFollowTheRulesThePackageStates() {
        assertNull(UsernameRules.problem("ahmed_95"))
        assertEquals("من ٣ حروف على الأقل.", UsernameRules.problem("ab"))
        assertTrue(UsernameRules.problem("Ahmed")!!.contains("حروف إنجليزي"))
        assertTrue(UsernameRules.problem("ahmed-95")!!.contains("حروف إنجليزي"))
        assertTrue(UsernameRules.problem("a".repeat(21))!!.contains("٢٠"))
    }

    @Test
    fun aUsernameIsSentLowercased() {
        assertEquals("ahmed_95", UsernameRules.normalise("  Ahmed_95 "))
    }

    @Test
    fun theLineUnderTheUsernameFieldFollowsTheState() {
        assertEquals(UsernameStatus.Empty, usernameStatus("", checking = false, available = null))
        assertEquals(UsernameStatus.Invalid, usernameStatus("A", checking = false, available = null))
        assertEquals(UsernameStatus.Checking, usernameStatus("ahmed", checking = true, available = null))
        assertEquals(UsernameStatus.Available, usernameStatus("ahmed", checking = false, available = true))
        assertEquals(UsernameStatus.Taken, usernameStatus("ahmed", checking = false, available = false))
    }
}
