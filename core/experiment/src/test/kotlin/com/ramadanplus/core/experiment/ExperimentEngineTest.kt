package com.ramadanplus.core.experiment

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The engine's rules, one test per rule the prompt names. Each test states the rule in its name, so
 * a failure reads as the rule that broke rather than as a method that threw.
 */
class ExperimentEngineTest {

    private fun experiment(
        id: String = "home_order",
        approval: Approval = Approval.granted(byAr = "أحمد", atMillis = 1_000L),
        minPerVariant: Int = 3,
    ) = Experiment(
        id = id,
        nameAr = "ترتيب كروت الرئيسية",
        goalAr = "زيادة عدد من يفتح المصحف من الرئيسية",
        hypothesisAr = "الترتيب الجديد يجعل الفتح أسرع",
        metric = Metric("quran_open", "فتح المصحف"),
        minPerVariant = minPerVariant,
        approval = approval,
    )

    /** A ticking clock, so every audit line has its own time and no test depends on the wall clock. */
    private fun engine(startMillis: Long = 1_000L): ExperimentEngine {
        var now = startMillis
        return ExperimentEngine { now++ }
    }

    /** [count] subject ids that the real bucketing puts in [variant]. */
    private fun subjects(experimentId: String, variant: Variant, count: Int): List<String> {
        val found = mutableListOf<String>()
        var i = 0
        while (found.size < count) {
            val id = "subject-$i"
            if (Bucketing.variantFor(experimentId, id) == variant) found += id
            i++
            check(i < 200_000) { "the bucketing never put anyone in $variant" }
        }
        return found
    }

    // --- the approval gate ----------------------------------------------------------------

    @Test
    fun `a real user without a grant is served the control and nothing is recorded`() {
        val pending = experiment(approval = Approval.requested(1_000L))
        val engine = engine()

        val assignment = engine.assign(pending, "user-1", SubjectKind.REAL_USER)

        assertEquals(Variant.A, assignment.variant)
        assertEquals(AssignmentReason.NOT_APPROVED, assignment.reason)
        assertFalse(assignment.measured)
        val result = engine.result(pending)
        assertEquals(0, result.a.exposed)
        assertEquals(0, result.b.exposed)
        assertTrue("nothing should have been written to the trail", engine.auditLog().isEmpty())
    }

    @Test
    fun `a developer may be measured before the owner has answered`() {
        val pending = experiment(approval = Approval.requested(1_000L))
        val engine = engine()

        val assignment = engine.assign(pending, "dev-1", SubjectKind.DEVELOPER)

        assertEquals(AssignmentReason.BUCKETED, assignment.reason)
        assertTrue(assignment.measured)
        assertEquals(Bucketing.variantFor(pending.id, "dev-1"), assignment.variant)
    }

    @Test
    fun `a refusal stops the experiment for developers too`() {
        val refused = experiment(approval = Approval.refused(byAr = "أحمد", atMillis = 1_000L))
        val engine = engine()

        val assignment = engine.assign(refused, "dev-1", SubjectKind.DEVELOPER)

        assertEquals(Variant.A, assignment.variant)
        assertEquals(AssignmentReason.REFUSED, assignment.reason)
        assertFalse(assignment.measured)
        assertEquals(0, engine.result(refused).a.exposed)
    }

    @Test
    fun `a grant turns the same person into a measured assignment, and the earlier refusal left no row`() {
        val pending = experiment(approval = Approval.requested(1_000L))
        val engine = engine()
        engine.assign(pending, "user-9", SubjectKind.REAL_USER)

        val granted = pending.copy(approval = Approval.granted(byAr = "أحمد", atMillis = 2_000L))
        val after = engine.assign(granted, "user-9", SubjectKind.REAL_USER)

        assertEquals(AssignmentReason.BUCKETED, after.reason)
        assertEquals(Bucketing.variantFor(granted.id, "user-9"), after.variant)
        assertEquals(1, engine.auditLog().count { it.kind == AuditKind.ASSIGNED })
    }

