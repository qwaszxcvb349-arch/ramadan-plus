package com.ramadanplus.data.calls

import kotlin.random.Random

/**
 * How long to wait before the next reconnect.
 *
 * One second, doubling to thirty, and never longer than thirty: a phone that comes back onto a
 * network should be ringing again inside half a minute, and a server that is down should not be
 * hammered by every phone in the world on a tight loop.
 *
 * The schedule is a pure function so it can be held still by a test, and the jitter is a separate
 * step so the test can check the schedule without fighting randomness. Jitter matters in production
 * and not in a test: without it, every client that lost the same socket reconnects on the same
 * millisecond.
 */
object CallBackoff {

    const val FIRST_MILLIS: Long = 1_000L
    const val MAX_MILLIS: Long = 30_000L

    /** The delay before attempt number [attempt], counting the first retry as 1. */
    fun forAttempt(attempt: Int): Long {
        val safe = attempt.coerceAtLeast(0)
        // 1s, 2s, 4s, 8s, 16s, then 30s for ever: a shift past the cap is clamped, not wrapped.
        val shifted = FIRST_MILLIS shl safe.coerceAtMost(5)
        return minOf(MAX_MILLIS, shifted)
    }

    /**
     * The same delay, spread across ±[spread] of itself so a fleet does not reconnect in lockstep.
     *
     * A quarter either way is enough to break the synchronisation and small enough that the cap and
     * the floor still mean what they say.
     */
    fun withJitter(attempt: Int, random: Random = Random.Default, spread: Double = 0.25): Long {
        val base = forAttempt(attempt)
        val delta = (base * spread).toLong().coerceAtLeast(1L)
        val offset = random.nextLong(-delta, delta + 1)
        return (base + offset).coerceIn(FIRST_MILLIS / 2, MAX_MILLIS + delta)
    }

    /**
     * Whether a reconnect is worth attempting at all.
     *
     * There is no session to connect with before sign-in, and no point opening a socket to a URL that
     * does not exist. The loop asks this instead of guessing.
     */
    fun shouldRetry(attempt: Int, hasSession: Boolean, stopping: Boolean): Boolean =
        !stopping && hasSession && attempt <= MAX_ATTEMPTS_BEFORE_GIVING_UP

    /**
     * The attempt count after which a client stops retrying for this run.
     *
     * At the cap that is a retry every thirty seconds for about an hour, which is long enough to
     * cover a flight and short enough that a permanently broken configuration does not keep a radio
     * awake for ever. The caller restarts the loop on the next sign-in or app foreground.
     */
    const val MAX_ATTEMPTS_BEFORE_GIVING_UP: Int = 120
}
