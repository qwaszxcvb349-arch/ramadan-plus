package com.ramadanplus.core.design

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The eight-pointed star, as geometry.
 *
 * A star drawn by hand is a table of numbers nobody can check, and the number that goes wrong is the
 * inner radius: `√2 - 1` is the value a hand-drawn khatam usually carries, and it makes the star
 * hollow. This holds the shape to its construction - two squares, one turned 45° - so the eight
 * points are at the outer radius, the eight crossings are at `cos 45° / cos 22.5°`, and the whole
 * thing turns onto itself under a 45° turn.
 */
class OrnamentGeometryTest {
    private val radius = 100f
    private val vertices = OrnamentGeometry.khatam(radius)

    @Test
    fun `the star has sixteen vertices`() {
        assertEquals(16, OrnamentGeometry.POINTS)
        assertEquals(16, vertices.size)
    }

    @Test
    fun `the inner radius is where two squares cross, not sqrt two minus one`() {
        assertEquals(0.7653668647301796, OrnamentGeometry.INNER_RATIO, 1e-12)
        // The value this shape usually gets wrong, kept here so the two can never be confused.
        val wrong = sqrt(2.0) - 1.0
        assertTrue(
            "the crossings sit at ${OrnamentGeometry.INNER_RATIO}, not at $wrong",
            OrnamentGeometry.INNER_RATIO - wrong > 0.3,
        )
    }

    @Test
    fun `even vertices are the square corners and odd ones the crossings`() {
        vertices.forEachIndexed { index, vertex ->
            val reach = hypot(vertex.first, vertex.second)
            val expected = if (index % 2 == 0) radius else (radius * OrnamentGeometry.INNER_RATIO).toFloat()
            assertEquals("vertex $index", expected, reach, 1e-3f)
        }
    }

    @Test
    fun `the star turns onto itself under forty-five degrees`() {
        val turn = PI / 4
        vertices.forEachIndexed { index, vertex ->
            val turned = Pair(
                (vertex.first * cos(turn) - vertex.second * sin(turn)).toFloat(),
                (vertex.first * sin(turn) + vertex.second * cos(turn)).toFloat(),
            )
            val next = vertices[(index + 2) % vertices.size]
            assertEquals("x at $index", next.first, turned.first, 1e-3f)
            assertEquals("y at $index", next.second, turned.second, 1e-3f)
        }
    }

    @Test
    fun `every vertex stays inside the circle it is drawn in`() {
        for (vertex in vertices) {
            assertTrue(hypot(vertex.first, vertex.second) <= radius + 1e-3f)
        }
        // And the points pull evenly in every direction, so the star sits on its centre.
        val sumX = vertices.sumOf { it.first.toDouble() }
        val sumY = vertices.sumOf { it.second.toDouble() }
        assertEquals(0.0, sumX, 1e-2)
        assertEquals(0.0, sumY, 1e-2)
    }

    @Test
    fun `a star with no radius collapses to its centre`() {
        assertTrue(OrnamentGeometry.khatam(0f).all { it.first == 0f && it.second == 0f })
    }
}
