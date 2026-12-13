package com.ramadanplus.core.experiment

/**
 * One experiment: what it is for, the two versions it compares, and the sample it needs before a
 * result is allowed to become a decision.
 *
 * The prompt asks for "محرك تجارب: نسختين وقياس ونتيجة وقرار" - two versions, a measurement, a
 * result and a decision - so the model is deliberately that small. There are exactly two variants:
 * [Variant.A] is the control, which is what the app does today, and [Variant.B] is the change.
 *
 * [id] is the identity of the experiment, not a label. It is what the bucketing hash is seeded
 * with, so a person stays in the same variant for as long as the id does not change. When a
 * variant's behaviour changes materially the id changes with it: a new behaviour measured under an
 * old id would fold two experiments into one set of numbers and neither result would be true.
 */
data class Experiment(
    val id: String,
    val nameAr: String,
    val goalAr: String,
    val hypothesisAr: String,
    val metric: Metric,
    val minPerVariant: Int = DEFAULT_MIN_PER_VARIANT,
    val approval: Approval = Approval(),
) {
    init {
        require(id.isNotBlank()) { "an experiment needs an id" }
        require(!id.contains(KEY_SEPARATOR)) { "id may not contain '$KEY_SEPARATOR': the bucket key uses it" }
        require(minPerVariant >= 1) { "minPerVariant starts at 1" }
    }

    companion object {
        /**
         * 30 exposed people per variant is the floor this engine ships with.
         *
         * It is a floor, not a power calculation. Below it a difference of two or three people is
         * indistinguishable from luck, so the engine refuses to decide instead of calling a winner
         * on noise. An experiment that needs a tighter answer raises it in its own definition.
         */
        const val DEFAULT_MIN_PER_VARIANT: Int = 30

        /** The character between experiment id and subject id in the bucket key. */
        const val KEY_SEPARATOR: Char = '|'
    }
}

/** The two versions an experiment compares. [A] is always the control. */
enum class Variant { A, B }

/** What a variant is judged on. One conversion metric per experiment, counted once per subject. */
data class Metric(val id: String, val nameAr: String) {
    init { require(id.isNotBlank()) { "a metric needs an id" } }
}

/** Who the subject is. Real users and developers are held to different rules. */
enum class SubjectKind { DEVELOPER, REAL_USER }

/** Where the owner's answer on an experiment stands. */
enum class ApprovalState { NOT_REQUESTED, REQUESTED, GRANTED, REFUSED }

/**
 * Whether the owner has agreed to the experiment running on real users.
 *
 * The rule the prompt sets - no experiment on real users without approval - is enforced in
 * [ExperimentEngine.assign], not in a comment. Until the state is [ApprovalState.GRANTED] a real
 * user is served the control and nothing about them is recorded, so no real user is measured
 * before the owner has said yes. A [ApprovalState.REFUSED] experiment serves the control to
 * everyone, developers included: the owner said no, and there is nothing left to learn from it.
 */
data class Approval(
    val state: ApprovalState = ApprovalState.NOT_REQUESTED,
    val byAr: String? = null,
    val atMillis: Long = 0L,
) {
    init {
        if (state == ApprovalState.GRANTED) {
            require(!byAr.isNullOrBlank()) { "a grant names who gave it" }
            require(atMillis > 0L) { "a grant carries when it was given" }
        }
        if (state == ApprovalState.REFUSED) {
            require(atMillis > 0L) { "a refusal carries when it was given" }
        }
    }

    /** Real users may only be measured under an explicit grant. */
    val runsOnRealUsers: Boolean get() = state == ApprovalState.GRANTED

    /** A refusal is final for everyone. */
    val refused: Boolean get() = state == ApprovalState.REFUSED

    companion object {
        fun granted(byAr: String, atMillis: Long): Approval =
            Approval(ApprovalState.GRANTED, byAr, atMillis)

        fun requested(atMillis: Long): Approval =
            Approval(ApprovalState.REQUESTED, null, atMillis)

        fun refused(byAr: String, atMillis: Long): Approval =
            Approval(ApprovalState.REFUSED, byAr, atMillis)
    }
}
