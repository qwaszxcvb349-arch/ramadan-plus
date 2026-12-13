package com.ramadanplus.core.experiment

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sqrt

/** What one variant's measurement adds up to. */
data class VariantCounts(
    val variant: Variant,
    val exposed: Int,
    val converted: Int,
) {
    init {
        require(exposed >= 0) { "exposed is never negative" }
        require(converted >= 0) { "converted is never negative" }
        require(converted <= exposed) { "a conversion is one of the exposed people, not an extra one" }
    }

    val rate: Double get() = if (exposed == 0) 0.0 else converted.toDouble() / exposed
}

/** What the numbers are allowed to say. */
enum class Verdict {
    /** Not enough people yet: the engine refuses to pick a version. */
    INSUFFICIENT_DATA,

    /** A wins: the change made the metric worse, or did nothing and A is the status quo. */
    A_BETTER,

    /** B wins: the change moved the metric, and the move is larger than the noise. */
    B_BETTER,

    /** Both versions measured the same, within the noise. */
    NO_DIFFERENCE,
}

/**
 * The measurement of one experiment.
 *
 * [p] is the two-sided p-value of a two-proportion z-test, [lift] is B's rate relative to A's. Both
 * are reported whether or not the sample was large enough, because a person reading a half-finished
 * experiment should see the shape of the numbers without being told what they mean.
 */
data class Result(
    val experimentId: String,
    val a: VariantCounts,
    val b: VariantCounts,
    val z: Double,
    val p: Double,
    val lift: Double?,
    val verdict: Verdict,
) {
    val decided: Boolean get() = verdict != Verdict.INSUFFICIENT_DATA

    val winner: Variant?
        get() = when (verdict) {
            Verdict.A_BETTER -> Variant.A
            Verdict.B_BETTER -> Variant.B
            else -> null
        }
}

/**
 * The arithmetic, in one place and in plain Kotlin so a JVM test can hold it still.
 *
 * A two-proportion z-test on the pooled rate, two-sided, at 0.05. That is the simplest test that
 * answers the question the prompt asks - did the second version move the metric, or is the
 * difference small enough to be luck - and it is the one this engine documents rather than a
 * battery of tests nobody reads. It is not a substitute for a power calculation: the sample floor
 * in [Experiment] is what keeps the answer honest, and [Verdict.INSUFFICIENT_DATA] is a real answer
 * that the engine will not turn into a decision.
 */
object TwoProportionTest {

    /** The threshold a verdict has to clear before a version is called better. */
    const val ALPHA: Double = 0.05

    fun run(experiment: Experiment, a: VariantCounts, b: VariantCounts): Result {
        val rateA = a.rate
        val rateB = b.rate
        val lift = if (rateA > 0.0) (rateB - rateA) / rateA else null

        val enough = a.exposed >= experiment.minPerVariant && b.exposed >= experiment.minPerVariant
        val pooled = if (a.exposed + b.exposed == 0) {
            0.0
        } else {
            (a.converted + b.converted).toDouble() / (a.exposed + b.exposed)
        }
        val standardError = sqrt(pooled * (1.0 - pooled) * (1.0 / a.exposed + 1.0 / b.exposed))

        // No spread at all: every exposed person converted, or none did, in both variants. There is
        // no test to run and no difference to find, so the answer is "the same" rather than a
        // division by zero dressed up as certainty.
        if (!enough || standardError == 0.0) {
            val verdict = if (enough) Verdict.NO_DIFFERENCE else Verdict.INSUFFICIENT_DATA
            return Result(
                experimentId = experiment.id,
                a = a,
                b = b,
                z = 0.0,
                p = 1.0,
                lift = lift,
                verdict = verdict,
            )
        }

        val z = (rateB - rateA) / standardError
        val p = 2.0 * (1.0 - normalCdf(abs(z)))
        val verdict = when {
            p >= ALPHA -> Verdict.NO_DIFFERENCE
            rateB > rateA -> Verdict.B_BETTER
            else -> Verdict.A_BETTER
        }
        return Result(
            experimentId = experiment.id,
            a = a,
            b = b,
            z = z,
            p = p,
            lift = lift,
            verdict = verdict,
        )
    }

    /** Standard normal CDF. */
    fun normalCdf(x: Double): Double = 0.5 * (1.0 + erf(x / sqrt(2.0)))

    /**
     * Abramowitz and Stegun 7.1.26, accurate to about 1.5e-7 - far tighter than the two decimal
     * places a p-value is read at, and it needs no library beyond the JDK's own `exp`.
     */
    fun erf(x: Double): Double {
        // The approximation below returns about 1e-9 at zero instead of zero, which would make the
        // normal CDF 0.5000000005. Exact zero here keeps the two-sided p-value of an even result
        // exactly 1.0, and the p-value is what gets compared to a threshold.
        if (x == 0.0) return 0.0
        val sign = if (x < 0.0) -1.0 else 1.0
        val ax = abs(x)
        val t = 1.0 / (1.0 + 0.3275911 * ax)
        val y = 1.0 -
            (((((1.061405429 * t - 1.453152027) * t) + 1.421413741) * t - 0.284496736) * t + 0.254829592) *
            t * exp(-ax * ax)
        return sign * y
    }
}
