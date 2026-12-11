package com.ramadanplus.ui.extras.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * What voice search does with a recogniser's answer, checked against the shipped surah index.
 *
 * The names come from `core/quran/src/main/assets/quran/quran_index.tsv` - the same index the
 * reader uses - so the parser is tested against the app's own list rather than a copy of a few
 * names that could drift from it.
 */
class VoiceSearchLogicTest {

    private val surahs: List<SurahName> by lazy {
        val candidates = listOf(
            File("../core/quran/src/main/assets/quran/quran_index.tsv"),
            File("core/quran/src/main/assets/quran/quran_index.tsv"),
        )
        val file = candidates.firstOrNull { it.exists() }
            ?: error("could not find the surah index; tried ${candidates.map { it.absolutePath }}")
        file.readLines(Charsets.UTF_8)
            .filter { it.isNotBlank() && !it.startsWith("#") }
            .mapNotNull { line ->
                val columns = line.split('\t')
                if (columns.size < 2) return@mapNotNull null
                val number = columns[0].toIntOrNull() ?: return@mapNotNull null
                SurahName(number, columns[1])
            }
    }

    @Test
    fun `the index this test reads is the whole mushaf`() {
        assertEquals(114, surahs.size)
        assertEquals("الفاتحة", surahs.first { it.number == 1 }.nameAr)
        assertEquals("البقرة", surahs.first { it.number == 2 }.nameAr)
    }

    @Test
    fun `normalisation drops diacritics, tatweel and the letter variants`() {
        assertEquals("القران الكريم", VoiceSearchLogic.normalize("ٱلْقُرْآنُ ٱلْكَرِيمُ"))
        assertEquals("الفاتحه", VoiceSearchLogic.normalize("الفَاتِحَة"))
        assertEquals("مصطفي", VoiceSearchLogic.normalize("مصطفى"))
        assertEquals("ايمان", VoiceSearchLogic.normalize("إيمان"))
        assertEquals("يوسف", VoiceSearchLogic.normalize("يـوسـف"))
    }

    @Test
    fun `Arabic-Indic digits become digits and spaces collapse`() {
        assertEquals("255", VoiceSearchLogic.normalize("٢٥٥"))
        assertEquals("البقره 255", VoiceSearchLogic.normalize("  البقرة   ٢٥٥  "))
    }

    @Test
    fun `a spoken reference is read as a surah and an ayah`() {
        assertEquals(
            VoiceQuery.Reference(2, 255),
            VoiceSearchLogic.parse("سورة البقرة آية ٢٥٥", surahs),
        )
        assertEquals(
            "the ayah word is optional",
            VoiceQuery.Reference(2, 255),
            VoiceSearchLogic.parse("سورة البقرة ٢٥٥", surahs),
        )
        assertEquals(
            "a surah on its own",
            VoiceQuery.Reference(18, null),
            VoiceSearchLogic.parse("سورة الكهف", surahs),
        )
        assertEquals(
            "the hamza in آل عمران is spoken as a plain alef",
            VoiceQuery.Reference(3, null),
            VoiceSearchLogic.parse("سورة ال عمران", surahs),
        )
    }

    @Test
    fun `a surah name on its own is a reference, not a search`() {
        assertEquals(VoiceQuery.Reference(36, null), VoiceSearchLogic.parse("يس", surahs))
        assertEquals(VoiceQuery.Reference(2, null), VoiceSearchLogic.parse("البقرة", surahs))
        assertEquals(VoiceQuery.Reference(1, null), VoiceSearchLogic.parse("الفاتحة", surahs))
    }

    @Test
    fun `the basmala's words are searched, not read as surah الرحمن`() {
        val query = VoiceSearchLogic.parse("الرحمن الرحيم", surahs)
        assertTrue("the basmala's words are a search, not surah 55", query is VoiceQuery.Words)
        assertEquals("الرحمن الرحيم", (query as VoiceQuery.Words).query)
    }

    @Test
    fun `words are searched as they were said, without the command in front`() {
        val command = VoiceSearchLogic.parse("ابحث لي عن الصبر والصلاة", surahs)
        assertTrue(command is VoiceQuery.Words)
        assertEquals("the command words are not part of the search", "الصبر والصلاه", (command as VoiceQuery.Words).query)
        assertEquals(
            "the person is shown their own words, not the normaliser's",
            "ابحث لي عن الصبر والصلاة",
            command.spokenAr,
        )

        val sentence = VoiceSearchLogic.parse("إن الله مع الصابرين", surahs)
        assertTrue(sentence is VoiceQuery.Words)
        assertEquals("ان الله مع الصابرين", (sentence as VoiceQuery.Words).query)
        assertEquals("إن الله مع الصابرين", sentence.spokenAr)
    }

    @Test
    fun `nothing said is nothing to search`() {
        assertEquals(VoiceQuery.Empty, VoiceSearchLogic.parse("", surahs))
        assertEquals(VoiceQuery.Empty, VoiceSearchLogic.parse("   ", surahs))
        assertEquals(VoiceQuery.Empty, VoiceSearchLogic.parse("سورة", surahs))
        assertEquals(VoiceQuery.Empty, VoiceSearchLogic.parse("ابحث لي عن", surahs))
    }

    @Test
    fun `a surah name the recogniser mangled still searches the words it heard`() {
        val query = VoiceSearchLogic.parse("سورة القمرين", surahs)
        assertTrue("a misheard name must not be an error", query is VoiceQuery.Words)
        assertEquals("القمرين", (query as VoiceQuery.Words).query)
    }

    @Test
    fun `the words the screen shows are his own`() {
        assertTrue(VoiceSearchLogic.HINT_AR.contains("سورة"))
        assertTrue(VoiceSearchLogic.noResultsAr("كذا").contains("كذا"))
        assertTrue(
            "the no-results line must not claim the word is absent from the Quran",
            !VoiceSearchLogic.noResultsAr("كذا").contains("غير موجود"),
        )
    }
}
