package com.ramadanplus.core.experiment

/** What happened, in order, and never rewritten. */
enum class AuditKind { ASSIGNED, EXPOSED, CONVERTED, DECIDED, RESTORED }

/**
 * One line of the audit trail.
 *
 * The prompt asks for a decision, and a decision without a trail is an opinion. Every assignment,
 * exposure, conversion and decision lands here with the time it happened, so the numbers a result
 * is computed from can be walked back to the people they came from.
 */
data class AuditEntry(
    val atMillis: Long,
    val kind: AuditKind,
    val experimentId: String,
    val subjectId: String,
    val variant: Variant?,
    val noteAr: String,
)

/**
 * The decision, once it is made.
 *
 * It is stored with the result it was made from, not only the verdict, because the question six
 * weeks later is "why did we ship B" and the answer is the counts and the p-value, not the word
 * "B_BETTER".
 */
data class Decision(
    val experimentId: String,
    val verdict: Verdict,
    val winner: Variant?,
    val result: Result,
    val atMillis: Long,
    val noteAr: String,
)

/** One subject's row, in a form that can be written down and read back. */
data class RowState(
    val experimentId: String,
    val subjectId: String,
    val variant: Variant,
    val exposed: Boolean,
    val converted: Boolean,
)

/** Everything the engine holds. Persistence is the app's job; this is the shape it writes. */
data class Snapshot(
    val rows: List<RowState>,
    val decisions: List<Decision>,
)

/**
 * The engine: assignment, measurement, result, decision, and the audit trail behind all four.
 *
 * It holds no Android types, opens no socket and writes no file. Every rule the prompt names is a
 * line in this class rather than a convention:
 *
 *  - nothing runs on real users before the owner's grant ([assign]);
 *  - a refusal stops the experiment for everyone ([assign]);
 *  - an assignment is sticky: the same person keeps their variant ([assign]);
 *  - a conversion counts once, and only for someone who was actually exposed ([convert]);
 *  - a result is not a decision until the sample clears the floor ([decide]);
 *  - a decision is made once and then never rewritten ([decide]).
 *
 * [clock] is injected so a test can hold the times still, and so the times in the audit trail are
 * the app's own clock rather than a second one invented here.
 */
class ExperimentEngine(private val clock: () -> Long = { System.currentTimeMillis() }) {

    private data class Row(
        val experimentId: String,
        val subjectId: String,
        val variant: Variant,
        var exposed: Boolean = false,
        var converted: Boolean = false,
    )

    private val rows = LinkedHashMap<String, Row>()
    private val trail = mutableListOf<AuditEntry>()
    private val decisions = LinkedHashMap<String, Decision>()

    /**
     * The variant for this subject, and whether it counts.
     *
     * The order of the checks is the rule: a refusal is checked first and serves the control to
     * everybody; then a real user without a grant; only then is the hash consulted. A person
     * turned away by either check is not recorded at all, so an experiment that was refused and
     * later approved does not start with a control group full of people who were never in it.
     */
    fun assign(experiment: Experiment, subjectId: String, kind: SubjectKind): Assignment {
        require(subjectId.isNotBlank()) { "a subject id is required" }

        if (experiment.approval.refused) {
            return Assignment(experiment.id, subjectId, Variant.A, AssignmentReason.REFUSED)
        }
        if (kind == SubjectKind.REAL_USER && !experiment.approval.runsOnRealUsers) {
            return Assignment(experiment.id, subjectId, Variant.A, AssignmentReason.NOT_APPROVED)
        }

        val key = key(experiment.id, subjectId)
        val existing = rows[key]
        if (existing != null) {
            return Assignment(experiment.id, subjectId, existing.variant, AssignmentReason.BUCKETED)
        }

        val variant = Bucketing.variantFor(experiment.id, subjectId)
        rows[key] = Row(experiment.id, subjectId, variant)
        record(AuditKind.ASSIGNED, experiment.id, subjectId, variant, "")
        return Assignment(experiment.id, subjectId, variant, AssignmentReason.BUCKETED)
    }

    /** True the first time this subject is shown their variant. Later calls change nothing. */
    fun expose(experiment: Experiment, subjectId: String): Boolean {
        val row = rows[key(experiment.id, subjectId)] ?: return false
        if (row.exposed) return false
        row.exposed = true
        record(AuditKind.EXPOSED, experiment.id, subjectId, row.variant, "")
        return true
    }

