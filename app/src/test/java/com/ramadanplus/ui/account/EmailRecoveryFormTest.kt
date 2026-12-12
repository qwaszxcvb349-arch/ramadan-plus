package com.ramadanplus.ui.account

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The recovery button is only ready when the three things it needs are there.
 *
 * The screen used to let an empty form through, so a tap sent a request with nothing in it. The
 * rule lives in [recoveryReady] and is checked here, away from the device.
 */
class EmailRecoveryFormTest {

    @Test
    fun nothingTypedIsNotReady() {
        assertFalse(recoveryReady("", "", ""))
    }

    @Test
    fun spacesAreNotSomethingTyped() {
        assertFalse(recoveryReady("   ", " ", "\t"))
    }

    @Test
    fun theEmailAloneIsNotEnough() {
        assertFalse(recoveryReady("ahmed@example.com", "", ""))
        assertFalse(recoveryReady("ahmed@example.com", "1234-5678-9012-3456", ""))
        assertFalse(recoveryReady("ahmed@example.com", "", "كلمة-سر-جديدة"))
    }

    @Test
    fun allThreeFilledIsReady() {
        assertTrue(recoveryReady("ahmed@example.com", "1234-5678-9012-3456", "كلمة-سر-جديدة"))
    }
}
