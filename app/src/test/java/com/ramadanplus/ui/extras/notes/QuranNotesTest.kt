package com.ramadanplus.ui.extras.notes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The notes' rules and their storage format.
 *
 * The format test is the one that matters: a reader's note can hold a newline, a semicolon, an
 * Arabic comma or an emoji, and a store that lost one of those would be a store that ate a note.
 * So the round trip is checked with text that carries every separator the format uses.
 */
class QuranNotesTest {

    private fun note(
        id: String = "2:255:1000",
        surah: Int = 2,
        ayah: Int = 255,
        text: String = "آية الكرسي، وقفت عندها طويلًا",
        createdAtMillis: Long = 1_000L,
    ) = QuranNote(id, surah, ayah, text, createdAtMillis)

    @Test
    fun `a draft that is only spaces is empty, not a note`() {
        assertEquals(NoteDraft.Empty, QuranNotes.validate("   "))
        assertEquals(NoteDraft.Empty, QuranNotes.validate("\n\t"))
        assertEquals(NoteDraft.Empty, QuranNotes.validate(""))
    }

    @Test
    fun `a draft is saved trimmed`() {
        val ready = QuranNotes.validate("  وقفة عند الآية  ")
        assertTrue(ready is NoteDraft.Ready)
        assertEquals("وقفة عند الآية", (ready as NoteDraft.Ready).text)
    }

    @Test
    fun `a draft longer than the cap is refused, and the cap is named`() {
        val long = "ا".repeat(QuranNotes.MAX_LENGTH + 1)
        val refused = QuranNotes.validate(long)
        assertTrue(refused is NoteDraft.TooLong)
        assertEquals(QuranNotes.MAX_LENGTH, (refused as NoteDraft.TooLong).limit)
        assertTrue(QuranNotes.validate("ا".repeat(QuranNotes.MAX_LENGTH)) is NoteDraft.Ready)
    }

    @Test
    fun `the stored form survives every character a note can hold`() {
        val awkward = "سطر أول\nسطر ثانٍ؛ فاصلة منقوطة، ثم \\ ثم \u001E و \u001F ونقطة 😌"
        val notes = listOf(
            note(id = "2:255:1000", text = awkward),
            note(id = "1:1:2000", surah = 1, ayah = 1, text = "بِسْمِ ٱللَّهِ", createdAtMillis = 2_000L),
        )
        val restored = QuranNotes.decode(QuranNotes.encode(notes))
        assertEquals(2, restored.size)
        assertEquals(notes.map { it.id }.sorted(), restored.map { it.id }.sorted())
        assertEquals(awkward, restored.first { it.id == "2:255:1000" }.text)
        assertEquals("بِسْمِ ٱللَّهِ", restored.first { it.id == "1:1:2000" }.text)
        assertEquals(1, restored.first { it.id == "1:1:2000" }.surah)
        assertEquals(2_000L, restored.first { it.id == "1:1:2000" }.createdAtMillis)
    }

    @Test
    fun `one damaged record does not take the others with it`() {
        val good = note(id = "3:8:3000", surah = 3, ayah = 8, text = "ربنا لا تزغ قلوبنا", createdAtMillis = 3_000L)
        val encoded = QuranNotes.encode(listOf(good))
        val damaged = "broken\u001E" + encoded
        val restored = QuranNotes.decode(damaged)
        assertEquals(1, restored.size)
        assertEquals(good, restored.first())
        assertTrue("nothing decodes from an empty store", QuranNotes.decode(null).isEmpty())
        assertTrue(QuranNotes.decode("").isEmpty())
    }

    @Test
    fun `a note with no ayah reference is never invented back`() {
        val bad = listOf("x\u001F0\u001F5\u001F1\u001Fنص", "x\u001F2\u001F0\u001F1\u001Fنص", "x\u001F2\u001F5")
        bad.forEach { record -> assertTrue("$record should be dropped", QuranNotes.decode(record).isEmpty()) }
    }

    @Test
    fun `the newest note is first`() {
        val older = note(id = "2:1:100", surah = 2, ayah = 1, createdAtMillis = 100L)
        val newer = note(id = "2:2:200", surah = 2, ayah = 2, createdAtMillis = 200L)
        assertEquals(listOf(newer, older), QuranNotes.newestFirst(listOf(older, newer)))
        assertEquals(listOf(newer, older), QuranNotes.add(listOf(older), newer))
    }

    @Test
    fun `two notes on one ayah stay two notes`() {
        val first = note(id = "2:255:1000", createdAtMillis = 1_000L)
        val second = note(id = "2:255:2000", text = "ووقفة أخرى", createdAtMillis = 2_000L)
        val notes = QuranNotes.add(QuranNotes.add(emptyList(), first), second)
        assertEquals(2, QuranNotes.forAyah(notes, 2, 255).size)
        assertEquals(second, QuranNotes.forAyah(notes, 2, 255).first())
        assertTrue(QuranNotes.forAyah(notes, 2, 254).isEmpty())
    }

    @Test
    fun `deleting one note leaves the other on the same ayah`() {
        val first = note(id = "2:255:1000", createdAtMillis = 1_000L)
        val second = note(id = "2:255:2000", createdAtMillis = 2_000L)
        val left = QuranNotes.remove(listOf(first, second), first.id)
        assertEquals(listOf(second), left)
        assertTrue(QuranNotes.remove(left, "missing").size == 1)
    }

    @Test
    fun `an edit replaces the text and keeps the note's place and time`() {
        val first = note(id = "2:255:1000", createdAtMillis = 1_000L)
        val edited = QuranNotes.edit(listOf(first), first.id, "  نص جديد  ")
        assertEquals("نص جديد", edited.first().text)
        assertEquals(first.id, edited.first().id)
        assertEquals(first.createdAtMillis, edited.first().createdAtMillis)
        assertEquals("an empty edit changes nothing", first, QuranNotes.edit(listOf(first), first.id, "  ").first())
    }

    @Test
    fun `the surah counts are what the list of surahs shows`() {
        val notes = listOf(
            note(id = "2:1:1", surah = 2, ayah = 1, createdAtMillis = 1L),
            note(id = "2:2:2", surah = 2, ayah = 2, createdAtMillis = 2L),
            note(id = "18:10:3", surah = 18, ayah = 10, createdAtMillis = 3L),
        )
        assertEquals(mapOf(2 to 2, 18 to 1), QuranNotes.countsBySurah(notes))
        assertNull(notes.firstOrNull { it.surah == 3 })
    }
}