    // --- stickiness and measurement -------------------------------------------------------

    @Test
    fun `an assignment is sticky and written once`() {
        val exp = experiment()
        val engine = engine()

        val first = engine.assign(exp, "user-3", SubjectKind.REAL_USER)
        repeat(10) {
            assertEquals(first.variant, engine.assign(exp, "user-3", SubjectKind.REAL_USER).variant)
        }
        assertEquals(1, engine.auditLog().count { it.kind == AuditKind.ASSIGNED })
    }

    @Test
    fun `exposure is recorded once`() {
        val exp = experiment()
        val engine = engine()
        engine.assign(exp, "user-4", SubjectKind.REAL_USER)

        assertTrue(engine.expose(exp, "user-4"))
        assertFalse("a second exposure is not a second person", engine.expose(exp, "user-4"))
        assertFalse("an unknown subject cannot be exposed", engine.expose(exp, "nobody"))
    }

    @Test
    fun `a conversion for someone who was never exposed is refused`() {
        val exp = experiment()
        val engine = engine()
        engine.assign(exp, "user-5", SubjectKind.REAL_USER)

        assertFalse(engine.convert(exp, "user-5"))
        assertFalse(engine.convert(exp, "never-assigned"))
        val result = engine.result(exp)
        assertEquals(0, result.a.converted + result.b.converted)
    }

    @Test
    fun `a conversion counts once however many times the tap arrives`() {
        val exp = experiment()
        val engine = engine()
        engine.assign(exp, "user-6", SubjectKind.REAL_USER)
        engine.expose(exp, "user-6")

        assertTrue(engine.convert(exp, "user-6"))
        assertFalse(engine.convert(exp, "user-6"))

        val result = engine.result(exp)
        assertEquals(1, result.a.converted + result.b.converted)
        assertEquals(1, engine.auditLog().count { it.kind == AuditKind.CONVERTED })
    }

    @Test
    fun `the result counts only people who were exposed`() {
        val exp = experiment()
        val engine = engine()
        val exposed = subjects(exp.id, Variant.B, 4)
        exposed.forEach { engine.assign(exp, it, SubjectKind.REAL_USER) }
        // Two more assigned and never shown the variant: they are not part of the measurement.
        subjects(exp.id, Variant.A, 2).forEach { engine.assign(exp, it, SubjectKind.REAL_USER) }
        exposed.forEach { engine.expose(exp, it) }
        exposed.forEach { engine.convert(exp, it) }

        val result = engine.result(exp)
        assertEquals(0, result.a.exposed)
        assertEquals(4, result.b.exposed)
        assertEquals(4, result.b.converted)
        assertEquals(1.0, result.b.rate, 1e-12)
    }

    // --- the decision ---------------------------------------------------------------------

    @Test
    fun `a decision below the sample floor is refused`() {
        val exp = experiment(minPerVariant = 30)
        val engine = engine()
        subjects(exp.id, Variant.A, 5).forEach {
            engine.assign(exp, it, SubjectKind.REAL_USER); engine.expose(exp, it); engine.convert(exp, it)
        }
        subjects(exp.id, Variant.B, 5).forEach {
            engine.assign(exp, it, SubjectKind.REAL_USER); engine.expose(exp, it)
        }

        val thrown = assertThrows(IllegalStateException::class.java) { engine.decide(exp, "قرار") }
        assertTrue("message was: ${thrown.message}", thrown.message!!.contains("nothing to decide"))
        assertNull(engine.decision(exp.id))
    }

