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
    fun `levels follow the server threshold table`() {
        val engine = PointsEngine()
        // The boundaries the app and the server used to disagree on, both sides of each.
        assertEquals(1, engine.levelFor(0))
        assertEquals(1, engine.levelFor(99))
        assertEquals(2, engine.levelFor(100))
        assertEquals(2, engine.levelFor(299))
        assertEquals(3, engine.levelFor(300))
        assertEquals(3, engine.levelFor(599))
        assertEquals(4, engine.levelFor(600))
        assertEquals(4, engine.levelFor(999))
        assertEquals(5, engine.levelFor(1000))
        assertEquals(6, engine.levelFor(1500))
        assertEquals(12, engine.levelFor(8200))
        assertEquals(13, engine.levelFor(10000))
        // Above the top threshold the level stops rather than running away.
        assertEquals(13, engine.levelFor(50_000))
        // A negative total is not a level zero.
        assertEquals(1, engine.levelFor(-10))
    }

    @Test
    fun `progress inside a level is measured from that level's threshold`() {
        val engine = PointsEngine()
        engine.restore(
            listOf(
                PointEntry("a1", AwardKind.KhatmaCompletion, 200, 1),
                PointEntry("a2", AwardKind.KhatmaCompletion, 200, 2),
            ),
        )
        assertEquals(400, engine.total)
        assertEquals(3, engine.level)
        assertEquals(100, engine.pointsIntoLevel())
        assertEquals(200, engine.pointsToNextLevel())
    }

    @Test
    fun `the top level has nothing left to reach`() {
        val engine = PointsEngine()
        engine.restore(listOf(PointEntry("a1", AwardKind.KhatmaCompletion, 10_000, 1)))
        assertEquals(13, engine.level)
        assertEquals(0, engine.pointsToNextLevel())
    }

    @Test
    fun `level up is reported exactly when it happens`() {
        val engine = PointsEngine()
        // 200 points reaches level 2, and that is a level up from one.
        val r1 = engine.award("a1", AwardKind.KhatmaCompletion, 1)
        assertEquals(2, (r1 as AwardResult.Awarded).level)
        assertTrue(r1.levelUp)
        // 205 is still level 2.
        val r2 = engine.award("a2", AwardKind.QuranPage, 2)
        assertFalse((r2 as AwardResult.Awarded).levelUp)
        // 405 crosses the 300 threshold into level 3.
        val r3 = engine.award("a3", AwardKind.KhatmaCompletion, 3)
        assertEquals(3, (r3 as AwardResult.Awarded).level)
        assertTrue(r3.levelUp)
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
