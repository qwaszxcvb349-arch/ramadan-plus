package com.ramadanplus.core.experiment

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The arithmetic behind a verdict, held still against numbers that can be checked by hand. */
class TwoProportionMathTest {

    private val experiment = Experiment(
        id = "stats",
        nameAr = "اختبار",
        goalAr = "الهدف",
        hypothesisAr = "الفرضية",
        metric = Metric("open", "فتح"),
        minPerVariant = 30,
    )

    @Test
    fun `erf matches the published value at one`() {
        // Abramowitz and Stegun 7.1.26 is accurate to about 1.5e-7; this holds it to 1e-6.
        assertEquals(0.8427007929497149, TwoProportionTest.erf(1.0), 1e-6)
        assertEquals(-0.8427007929497149, TwoProportionTest.erf(-1.0), 1e-6)
        assertEquals(0.0, TwoProportionTest.erf(0.0), 1e-12)
    }

    @Test
    fun `the normal CDF is a half at zero and symmetric`() {
        assertEquals(0.5, TwoProportionTest.normalCdf(0.0), 1e-12)
        assertEquals(0.975, TwoProportionTest.normalCdf(1.959963985), 1e-5)
        assertEquals(0.025, TwoProportionTest.normalCdf(-1.959963985), 1e-5)
    }

    @Test
    fun `a clear move up is B better`() {
        val result = TwoProportionTest.run(
            experiment,
            VariantCounts(Variant.A, exposed = 200, converted = 20),
            VariantCounts(Variant.B, exposed = 200, converted = 40),
        )
        assertEquals(Verdict.B_BETTER, result.verdict)
        assertEquals(Variant.B, result.winner)
        assertTrue("p was ${result.p}", result.p < 0.01)
        assertEquals(1.0, result.lift!!, 1e-9)
    }

    @Test
    fun `a clear move down is A better`() {
        val result = TwoProportionTest.run(
            experiment,
            VariantCounts(Variant.A, exposed = 200, converted = 40),
            VariantCounts(Variant.B, exposed = 200, converted = 20),
        )
        assertEquals(Verdict.A_BETTER, result.verdict)
        assertEquals(Variant.A, result.winner)
        assertEquals(-0.5, result.lift!!, 1e-9)
    }

    @Test
    fun `a small difference is not a difference`() {
        val result = TwoProportionTest.run(
            experiment,
            VariantCounts(Variant.A, exposed = 100, converted = 10),
            VariantCounts(Variant.B, exposed = 100, converted = 11),
        )
        assertEquals(Verdict.NO_DIFFERENCE, result.verdict)
        assertNull(result.winner)
    }

    @Test
    fun `too few people is not a verdict, however wide the gap looks`() {
        val result = TwoProportionTest.run(
            experiment,
            VariantCounts(Variant.A, exposed = 5, converted = 0),
            VariantCounts(Variant.B, exposed = 5, converted = 5),
        )
        assertEquals(Verdict.INSUFFICIENT_DATA, result.verdict)
        assertTrue(result.p >= 0.0)
    }

    @Test
    fun `nobody converting anywhere is the same, not a division by zero`() {
        val result = TwoProportionTest.run(
            experiment,
            VariantCounts(Variant.A, exposed = 100, converted = 0),
            VariantCounts(Variant.B, exposed = 100, converted = 0),
        )
        assertEquals(Verdict.NO_DIFFERENCE, result.verdict)
        assertNull("a lift off a zero control is not a number", result.lift)
    }

    @Test
    fun `everybody converting everywhere is the same`() {
        val result = TwoProportionTest.run(
            experiment,
            VariantCounts(Variant.A, exposed = 50, converted = 50),
            VariantCounts(Variant.B, exposed = 50, converted = 50),
        )
        assertEquals(Verdict.NO_DIFFERENCE, result.verdict)
        assertEquals(0.0, result.lift!!, 1e-12)
    }

    @Test
    fun `one side with nobody in it cannot be decided`() {
        val result = TwoProportionTest.run(
            experiment,
            VariantCounts(Variant.A, exposed = 0, converted = 0),
            VariantCounts(Variant.B, exposed = 100, converted = 50),
        )
        assertEquals(Verdict.INSUFFICIENT_DATA, result.verdict)
    }
}
