package com.ramadanplus.core.quran

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/**
 * The bundled juz division, read from the asset that ships in the APK. The numbers are checked
 * against Tanzil's own metadata: 30 juz, the first at Al-Fatiha 1 and the last at An-Naba 1.
 */
class JuzStartsTest {

    private val file = File("src/main/assets/quran/juzs.txt")

    @Test
    fun theBundledDivisionHoldsThirtyJuz() {
        val juz = JuzStarts.parse(file.readLines())
        assertEquals(30, juz.count)
        assertEquals(1 to 1, juz.startOf(1))
        assertEquals(78 to 1, juz.startOf(30))
    }

    @Test
    fun aKnownAyahLandsInItsJuz() {
        val juz = JuzStarts.parse(file.readLines())
        assertEquals(1, juz.juzOf(1, 1))
        assertEquals(1, juz.juzOf(2, 141))
        assertEquals(2, juz.juzOf(2, 142))
        assertEquals(30, juz.juzOf(114, 6))
    }

    @Test
    fun everyStartIsInOrderAndInsideTheMushaf() {
        val juz = JuzStarts.parse(file.readLines())
        val globals = (1..juz.count).map { juz.startOf(it) }.map { (s, a) -> SurahStarts.global(s, a) }
        assertEquals(globals.sorted(), globals)
        assertEquals(globals.distinct(), globals)
    }
}
