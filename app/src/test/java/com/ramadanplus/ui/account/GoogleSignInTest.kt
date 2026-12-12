package com.ramadanplus.ui.account

import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The two things about Google sign-in that can be wrong without a phone in hand: what the screen says
 * when it fails, and which failure it thinks it got.
 *
 * The reason this matters more than usual: the OAuth consent screen is in Testing with one test user,
 * so for anybody but him Google refuses. If the app answered that with "something went wrong" it would
 * look like a broken app; the wording has to name the real cause and point at the email path, which
 * works for everyone.
 */
class GoogleSignInTest {

    @Test
    fun `every failure has something to say`() {
        GoogleFailure.entries.forEach { failure ->
            assertTrue(
                "$failure has no wording",
                googleFailureText(failure).isNotBlank(),
            )
        }
    }

    @Test
    fun `the testing refusal names the cause and points at the email form`() {
        val text = googleFailureText(GoogleFailure.TESTING_ONLY)
        assertTrue("it must say the app is still in testing", text.contains("اختبار"))
        assertTrue("it must offer the way that works", text.contains("البريد"))
    }

    @Test
    fun `closing the prompt is not reported as a failure`() {
        val text = googleFailureText(GoogleFailure.CANCELLED)
        assertTrue("the wording should say it was cancelled", text.contains("ألغيت"))
        assertFalse("cancelling is not a server refusal", text.contains("السيرفر"))
    }

    @Test
    fun `a closed prompt is classified as cancelled, not as an unknown error`() {
        assertEquals(GoogleFailure.CANCELLED, classifyGoogleFailure(GetCredentialCancellationException()))
    }

    @Test
    fun `no google account on the phone is its own case`() {
        assertEquals(GoogleFailure.NO_ACCOUNT, classifyGoogleFailure(NoCredentialException("none")))
    }

    @Test
    fun `a blocked account is the testing screen, not a network problem`() {
        assertEquals(
            GoogleFailure.TESTING_ONLY,
            classifyGoogleFailure(IllegalStateException("28444: access_blocked")),
        )
    }

    @Test
    fun `a dead connection is named as one`() {
        assertEquals(
            GoogleFailure.NETWORK,
            classifyGoogleFailure(java.io.IOException("network unavailable")),
        )
    }

    @Test
    fun `anything else is unknown rather than invented`() {
        assertEquals(
            GoogleFailure.UNKNOWN,
            classifyGoogleFailure(IllegalArgumentException("something nobody predicted")),
        )
    }
}
