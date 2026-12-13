package com.ramadanplus.notifications

/**
 * What a registration outcome means for the work that asked for it.
 *
 * Kept out of the worker so a plain JVM test can read it: only a refusal is worth another attempt.
 * A registered address is done, and the two outcomes that say there was no address to send are done
 * as well - asking the same question of the same phone again would get the same answer.
 */
object PushRegisterDecision {

    enum class Next { Done, Retry }

    fun next(registration: PushRegistration): Next = when (registration) {
        is PushRegistration.Registered -> Next.Done
        is PushRegistration.Failed -> Next.Retry
        PushRegistration.NoChannel, is PushRegistration.NotNeeded -> Next.Done
    }
}
