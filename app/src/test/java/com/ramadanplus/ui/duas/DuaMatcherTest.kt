package com.ramadanplus.ui.duas

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What a question brings back from the stored duas.
 *
 * The tests are the questions a person would actually type or say, including the ones that must
 * bring back nothing: a matcher that answers "دعاء الإفطار" to a question about zakat would be
 * worse than one that stays quiet.
 */
class DuaMatcherTest {

    private val items = listOf(
        duaa(1, "hilal", setOf(DuaOccasion.HILAL)),
        duaa(2, "iftar_dhahaba_az_zama", setOf(DuaOccasion.IFTAR)),
        duaa(3, "iftar_rahma", setOf(DuaOccasion.IFTAR)),
        duaa(4, "before_food_bismillah", setOf(DuaOccasion.SUHOOR, DuaOccasion.IFTAR, DuaOccasion.FOOD)),
        duaa(5, "after_food_hamd", setOf(DuaOccasion.SUHOOR, DuaOccasion.IFTAR, DuaOccasion.FOOD)),
        duaa(6, "host_blessing", setOf(DuaOccasion.GUEST)),
        duaa(7, "iftar_at_host", setOf(DuaOccasion.IFTAR, DuaOccasion.GUEST)),
        duaa(8, "food_served_while_fasting", setOf(DuaOccasion.IFTAR)),
        duaa(9, "qadr_afw", setOf(DuaOccasion.QADR)),
    )

    private fun duaa(order: Int, id: String, occasions: Set<DuaOccasion>) = Dua(
        order = order,
        id = id,
        occasions = occasions,
        title = "عنوان $id",
        text = "نص $id",
        reference = "مرجع",
        note = "",
        sourcePage = 107,
    )

    @Test
    fun `the iftar duaa is found by the word people use for it`() {
        val found = DuaMatcher.match(items, "إيه دعاء الإفطار؟")

        assertTrue(found.any { it.id == "iftar_dhahaba_az_zama" })
        assertTrue(found.any { it.id == "iftar_rahma" })
    }

    @Test
    fun `an alef written with a hamza or without finds the same duaa`() {
        assertEquals(
            DuaMatcher.match(items, "دعاء الإفطار").map { it.id },
            DuaMatcher.match(items, "دعاء الافطار").map { it.id },
        )
    }

    @Test
    fun `the duaa of laylat al qadr is found by the night and by its own words`() {
        assertTrue(DuaMatcher.match(items, "أدعية ليلة القدر").any { it.id == "qadr_afw" })
        assertTrue(DuaMatcher.match(items, "اللهم إنك عفو").any { it.id == "qadr_afw" })
    }

    @Test
    fun `the crescent duaa is found by the occasion`() {
        assertTrue(DuaMatcher.match(items, "ماذا أقول عند رؤية الهلال؟").any { it.id == "hilal" })
    }

    @Test
    fun `a question the corpus does not cover brings back nothing`() {
        assertEquals(emptyList<Dua>(), DuaMatcher.match(items, "ما حكم زكاة الفطر؟"))
        assertEquals(emptyList<Dua>(), DuaMatcher.match(items, ""))
    }

    @Test
    fun `the results keep the book's order and never repeat a duaa`() {
        val found = DuaMatcher.match(items, "دعاء الإفطار والسحور")

        assertEquals(found.map { it.id }.distinct(), found.map { it.id })
        assertEquals(found.sortedBy { it.order }.map { it.id }, found.map { it.id })
    }

    @Test
    fun `normalisation folds the letters people write interchangeably`() {
        assertEquals("افطار", DuaMatcher.normalize("إِفْطَار"))
        assertEquals("ليله", DuaMatcher.normalize("ليلة"))
        assertEquals("مصطفي", DuaMatcher.normalize("مصطفى"))
    }
}
