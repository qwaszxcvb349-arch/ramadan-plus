package com.ramadanplus.core.design

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The spacing and size scales as numbers. They were counted off the approved screens, so the test
 * also records which value each part of a screen is allowed to use.
 */
class SpaceTest {

    @Test
    fun `the scale only ever grows`() {
        SpaceScale.steps.zipWithNext { smaller, larger ->
            assertTrue("$smaller should be smaller than $larger", smaller < larger)
        }
    }

    @Test
    fun `the screen edge and the card inset are the sixteen the screens use`() {
        assertEquals(16, SpaceScale.l)
    }

    @Test
    fun `each named step is the number the screens use`() {
        assertEquals(1, SpaceScale.hairline)
        assertEquals(2, SpaceScale.xxs)
        assertEquals(4, SpaceScale.xs)
        assertEquals(6, SpaceScale.s)
        assertEquals(8, SpaceScale.sm)
        assertEquals(12, SpaceScale.m)
        assertEquals(16, SpaceScale.l)
        assertEquals(20, SpaceScale.xl)
        assertEquals(24, SpaceScale.xxl)
        assertEquals(32, SpaceScale.xxxl)
    }

    @Test
    fun `the scale covers the gaps the screens actually use`() {
        val used = setOf(2, 4, 6, 8, 12, 16, 20, 24)
        assertTrue("every gap on the screens is a step", SpaceScale.steps.containsAll(used))
    }

    @Test
    fun `every control is at least a thumb wide`() {
        assertTrue(SizeScale.touchTarget >= 48)
        assertTrue(SizeScale.playerControl >= SizeScale.touchTarget)
        assertTrue(SizeScale.playerPlay > SizeScale.playerControl)
        assertTrue(SizeScale.playerSmallControl < SizeScale.playerControl)
        assertTrue(SizeScale.playerSmallControl >= 40)
    }

    @Test
    fun `a medallion is big enough for a number and small enough for a list row`() {
        assertTrue(SizeScale.medallion >= 32)
        assertTrue(SizeScale.medallionLarge > SizeScale.medallion)
    }
}
