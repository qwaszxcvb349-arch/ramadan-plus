package com.ramadanplus.core.quran

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The fixture is synthetic ASCII on purpose: no Quran Foundation content is stored in the repo. */
class PrintedPageParserTest {
    private val body = """
        {"verses":[
          {"verse_key":"2:6","words":[
            {"position":1,"line_number":1,"text_qpc_hafs":"aaa","char_type_name":"word"},
            {"position":2,"line_number":2,"text_qpc_hafs":"bbb","char_type_name":"word"},
            {"position":3,"line_number":2,"text_qpc_hafs":"6","char_type_name":"end"}]},
          {"verse_key":"2:7","words":[
            {"position":1,"line_number":2,"text_qpc_hafs":"ccc","char_type_name":"word"},
            {"position":2,"line_number":4,"text_qpc_hafs":"7","char_type_name":"end"}]}
        ]}
    """.trimIndent()

    @Test
    fun linesAreGroupedByTheirPrintedLineNumberInOrder() {
        val page = PrintedPageParser.parse(3, body)
        assertNotNull(page)
        assertEquals(listOf(1, 2, 4), page!!.lines.keys.toList())
        assertEquals(listOf("bbb", "6", "ccc"), page.lines.getValue(2).map { it.text })
    }

    @Test
    fun theAyahEndMarkerAndItsAyahAreRecorded() {
        val page = PrintedPageParser.parse(3, body)!!
        val end = page.lines.getValue(2)[1]
        assertTrue(end.isAyahEnd)
        assertEquals(2 to 6, end.surah to end.ayah)
        assertFalse(page.lines.getValue(2)[0].isAyahEnd)
    }

    @Test
    fun aBodyWithoutTheExpectedShapeIsNullSoTheTanzilViewTakesOver() {
        assertNull(PrintedPageParser.parse(3, "not json"))
        assertNull(PrintedPageParser.parse(3, """{"verses":[]}"""))
        assertNull(PrintedPageParser.parse(3, """{"verses":[{"verse_key":"2:6","words":[{"line_number":99,"text_qpc_hafs":"x"}]}]}"""))
    }
}
