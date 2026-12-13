package com.ramadanplus.data.calls

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The reconnect schedule, held still. A wrong number here is a phone that rings late or a battery that dies. */
class CallBackoffTest {

    @Test
    fun the_schedule_doubles_from_one_second_to_thirty() {
        assertEquals(1_000L, CallBackoff.forAttempt(0))
        assertEquals(2_000L, CallBackoff.forAttempt(1))
        assertEquals(4_000L, CallBackoff.forAttempt(2))
        assertEquals(8_000L, CallBackoff.forAttempt(3))
        assertEquals(16_000L, CallBackoff.forAttempt(4))
        assertEquals(30_000L, CallBackoff.forAttempt(5))
        // Past the cap it stays at the cap instead of overflowing a shift into a negative delay.
        assertEquals(30_000L, CallBackoff.forAttempt(6))
        assertEquals(30_000L, CallBackoff.forAttempt(60))
        assertEquals(30_000L, CallBackoff.forAttempt(Int.MAX_VALUE))
    }

    @Test
    fun a_negative_attempt_is_treated_as_the_first() {
        assertEquals(CallBackoff.forAttempt(0), CallBackoff.forAttempt(-3))
    }

    @Test
    fun jitter_stays_inside_the_spread_and_never_goes_negative() {
        val random = Random(7)
        var sawDifferent = false
        var previous = -1L
        repeat(200) {
            val value = CallBackoff.withJitter(4, random)
            // 16s ± 25% = 12s..20s.
            assertTrue("jitter left the band: $value", value in 12_000L..20_000L)
            if (previous != -1L && value != previous) sawDifferent = true
            previous = value
        }
        // The point of jitter is that two clients do not pick the same millisecond.
        assertTrue("jitter never varied", sawDifferent)
    }

    @Test
    fun jitter_of_the_first_attempt_never_goes_below_half_a_second() {
        val random = Random(1)
        repeat(200) {
            val value = CallBackoff.withJitter(0, random)
            assertTrue("too small: $value", value >= 500L)
        }
    }

    @Test
    fun a_loop_stops_for_no_session_or_after_the_attempt_cap() {
        assertTrue(CallBackoff.shouldRetry(1, hasSession = true, stopping = false))
        assertFalse(CallBackoff.shouldRetry(1, hasSession = false, stopping = false))
        assertFalse(CallBackoff.shouldRetry(1, hasSession = true, stopping = true))
        assertFalse(
            CallBackoff.shouldRetry(
                CallBackoff.MAX_ATTEMPTS_BEFORE_GIVING_UP + 1,
                hasSession = true,
                stopping = false,
            ),
        )
    }
}
