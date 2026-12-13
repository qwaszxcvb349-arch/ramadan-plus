package com.ramadanplus.ui.invite

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The QR encoder, on the JVM.
 *
 * The first test pins one whole symbol: every module of the code for `RM7K2Q` is written out,
 * so a change to the block tables, the mask scoring or the placement shows up as a failing row
 * and not as a code that looks fine on a phone and will not scan. That matrix was decoded back to
 * the same text by an independent QR reader before it was written here.
 */
class QrCodeTest {

    @Test
    fun `a friend code comes out as the symbol it was checked against`() {
        val code = QrCode.encode("RM7K2Q")
        assertNotNull(code)
        assertEquals(1, code!!.version)
        assertEquals(21, code.size)
        val expected = listOf(
            "111111100111101111111",
            "100000100010101000001",
            "101110101101001011101",
            "101110101110101011101",
            "101110101111101011101",
            "100000101100101000001",
            "111111101010101111111",
            "000000001001100000000",
            "101111100110101111100",
            "010101011000100101000",
            "110100101011010011110",
            "110001010000000110101",
            "000111111011010011000",
            "000000001011111101110",
            "111111100100101101010",
            "100000101101111001101",
            "101110101100100100110",
            "101110101100100000000",
            "101110101101010001000",
            "100000100110000110100",
            "111111101011010101010",
        )
        for (row in 0 until code.size) {
            val drawn = buildString {
                for (column in 0 until code.size) append(if (code.isDark(row, column)) '1' else '0')
            }
            assertEquals("row $row", expected[row], drawn)
        }
    }

    @Test
    fun `the version grows with the text and stops at ten`() {
        assertEquals(1, QrCode.versionFor("RM7K2Q"))
        assertEquals(3, QrCode.versionFor("https://ramadan.plus/j/B4JN2M"))
        // 213 bytes is what version 10 holds at level M; one more byte does not fit.
        assertNotNull(QrCode.versionFor("A".repeat(213)))
        assertNull(QrCode.versionFor("A".repeat(214)))
        assertNull(QrCode.encode("A".repeat(214)))
    }

    @Test
    fun `every version draws its own size and a mask inside the eight`() {
        val lengths = listOf(1, 10, 30, 45, 60, 90, 110, 130, 160, 190, 210)
        for (length in lengths) {
            val code = QrCode.encode("A".repeat(length))
            assertNotNull("length $length", code)
            assertEquals(17 + code!!.version * 4, code.size)
            assertTrue(code.mask in 0..7)
        }
    }

    @Test
    fun `the three finder patterns are where a camera looks for them`() {
        val code = QrCode.encode("RM7K2Q")!!
        // The top-left corner of each finder is dark, and the ring around it alternates.
        assertEquals(true, code.isDark(0, 0))
        assertEquals(false, code.isDark(1, 1))
        assertEquals(true, code.isDark(2, 2))
        assertEquals(true, code.isDark(0, code.size - 7))
        assertEquals(true, code.isDark(code.size - 7, 0))
        // The dark module the spec puts beside the bottom-left finder is always dark.
        assertEquals(true, code.isDark(code.size - 8, 8))
    }
}
