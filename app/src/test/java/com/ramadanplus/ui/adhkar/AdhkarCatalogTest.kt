package com.ramadanplus.ui.adhkar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Checks the adhkar table the app actually ships, not a fixture.
 *
 * The file is parsed out of `src/main/assets`, so a bad edit to the data fails here instead of
 * reaching a reader. The last test is the one that matters most: every hadith number printed on
 * screen has to appear in the verbatim footnote of the page it is attributed to.
 */
class AdhkarCatalogTest {

    private fun asset(name: String): File {
        val candidates = listOf(
            File("src/main/assets/adhkar/$name"),
            File("app/src/main/assets/adhkar/$name"),
        )
        return candidates.firstOrNull { it.exists() }
            ?: error("could not find assets/adhkar/$name; tried ${candidates.map { it.absolutePath }}")
    }

    private val items: List<Dhikr> by lazy {
        AdhkarCatalog.parse(asset("adhkar.tsv").readText(Charsets.UTF_8))
    }

    private fun takhrijBlocks(): Map<Int, String> {
        val blocks = mutableMapOf<Int, StringBuilder>()
        var page: Int? = null
        asset("takhrij_source_pages.txt").readLines(Charsets.UTF_8).forEach { line ->
            val header = Regex("^## page (\\d+)$").find(line.trim())
            if (header != null) {
                page = header.groupValues[1].toInt()
                blocks[page!!] = StringBuilder()
                return@forEach
            }
            page?.let { blocks.getValue(it).append(line).append('\n') }
        }
        return blocks.mapValues { it.value.toString() }
    }

    @Test
    fun `the shipped file parses to the whole section`() {
        assertEquals("the section is 24 adhkar in the printed book", 24, items.size)
        assertEquals((1..24).toList(), items.map { it.order })
        assertEquals("ids must be unique", items.size, items.map { it.id }.toSet().size)
    }

    @Test
    fun `every adhkar has wording, a title and a hadith reference`() {
        val collections = listOf(
            "البخاري", "مسلم", "أبو داود", "الترمذي", "النسائي", "ابن ماجه", "أحمد",
            "الحاكم", "ابن السني", "الطبراني", "ابن حبان", "البقرة",
        )
        items.forEach { item ->
            assertTrue("${item.id} has no title", item.title.isNotBlank())
            assertTrue("${item.id} has no wording", item.text.length > 15)
            assertTrue("${item.id} has no reference", item.reference.isNotBlank())
            assertTrue(
                "${item.id} reference names no hadith collection: ${item.reference}",
                collections.any { item.reference.contains(it) },
            )
            assertTrue("${item.id} has no source page", item.sourcePage in 53..67)
        }
    }

    @Test
    fun `every number in a reference is on the page it is attributed to`() {
        val blocks = takhrijBlocks()
        val arabicDigits = Regex("[٠-٩]+")
        items.forEach { item ->
            val block = blocks[item.sourcePage]
            assertTrue("no takhrij block for page ${item.sourcePage} (${item.id})", block != null)
            val numbers = arabicDigits.findAll(item.reference).map { it.value }.toList()
            assertTrue("${item.id} cites no number", numbers.isNotEmpty())
            numbers.forEach { number ->
                assertTrue(
                    "${item.id} cites $number, which is not in the footnote of page ${item.sourcePage}",
                    block!!.contains(number),
                )
            }
        }
    }

    @Test
    fun `both sessions are populated and no adhkar is orphaned`() {
        val morning = AdhkarCatalog.itemsFor(items, AdhkarTime.MORNING)
        val evening = AdhkarCatalog.itemsFor(items, AdhkarTime.EVENING)
        assertTrue("morning session is too small: ${morning.size}", morning.size >= 20)
        assertTrue("evening session is too small: ${evening.size}", evening.size >= 20)
        items.forEach { item ->
            assertTrue("${item.id} is in no session", item.inTime(AdhkarTime.MORNING) || item.inTime(AdhkarTime.EVENING))
        }
        // The book marks three items as morning only and one as evening only.
        assertEquals(
            listOf("tahlil_mia", "subhanallah_adad_khalqih", "ilm_nafi"),
            morning.filterNot { it.inTime(AdhkarTime.EVENING) }.map { it.id },
        )
        assertEquals(
            listOf("kalimat_allah_tammat"),
            evening.filterNot { it.inTime(AdhkarTime.MORNING) }.map { it.id },
        )
    }