    /**
     * True the first time this subject converts. A second call is not an error - the same tap can
     * arrive twice - but it is not a second conversion, and it does not move the numbers.
     *
     * A conversion for someone who was never exposed is refused: it would credit a variant for a
     * person who never saw it.
     */
    fun convert(experiment: Experiment, subjectId: String): Boolean {
        val row = rows[key(experiment.id, subjectId)] ?: return false
        if (!row.exposed || row.converted) return false
        row.converted = true
        record(AuditKind.CONVERTED, experiment.id, subjectId, row.variant, "")
        return true
    }

    /** The measurement so far. Always answerable, whether or not it is enough to decide on. */
    fun result(experiment: Experiment): Result {
        var aExposed = 0
        var aConverted = 0
        var bExposed = 0
        var bConverted = 0
        for (row in rows.values) {
            if (row.experimentId != experiment.id || !row.exposed) continue
            when (row.variant) {
                Variant.A -> {
                    aExposed++
                    if (row.converted) aConverted++
                }
                Variant.B -> {
                    bExposed++
                    if (row.converted) bConverted++
                }
            }
        }
        return TwoProportionTest.run(
            experiment = experiment,
            a = VariantCounts(Variant.A, aExposed, aConverted),
            b = VariantCounts(Variant.B, bExposed, bConverted),
        )
    }

    /**
     * Turn the measurement into the decision the prompt asks for.
     *
     * Refuses twice, and both refusals are the point: a decision on too few people is not a
     * decision, and a second decision on the same experiment would rewrite the first one. The
     * decision that was made stays readable in [decision] with the result behind it.
     */
    fun decide(experiment: Experiment, noteAr: String): Decision {
        check(!decisions.containsKey(experiment.id)) {
            "experiment ${experiment.id} already has a decision; a decision is not rewritten"
        }
        val result = result(experiment)
        check(result.decided) {
            "experiment ${experiment.id} has ${result.a.exposed} exposed in A and ${result.b.exposed} in B, " +
                "under the floor of ${experiment.minPerVariant} per variant; there is nothing to decide yet"
        }
        val decision = Decision(
            experimentId = experiment.id,
            verdict = result.verdict,
            winner = result.winner,
            result = result,
            atMillis = clock(),
            noteAr = noteAr,
        )
        decisions[experiment.id] = decision
        record(AuditKind.DECIDED, experiment.id, "", result.winner, noteAr)
        return decision
    }

    fun decision(experimentId: String): Decision? = decisions[experimentId]

    /** The trail, oldest first. A copy: the engine's history is not something a caller edits. */
    fun auditLog(): List<AuditEntry> = trail.toList()

    fun snapshot(): Snapshot = Snapshot(
        rows = rows.values.map { RowState(it.experimentId, it.subjectId, it.variant, it.exposed, it.converted) },
        decisions = decisions.values.toList(),
    )

    /**
     * Read a snapshot back. The trail records the restore rather than pretending the rows were
     * always in memory: after a restart, "when did this person get variant B" is still answerable
     * from the file that was written, and the engine says out loud that it reloaded.
     */
    fun restore(snapshot: Snapshot) {
        rows.clear()
        for (state in snapshot.rows) {
            require(!state.converted || state.exposed) {
                "row ${state.experimentId}/${state.subjectId} converts without being exposed"
            }
            rows[key(state.experimentId, state.subjectId)] =
                Row(state.experimentId, state.subjectId, state.variant, state.exposed, state.converted)
        }
        decisions.clear()
        for (decision in snapshot.decisions) {
            decisions[decision.experimentId] = decision
        }
        record(AuditKind.RESTORED, "", "", null, "restored ${snapshot.rows.size} rows")
    }

    private fun record(
        kind: AuditKind,
        experimentId: String,
        subjectId: String,
        variant: Variant?,
        noteAr: String,
    ) {
        trail += AuditEntry(clock(), kind, experimentId, subjectId, variant, noteAr)
    }

    private fun key(experimentId: String, subjectId: String): String =
        "$experimentId${Experiment.KEY_SEPARATOR}$subjectId"
}
