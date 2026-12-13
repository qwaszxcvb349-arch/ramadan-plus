package com.ramadanplus.core.experiment

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The bucketing rule. If any of these fail, every experiment's numbers are suspect, because a
 * bucket that moves means a person counts in one variant on Monday and another on Tuesday.
 */
class BucketingTest {

    @Test
    fun `the same subject gets the same variant every time`() {
        val first = Bucketing.variantFor("home_card_order", "user-42")
        repeat(1_000) {
            assertEquals(first, Bucketing.variantFor("home_card_order", "user-42"))
        }
    }

    @Test
    fun `the bucket is inside the range`() {
        for (i in 0 until 5_000) {
            val bucket = Bucketing.bucket("experiment", "subject-$i")
            assertTrue("bucket $bucket out of range", bucket in 0 until Bucketing.BUCKETS)
        }
    }

    @Test
    fun `twenty thousand subjects split within three points of half`() {
        var a = 0
        val total = 20_000
        for (i in 0 until total) {
            if (Bucketing.variantFor("split_check", "subject-$i") == Variant.A) a++
        }
        val share = a.toDouble() / total
        assertTrue("A took $share of $total, outside 0.47..0.53", share in 0.47..0.53)
    }

    @Test
    fun `one subject is not always in the same variant across experiments`() {
        // A subject in A for every experiment would mean the hash ignores the experiment id.
        val variants = (0 until 20).map { Bucketing.variantFor("experiment-$it", "one-person") }.toSet()
        assertEquals("one person landed in only one variant across twenty experiments", 2, variants.size)
    }

    @Test
    fun `the last character of the subject id does not decide the variant`() {
        // FNV-1a's low bits are dominated by the last byte folded in. Without the avalanche step
        // this test fails: every id ending in the same digit lands in the same variant.
        for (digit in 0..9) {
            val variants = (0 until 200).map { Bucketing.variantFor("tail_check", "subject-$it-$digit") }.toSet()
            assertEquals("ids ending in $digit all landed in one variant", 2, variants.size)
        }
    }

    @Test
    fun `the experiment id changes the bucket of the same subject`() {
        assertNotEquals(
            Bucketing.bucket("experiment-a", "user-7"),
            Bucketing.bucket("experiment-b", "user-7"),
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun `a blank subject id is refused`() {
        Bucketing.variantFor("experiment", " ")
    }
}