    @Test
    fun `repeat counts are the ones the book prints`() {
        val expected = mapOf(
            "ayat_al_kursi" to 1,
            "muawwidhat" to 3,
            "asbahna_wa_asbahal_mulk" to 1,
            "bika_asbahna" to 1,
            "sayyid_al_istighfar" to 1,
            "ashhaduka" to 4,
            "ma_asbaha_bi" to 1,
            "afini_fi_badani" to 3,
            "hasbiyallah" to 7,
            "al_afw_wal_afiyah" to 1,
            "alim_al_ghayb" to 1,
            "bismillah_alladhi" to 3,
            "raditu_billah" to 3,
            "ya_hayyu_ya_qayyum" to 1,
            "asbahna_rabb_al_alamin" to 1,
            "fitrat_al_islam" to 1,
            "subhanallah_wa_bihamdih" to 100,
            "tahlil_ashr" to 10,
            "tahlil_mia" to 100,
            "subhanallah_adad_khalqih" to 3,
            "ilm_nafi" to 1,
            "istighfar_mia" to 100,
            "kalimat_allah_tammat" to 3,
            "salli_ala_nabiyyina" to 10,
        )
        assertEquals(expected.keys, items.map { it.id }.toSet())
        items.forEach { item ->
            assertEquals("repeat count of ${item.id}", expected.getValue(item.id), item.repeat)
            assertTrue("${item.id} repeat is out of range", item.repeat in 1..100)
            if (item.repeat > 1) {
                val bare = item.printedRepeat.replace(Regex("[\\u064B-\\u0652\\u0670\\u0640]"), "")
                assertTrue(
                    "${item.id} counts ${item.repeat} but the book's printed instruction is '${item.printedRepeat}'",
                    bare.contains("مر"),
                )
            }
        }
    }

    @Test
    fun `the wording carries no editorial marks`() {
        items.forEach { item ->
            listOf(item.text, item.eveningText.orEmpty()).forEach { wording ->
                assertFalse("${item.id} still has a footnote marker", Regex("\\(\\s*[٠-٩]+\\s*\\)").containsMatchIn(wording))
                assertFalse("${item.id} still has a repeat instruction in the wording", wording.contains("مرَّةٍ)"))
                assertFalse("${item.id} has a tab or newline", wording.contains('\t') || wording.contains('\n'))
                assertFalse("${item.id} has scraping leftovers", wording.contains("shamela") || wording.contains("#"))
            }
        }
    }

    @Test
    fun `an evening wording is only there when the book gives one, and is quoted`() {
        items.forEach { item ->
            val evening = item.eveningText
            if (evening != null) {
                assertFalse("${item.id} evening wording is the morning one", evening == item.text)
                assertTrue("${item.id} evening wording has no quoted footnote", item.eveningQuote.isNotBlank())
                assertTrue("${item.id} evening quote is not from the book", item.eveningQuote.contains("أمسى"))
                assertTrue("${item.id} is not in the evening session but has an evening wording", item.inTime(AdhkarTime.EVENING))
            }
            if (item.inTime(AdhkarTime.EVENING) && evening == null) {
                assertEquals("${item.id} says different things in the two sessions", item.text, item.textFor(AdhkarTime.EVENING))
            }
        }
        assertEquals(
            "the book gives six evening wordings in its footnotes",
            listOf("asbahna_wa_asbahal_mulk", "bika_asbahna", "ashhaduka", "ma_asbaha_bi", "asbahna_rabb_al_alamin", "fitrat_al_islam"),
            items.filter { it.eveningText != null }.map { it.id },
        )
    }

    @Test
    fun `a broken line is an error, not a silently dropped dhikr`() {
        val good = "1\tid\tboth\t1\ttitle\treference\tnote\tprinted\t54\ttext text text\tevening\tquote"
        assertEquals(1, AdhkarCatalog.parse(good).size)

        val missingColumn = good.split('\t').dropLast(1).joinToString("\t")
        val failure = runCatching { AdhkarCatalog.parse(missingColumn) }.exceptionOrNull()
        assertTrue("a short line must fail", failure is IllegalArgumentException)
        assertTrue(failure!!.message!!.contains("expected ${AdhkarCatalog.COLUMNS.size} columns"))

        val badTime = good.replace("\tboth\t", "\tnoon\t")
        assertTrue(
            "an unknown session must fail",
            runCatching { AdhkarCatalog.parse(badTime) }.exceptionOrNull() is IllegalArgumentException,
        )

        val badNumber = good.replace("\t1\t", "\tone\t")
        assertTrue(
            "a non-numeric count must fail",
            runCatching { AdhkarCatalog.parse(badNumber) }.exceptionOrNull() is IllegalArgumentException,
        )
    }
}
