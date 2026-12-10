package com.ramadanplus.core.points

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PointsEngineTest {

    @Test
    fun `points table matches the specification exactly`() {
        assertEquals(5, AwardKind.QuranPage.points)
        assertEquals(10, AwardKind.MorningAdhkar.points)
        assertEquals(10, AwardKind.EveningAdhkar.points)
        assertEquals(15, AwardKind.DailyDeed.points)
        assertEquals(20, AwardKind.WardCompletion.points)
        assertEquals(25, AwardKind.Fajr.points)
        assertEquals(200, AwardKind.KhatmaCompletion.points)
    }

    @Test
    fun `awards add up and the ledger keeps every entry`() {
        val engine = PointsEngine()
        engine.award("a1", AwardKind.QuranPage, 1_000)
        engine.award("a2", AwardKind.Fajr, 2_000)
        engine.award("a3", AwardKind.DailyDeed, 3_000)
        assertEquals(45, engine.total)
        assertEquals(3, engine.entries().size)
    }

    @Test
    fun `the same actionId never counts twice`() {
        val engine = PointsEngine()
        val first = engine.award("deed-2026-03-01", AwardKind.DailyDeed, 1_000)
        val second = engine.award("deed-2026-03-01", AwardKind.DailyDeed, 1_500)
        assertTrue(first is AwardResult.Awarded)
        assertTrue(second is AwardResult.Duplicate)
        assertEquals(15, engine.total)
    }

    @Test
    fun `blank actionId is rejected`() {
        val engine = PointsEngine()
        assertTrue(engine.award("  ", AwardKind.Fajr, 1_000) is AwardResult.Rejected)
        assertEquals(0, engine.total)
    }

    @Test
    fun `levels start at one and step every 500 points`() {
        val engine = PointsEngine(levelStep = 500)
        assertEquals(1, engine.level)
        engine.award("a1", AwardKind.KhatmaCompletion, 1)
        engine.award("a2", AwardKind.KhatmaCompletion, 2)
        engine.award("a3", AwardKind.KhatmaCompletion, 3)
        assertEquals(600, engine.total)
        assertEquals(2, engine.level)
        assertEquals(100, engine.pointsIntoLevel())
        assertEquals(400, engine.pointsToNextLevel())
    }

    @Test
    fun `level up is reported exactly when it happens`() {
        val engine = PointsEngine(levelStep = 100)
        val r1 = engine.award("a1", AwardKind.KhatmaCompletion, 1)
        assertEquals(3, (r1 as AwardResult.Awarded).level)
        assertTrue(r1.levelUp)
        val r2 = engine.award("a2", AwardKind.QuranPage, 2)
        assertFalse((r2 as AwardResult.Awarded).levelUp)
    }

    @Test
    fun `restore rebuilds the ledger without double counting`() {
        val entries = listOf(
            PointEntry("a1", AwardKind.Fajr, 25, 1),
            PointEntry("a1", AwardKind.Fajr, 25, 2),
            PointEntry("a2", AwardKind.QuranPage, 5, 3),
        )
        val engine = PointsEngine()
        engine.restore(entries)
        assertEquals(30, engine.total)
        assertEquals(2, engine.entries().size)
        assertTrue(engine.award("a1", AwardKind.Fajr, 4) is AwardResult.Duplicate)
    }
}
