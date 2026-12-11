package com.ramadanplus.ui.home

import com.ramadanplus.ui.duas.Dua
import com.ramadanplus.ui.duas.DuaOccasion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The rule that keeps an out-of-season duaa off the home card.
 *
 * The bug this exists for: on 2026-12-11 the card offered «دعاء ليلة القدر» because the day of the
 * year happened to land on it. Nothing failed, the text was real and correctly cited, and it was
 * still wrong, because Laylat al-Qadr is not in December.
 */
class HomeDuaChoiceTest {

    private fun dua(
        id: String,
        occasions: Set<DuaOccasion>,
        text: String = "دعاء قصير",
    ) = Dua(
        order = 1,
        id = id,
        occasions = occasions,
        title = "عنوان $id",
        text = text,
        reference = "مرجع",
        note = "",
        sourcePage = 1,
    )

    private val qadr = dua("qadr", setOf(DuaOccasion.QADR))
    private val iftar = dua("iftar", setOf(DuaOccasion.IFTAR))
    private val food = dua("food", setOf(DuaOccasion.FOOD))
    private val guest = dua("guest", setOf(DuaOccasion.GUEST))
    private val hilal = dua("hilal", setOf(DuaOccasion.HILAL))

    @Test
    fun outsideRamadanTheSeasonalOccasionsAreLeftOut() {
        val pool = HomeDuaChoice.pool(listOf(qadr, iftar, food, guest, hilal), inRamadan = false, lastTenNights = false)

        // Iftar, food and hosting happen on any day of the year; the qadr duaa and the month-start
        // duaa do not, so they are the two that must not be here.
        assertEquals(listOf("iftar", "food", "guest"), pool.map { it.id })
    }

    @Test
    fun insideRamadanTheQadrDuaWaitsForTheLastTenNights() {
        val pool = HomeDuaChoice.pool(listOf(qadr, iftar, food), inRamadan = true, lastTenNights = false)

        assertEquals(listOf("iftar", "food"), pool.map { it.id })
    }

    @Test
    fun theBuiltInFallbackFollowsTheSameSeasonRule() {
        assertFalse(HomeDuaChoice.fallbackFits("dua_qadr", inRamadan = false, lastTenNights = false))
        assertFalse(HomeDuaChoice.fallbackFits("dua_qadr", inRamadan = true, lastTenNights = false))
        assertTrue(HomeDuaChoice.fallbackFits("dua_qadr", inRamadan = true, lastTenNights = true))
        assertFalse(HomeDuaChoice.fallbackFits("dua_iftar", inRamadan = false, lastTenNights = false))
        assertTrue(HomeDuaChoice.fallbackFits("dua_rabbana_atina", inRamadan = false, lastTenNights = false))
    }

    @Test
    fun onTheLastTenNightsTheQadrDuaIsBack() {
        val pool = HomeDuaChoice.pool(listOf(qadr, iftar, food), inRamadan = true, lastTenNights = true)

        assertTrue("the last ten nights must offer the qadr duaa", pool.map { it.id }.contains("qadr"))
    }

    @Test
    fun aSupplicationTooLongForTheCardIsLeftToTheWorshipTab() {
        val long = dua("long", setOf(DuaOccasion.FOOD), text = "ا".repeat(HomeDuaChoice.MAX_HOME_CHARS + 1))
        val short = dua("short", setOf(DuaOccasion.FOOD))

        assertFalse(HomeDuaChoice.fits(long, inRamadan = false, lastTenNights = false))
        assertTrue(HomeDuaChoice.fits(short, inRamadan = false, lastTenNights = false))
    }

    @Test
    fun thePickIsStableForADayAndMovesTheNext() {
        val pool = listOf(food, guest)

        assertEquals(HomeDuaChoice.pick(pool, 10)!!.id, HomeDuaChoice.pick(pool, 10)!!.id)
        assertTrue(HomeDuaChoice.pick(pool, 10)!!.id != HomeDuaChoice.pick(pool, 11)!!.id)
    }

    @Test
    fun anEmptyPoolGivesNothingRatherThanAnException() {
        assertNull(HomeDuaChoice.pick(emptyList(), 3))
    }
}
