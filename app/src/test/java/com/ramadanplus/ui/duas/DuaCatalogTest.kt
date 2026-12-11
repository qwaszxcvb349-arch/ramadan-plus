package com.ramadanplus.ui.duas

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Checks the duaa table the app actually ships, not a fixture.
 *
 * The file is parsed out of `src/main/assets`, and the last test is the one that matters most:
 * every duaa's wording has to appear in the fetched page it is attributed to, so a typo or a
 * "tidied" vocalisation fails here instead of reaching someone's iftar.
 */
class DuaCatalogTest {

    private fun asset(name: String): File {
        val candidates = listOf(
            File("src/main/assets/duas/$name"),
            File("app/src/main/assets/duas/$name"),
        )
        return candidates.firstOrNull { it.exists() }
            ?: error("could not find assets/duas/$name; tried ${candidates.map { it.absolutePath }}")
    }

    /**
     * The fetched pages with the site's furniture and the book's footnote lines removed - the text
     * the wording was cut from. The footnotes themselves are in `takhrij_source_pages.txt`.
     */
    private fun sourcePages(): Map<Int, String> {
        val blocks = mutableMapOf<Int, StringBuilder>()
        var page: Int? = null
        asset("source_pages.txt").readLines(Charsets.UTF_8).forEach { line ->
            val header = Regex("^## page (\\d+)").find(line.trim())
            if (header != null) {
                page = header.groupValues[1].toInt()
                blocks[page!!] = StringBuilder()
                return@forEach
            }
            page?.let { blocks.getValue(it).append(line).append('\n') }
        }
        return blocks.mapValues { it.value.toString() }
    }

    private val items: List<Dua> by lazy {
        DuaCatalog.parse(asset("duas.tsv").readText(Charsets.UTF_8))
    }

    private fun flatten(text: String) = text.replace(Regex("\\s+"), " ").trim()

    @Test
    fun `the shipped file parses to the whole set`() {
        assertEquals("the Ramadan duaa set is 9 duas", 9, items.size)
        assertEquals((1..9).toList(), items.map { it.order })
        assertEquals("ids must be unique", items.size, items.map { it.id }.toSet().size)
    }

    @Test
    fun `every duaa has wording, a title, a reference and an occasion`() {
        items.forEach { duaa ->
            assertTrue("${duaa.id} has no title", duaa.title.isNotBlank())
            assertTrue("${duaa.id} has no wording", duaa.text.isNotBlank())
            assertTrue("${duaa.id} has no reference", duaa.reference.isNotBlank())
            assertTrue("${duaa.id} has no occasion", duaa.occasions.isNotEmpty())
            assertTrue("${duaa.id} has no source page", duaa.sourcePage > 0)
        }
    }

    @Test
    fun `the set covers the nights and the fast`() {
        val occasions = items.flatMap { it.occasions }.toSet()
        assertTrue("a Ramadan set without the iftar duaa", DuaOccasion.IFTAR in occasions)
        assertTrue("a Ramadan set without Laylat al-Qadr", DuaOccasion.QADR in occasions)
        assertTrue("a Ramadan set without the crescent", DuaOccasion.HILAL in occasions)
    }

    @Test
    fun `every duaa is verbatim from the pages it is attributed to`() {
        val pages = sourcePages()
        val everything = flatten(pages.values.joinToString("\n"))
        items.forEach { duaa ->
            assertTrue(
                "${duaa.id} points at page ${duaa.sourcePage}, which was not fetched",
                pages.containsKey(duaa.sourcePage),
            )
            // A duaa that runs across a page break starts on its page and ends on the next one, so
            // the wording is looked for in the whole fetched set - but it has to be there, word for
            // word, or the app is shipping something it cannot show the source of.
            assertTrue(
                "${duaa.id} is not in the fetched pages",
                everything.contains(flatten(duaa.text)),
            )
        }
    }

    @Test
    fun `the laylat al qadr duaa carries the wording without the addition al-Albani rejected`() {
        val duaa = items.single { it.id == "qadr_afw" }
        assertTrue(duaa.text.contains("عفو"))
        assertTrue("the addition «كريم» has no basis and must not be shipped", !duaa.text.contains("كريم"))
        assertTrue(duaa.note.contains("كريم"))
    }

    @Test
    fun `a broken line is refused instead of loaded with half its fields`() {
        val broken = "# header\n1\thilal\thilal\tعنوان\tنص\tمرجع\tملاحظة\n"
        val failure = runCatching { DuaCatalog.parse(broken) }.exceptionOrNull()
        assertTrue("a short line must fail", failure is IllegalArgumentException)
    }

    @Test
    fun `an unknown occasion is refused`() {
        val broken = "# header\n1\thilal\tiftar,ramadan\tعنوان\tنص\tمرجع\tملاحظة\t107\n"
        val failure = runCatching { DuaCatalog.parse(broken) }.exceptionOrNull()
        assertTrue(failure is IllegalArgumentException)
    }
}
