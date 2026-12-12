package com.ramadanplus.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The account tab's sign-out row: when it is offered, and when it must not be.
 *
 * The rule is small and easy to get wrong in a way nobody notices until it is on a phone: a guest
 * account has no password to forget and nothing to come back to, so ending it would leave the phone
 * with no session and no way in. The server's own word for the account is what decides, not the
 * presence of tokens - every install has tokens, guests included.
 */
class SignOutRuleTest {

    @Test
    fun anEmailAccountThatIsSignedInIsOfferedSignOut() {
        assertTrue(signedInAsEmailAccount(accountType = "email", signedIn = true))
    }

    @Test
    fun aGuestAccountIsNotOfferedSignOut() {
        assertFalse(
            "a guest has nothing to sign back in to",
            signedInAsEmailAccount(accountType = "guest", signedIn = true),
        )
    }

    @Test
    fun anAccountOfAnUnknownKindIsNotOfferedSignOut() {
        assertFalse(
            "the app does not offer to end a session it cannot get back",
            signedInAsEmailAccount(accountType = null, signedIn = true),
        )
    }

    @Test
    fun nothingIsOfferedWhenThereIsNoSession() {
        assertFalse(signedInAsEmailAccount(accountType = "email", signedIn = false))
    }
}
