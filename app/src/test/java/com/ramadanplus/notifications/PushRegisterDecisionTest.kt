package com.ramadanplus.notifications

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * A registration that did not happen must not read as one that did.
 *
 * The rule: a refusal is retried, and every other answer - a registered address, a build with no
 * channel, a channel that needs no address - is finished. Retrying any of those would ask the same
 * phone the same question and get the same answer.
 */
class PushRegisterDecisionTest {

    @Test
    fun `a registered address is done`() {
        val address = PushAddress(channel = PushChannel.Fcm, value = "token")
        assertEquals(PushRegisterDecision.Next.Done, PushRegisterDecision.next(PushRegistration.Registered(address)))
    }

    @Test
    fun `a refusal is retried`() {
        assertEquals(PushRegisterDecision.Next.Retry, PushRegisterDecision.next(PushRegistration.Failed("رفض")))
    }

    @Test
    fun `no channel is done, because retrying cannot create one`() {
        assertEquals(PushRegisterDecision.Next.Done, PushRegisterDecision.next(PushRegistration.NoChannel))
    }

    @Test
    fun `a channel that needs no address is done`() {
        assertEquals(
            PushRegisterDecision.Next.Done,
            PushRegisterDecision.next(PushRegistration.NotNeeded("polling")),
        )
    }
}
