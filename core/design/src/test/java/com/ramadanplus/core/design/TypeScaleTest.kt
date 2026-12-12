package com.ramadanplus.core.design

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The type scale as numbers. The sizes are the ones already on his phone, so a change here is a
 * change to every screen at once and has to be a decision, not a drift.
 */
class TypeScaleTest {

    @Test
    fun `the body sizes are the ones the approved screens are set in`() {
        assertEquals(16f, TypeScale.bodyLarge.sizeSp, 0f)
        assertEquals(26f, TypeScale.bodyLarge.lineHeightSp, 0f)
        assertEquals(14f, TypeScale.bodyMedium.sizeSp, 0f)
        assertEquals(22f, TypeScale.bodyMedium.lineHeightSp, 0f)
        assertEquals(12f, TypeScale.bodySmall.sizeSp, 0f)
    }

    @Test
    fun `the titles are the ones the approved screens are set in`() {
        assertEquals(30f, TypeScale.displaySmall.sizeSp, 0f)
        assertEquals(40f, TypeScale.displaySmall.lineHeightSp, 0f)
        assertEquals(24f, TypeScale.headlineMedium.sizeSp, 0f)
        assertEquals(34f, TypeScale.headlineMedium.lineHeightSp, 0f)
        assertEquals(20f, TypeScale.titleLarge.sizeSp, 0f)
        assertEquals(28f, TypeScale.titleLarge.lineHeightSp, 0f)
    }

    @Test
    fun `every step leaves room under its letters for Arabic marks`() {
        TypeScale.all.forEach { step ->
            assertTrue(
                "${step.slot} needs a line height at least as tall as its text",
                step.lineHeightSp >= step.sizeSp,
            )
        }
    }

    @Test
    fun `the display and text steps get smaller as the list goes down`() {
        val readingOrder = listOf(
            TypeScale.displaySmall,
            TypeScale.headlineMedium,
            TypeScale.headlineSmall,
            TypeScale.titleLarge,
            TypeScale.titleMedium,
            TypeScale.bodyLarge,
            TypeScale.bodyMedium,
            TypeScale.bodySmall,
        )
        readingOrder.zipWithNext { larger, smaller ->
            assertTrue("${larger.slot} should not be smaller than ${smaller.slot}", larger.sizeSp >= smaller.sizeSp)
        }
    }

    @Test
    fun `the two hero slots are the approved 56 and 40 at weight 700`() {
        assertEquals(56f, TypeScale.heroNumeral.sizeSp, 0f)
        assertEquals(60f, TypeScale.heroNumeral.lineHeightSp, 0f)
        assertEquals(700, TypeScale.heroNumeral.weight)
        assertEquals(40f, TypeScale.heroName.sizeSp, 0f)
        assertEquals(48f, TypeScale.heroName.lineHeightSp, 0f)
        assertEquals(700, TypeScale.heroName.weight)
    }

    @Test
    fun `the spacing scale carries the 48 touch step`() {
        assertEquals(48, SpaceScale.touch)
        assertTrue(SpaceScale.touch in SpaceScale.steps)
    }

    @Test
    fun `every step is a weight the Arabic system font really has`() {
        val allowed = setOf(400, 500, 600, 700)
        TypeScale.all.forEach { step ->
            assertTrue("${step.slot} has weight ${step.weight}", step.weight in allowed)
        }
    }

    @Test
    fun `no slot is written twice`() {
        val slots = TypeScale.all.map { it.slot }
        assertEquals(slots.size, slots.toSet().size)
        assertEquals(13, slots.size)
    }
}
