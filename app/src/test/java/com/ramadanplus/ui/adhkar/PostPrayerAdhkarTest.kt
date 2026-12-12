package com.ramadanplus.ui.adhkar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The post-prayer set the app ships, checked as data rather than as code.
 *
 * The set is its own table because it is different words said at a different moment, and because
 * `adhkar.tsv` is a transcription of one printed section that `AdhkarCatalogTest` pins line by line.
 * What this pins is what a person actually does after the prayer: three istighfar, the salam, then
 * 33 tasbih, 33 tahmid, 34 takbir and the tahlil that completes the hundred - 105 taps, which is the
 * number the progress bar has to add up to.
 */
class PostPrayerAdhkarTest {

    private fun asset(name: String): File {
        val candidates = listOf(
            File("src/main/assets/adhkar/$name"),
            File("app/src/main/assets/adhkar/$name"),
        )
        return candidates.firstOrNull { it.exists() }
            ?: error("could not find assets/adhkar/$name; tried ${candidates.map { it.absolutePath }}")
    }

    private val items: List<Dhikr> by lazy {
        AdhkarCatalog.parse(asset("post_prayer.tsv").readText(Charsets.UTF_8))
    }

    @Test
    fun `the post-prayer set is the six remembrances, in order`() {
        assertEquals(6, items.size)
        assertEquals((1..6).toList(), items.map { it.order })
        assertEquals(
            listOf(
                "after_salam_istighfar",
                "after_salam_peace",
                "after_tasbih",
                "after_tahmid",
                "after_takbir",
                "after_tahlil",
            ),
            items.map { it.id },
        )
    }

    @Test
    fun `the hundred adds up to a hundred`() {
        val repeat = items.associate { it.id to it.repeat }
        assertEquals("three istighfar after the salam", 3, repeat["after_salam_istighfar"])
        assertEquals(33, repeat["after_tasbih"])
        assertEquals(33, repeat["after_tahmid"])
        assertEquals(
            "34 takbir, so that the tasbih, the tahmid and the takbir are the ninety-nine",
            34,
            repeat["after_takbir"],
        )
        assertEquals("and the tahlil is the hundredth", 1, repeat["after_tahlil"])
        assertEquals(105, AdhkarCatalog.totalTaps(items, AdhkarTime.POST_PRAYER))
    }

    @Test
    fun `every item belongs to the post-prayer set and to nothing else`() {
        items.forEach { dhikr ->
            assertTrue(
                "${dhikr.id} must be offered after the prayer",
                dhikr.inTime(AdhkarTime.POST_PRAYER),
            )
            assertFalse(
                "${dhikr.id} must not appear in the morning or evening session",
                dhikr.inTime(AdhkarTime.MORNING) || dhikr.inTime(AdhkarTime.EVENING),
            )
        }
    }

    @Test
    fun `no time of day ever resolves to the post-prayer set`() {
        (0..23).forEach { hour ->
            assertFalse(
                "hour $hour must not open the post-prayer set by itself",
                AdhkarTime.forHour(hour) == AdhkarTime.POST_PRAYER,
            )
        }
    }

    @Test
    fun `every item carries a hadith reference that is in the text it came from`() {
        items.forEach { dhikr ->
            assertTrue(
                "${dhikr.id} has no reference",
                dhikr.reference.contains("مسلم"),
            )
            assertTrue("${dhikr.id} has no wording", dhikr.text.isNotBlank())
            assertTrue("${dhikr.id} has no printed repeat", dhikr.printedRepeat.isNotBlank())
        }
    }
}
