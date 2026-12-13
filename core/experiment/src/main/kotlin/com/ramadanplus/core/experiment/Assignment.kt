package com.ramadanplus.core.experiment

/** Why a subject got the variant they got. */
enum class AssignmentReason {
    /** Approved, or a developer: the hash decided, and the assignment is measured. */
    BUCKETED,

    /** Not approved for real users: the control was served and nothing was recorded. */
    NOT_APPROVED,

    /** The owner refused the experiment: the control was served and nothing was recorded. */
    REFUSED,
}

/**
 * One subject's variant.
 *
 * [measured] is the line that matters: a control served in place of an experiment is a fallback,
 * not data. Counting it would put people who never took part into the control group and would make
 * the control look better than it is.
 */
data class Assignment(
    val experimentId: String,
    val subjectId: String,
    val variant: Variant,
    val reason: AssignmentReason,
) {
    val measured: Boolean get() = reason == AssignmentReason.BUCKETED
}

/**
 * The bucketing rule, written once so it can be tested and never re-implemented.
 *
 * The variant is a function of the experiment id and the subject id and nothing else: no random
 * number, no install id, no clock. So the same person is in the same variant on every launch, after
 * a reinstall, and on a second device that carries the same account - which is what "two versions"
 * has to mean for the measurement to be about the versions rather than about who got which.
 *
 * The hash is FNV-1a 64 with a final avalanche step, written out here instead of taken from the
 * JDK. Two reasons, both practical: `String.hashCode` is stable but its low bits are weak, and a
 * bucketing rule that a platform upgrade can change is not a bucketing rule. FNV-1a's own low bits
 * are weak in the same way - they are dominated by the last byte folded in - so the value is run
 * through the MurmurHash3 64-bit finalizer before it is taken modulo the bucket count.
 */
object Bucketing {

    const val BUCKETS: Int = 10_000
    const val SPLIT: Int = BUCKETS / 2

    private const val FNV_OFFSET_BASIS: Long = -0x340d631b7bdddcdbL // 14695981039346656037
    private const val FNV_PRIME: Long = 0x100000001b3L // 1099511628211

    /** The variant for this subject in this experiment. A is the control. */
    fun variantFor(experimentId: String, subjectId: String): Variant =
        if (bucket(experimentId, subjectId) < SPLIT) Variant.A else Variant.B

    /** 0 until [BUCKETS]. Exposed for the tests: the balance check counts buckets, not variants. */
    fun bucket(experimentId: String, subjectId: String): Int {
        require(experimentId.isNotBlank()) { "an experiment id is required" }
        require(subjectId.isNotBlank()) { "a subject id is required" }
        val key = "$experimentId${Experiment.KEY_SEPARATOR}$subjectId"
        return Math.floorMod(avalanche(fnv1a64(key)), BUCKETS.toLong()).toInt()
    }

    fun fnv1a64(text: String): Long {
        var hash = FNV_OFFSET_BASIS
        for (byte in text.encodeToByteArray()) {
            hash = hash xor (byte.toLong() and 0xFF)
            hash *= FNV_PRIME
        }
        return hash
    }

    /** MurmurHash3's 64-bit finalizer: spreads the low bits so the modulo is not biased. */
    fun avalanche(value: Long): Long {
        var z = value
        z = (z xor (z ushr 33)) * -0xae502812aa7333L
        z = (z xor (z ushr 33)) * -0x3b314601e57a13adL
        return z xor (z ushr 33)
    }
}