    @Test
    fun `a decision carries the numbers it was made from and the note`() {
        val exp = experiment(minPerVariant = 30)
        val engine = engine()
        val aSubjects = subjects(exp.id, Variant.A, 100)
        val bSubjects = subjects(exp.id, Variant.B, 100)
        aSubjects.forEach { engine.assign(exp, it, SubjectKind.REAL_USER); engine.expose(exp, it) }
        bSubjects.forEach { engine.assign(exp, it, SubjectKind.REAL_USER); engine.expose(exp, it) }
        aSubjects.take(10).forEach { engine.convert(exp, it) }
        bSubjects.take(40).forEach { engine.convert(exp, it) }

        val decision = engine.decide(exp, "ننشر ترتيب ب")

        assertEquals(Verdict.B_BETTER, decision.verdict)
        assertEquals(Variant.B, decision.winner)
        assertEquals("ننشر ترتيب ب", decision.noteAr)
        assertEquals(100, decision.result.a.exposed)
        assertEquals(40, decision.result.b.converted)
        assertTrue("p was ${decision.result.p}", decision.result.p < 0.01)
        assertEquals(decision, engine.decision(exp.id))
        assertTrue(decision.atMillis > 0L)
    }

    @Test
    fun `a decision is not rewritten`() {
        val exp = experiment(minPerVariant = 30)
        val engine = engine()
        val aSubjects = subjects(exp.id, Variant.A, 40)
        val bSubjects = subjects(exp.id, Variant.B, 40)
        aSubjects.forEach { engine.assign(exp, it, SubjectKind.REAL_USER); engine.expose(exp, it) }
        bSubjects.forEach { engine.assign(exp, it, SubjectKind.REAL_USER); engine.expose(exp, it) }
        aSubjects.take(2).forEach { engine.convert(exp, it) }
        bSubjects.take(20).forEach { engine.convert(exp, it) }

        val first = engine.decide(exp, "الأول")
        val thrown = assertThrows(IllegalStateException::class.java) { engine.decide(exp, "الثاني") }

        assertTrue(thrown.message!!.contains("not rewritten"))
        assertEquals(first, engine.decision(exp.id))
        assertEquals("الأول", engine.decision(exp.id)!!.noteAr)
    }

    // --- the trail ------------------------------------------------------------------------

    @Test
    fun `the audit trail only grows and keeps its order`() {
        val exp = experiment()
        val engine = engine()
        engine.assign(exp, "user-7", SubjectKind.REAL_USER)
        val before = engine.auditLog()
        engine.expose(exp, "user-7")
        engine.convert(exp, "user-7")
        val after = engine.auditLog()

        assertEquals(before, after.take(before.size))
        assertEquals(AuditKind.EXPOSED, after[before.size].kind)
        assertEquals(AuditKind.CONVERTED, after.last().kind)
        assertTrue(after.zipWithNext().all { (a, b) -> a.atMillis <= b.atMillis })
    }

    @Test
    fun `a snapshot reads back to the same numbers and the same decision`() {
        val exp = experiment(minPerVariant = 3)
        val engine = engine()
        val aSubjects = subjects(exp.id, Variant.A, 10)
        val bSubjects = subjects(exp.id, Variant.B, 10)
        aSubjects.forEach { engine.assign(exp, it, SubjectKind.REAL_USER); engine.expose(exp, it) }
        bSubjects.forEach { engine.assign(exp, it, SubjectKind.REAL_USER); engine.expose(exp, it) }
        aSubjects.take(1).forEach { engine.convert(exp, it) }
        bSubjects.take(9).forEach { engine.convert(exp, it) }
        val decision = engine.decide(exp, "نشر")

        val restored = engine(startMillis = 9_000L)
        restored.restore(engine.snapshot())

        assertEquals(engine.result(exp), restored.result(exp))
        assertNotNull(restored.decision(exp.id))
        assertEquals(decision, restored.decision(exp.id))
        assertEquals(AuditKind.RESTORED, restored.auditLog().last().kind)
    }

    @Test
    fun `a restored row that converts without being exposed is refused`() {
        val bad = Snapshot(
            rows = listOf(RowState("e1", "user-1", Variant.A, exposed = false, converted = true)),
            decisions = emptyList(),
        )
        assertThrows(IllegalArgumentException::class.java) { engine().restore(bad) }
    }
}
