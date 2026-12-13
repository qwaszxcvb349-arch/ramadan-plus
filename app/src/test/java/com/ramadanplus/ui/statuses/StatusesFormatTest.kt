package com.ramadanplus.ui.statuses

import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The words and numbers under a status, held still.
 *
 * Every case here is a sentence a person reads on the screen and could be misled by: a countdown
 * that rounds the wrong way, a "yesterday" on today's status, a number in the wrong digits. The zone
 * is UTC in every call so the answers do not depend on the machine that runs them.
 */
class StatusesFormatTest {

    private val utc: TimeZone = TimeZone.getTimeZone("UTC")

    @Test
    fun digits_are_arabic_indic() {
        assertEquals("٠", StatusesFormat.arabic(0))
        assertEquals("٥", StatusesFormat.arabic(5))
        assertEquals("٢٤", StatusesFormat.arabic(24))
    }

    @Test
    fun iso_reads_the_shapes_the_server_sends() {
        // The shape the backend sends today, with milliseconds and a Z.
        assertEquals(1_797_187_200_000L, StatusesFormat.isoMillis("2026-12-13T18:40:00.000Z"))
        // The same instant without the fraction, and without the Z.
        assertEquals(1_797_187_200_000L, StatusesFormat.isoMillis("2026-12-13T18:40:00Z"))
        assertEquals(1_797_187_200_000L, StatusesFormat.isoMillis("2026-12-13T18:40:00"))
        // A value that cannot be read must not turn into "expired" on a screen.
        assertNull(StatusesFormat.isoMillis(null))
        assertNull(StatusesFormat.isoMillis(""))
        assertNull(StatusesFormat.isoMillis("not a date"))
    }

    @Test
    fun clock_says_the_hour_in_the_phones_zone() {
        assertEquals("٦:٤٠ م", StatusesFormat.clock("2026-12-13T18:40:00.000Z", utc))
        assertEquals("٥:٠٧ ص", StatusesFormat.clock("2026-12-13T05:07:00Z", utc))
        // Midnight is twelve, not zero: «٠:٠٠ ص» is not how a clock reads.
        assertEquals("١٢:٠٠ ص", StatusesFormat.clock("2026-12-13T00:00:00Z", utc))
        assertEquals("١٢:٣٠ م", StatusesFormat.clock("2026-12-13T12:30:00Z", utc))
        assertNull(StatusesFormat.clock(null, utc))
    }

    @Test
    fun countdown_counts_what_is_left() {
        val now = StatusesFormat.isoMillis("2026-12-13T18:40:00.000Z")!!
        // A full day is «٢٤ س», not «٢٣ س ٥٩ د».
        assertEquals("بتتشال بعد ٢٤ س", StatusesFormat.leftText("2026-12-14T18:40:00.000Z", now))
        assertEquals("بتتشال بعد ٢٣ س ٣٠ د", StatusesFormat.leftText("2026-12-14T18:10:00.000Z", now))
        assertEquals("بتتشال بعد ٤٥ د", StatusesFormat.leftText("2026-12-13T19:25:00.000Z", now))
        assertEquals("بتتشال بعد ١ س", StatusesFormat.leftText("2026-12-13T19:40:00.000Z", now))
    }

    @Test
    fun countdown_is_honest_at_both_ends() {
        val now = StatusesFormat.isoMillis("2026-12-13T18:40:00.000Z")!!
        assertEquals("خلصت", StatusesFormat.leftText("2026-12-13T18:40:00.000Z", now))
        assertEquals("خلصت", StatusesFormat.leftText("2026-12-13T18:39:00.000Z", now))
        // No expiry in the answer: say nothing rather than invent a countdown.
        assertNull(StatusesFormat.leftText(null, now))
        assertNull(StatusesFormat.leftText("garbage", now))
    }

    @Test
    fun day_word_is_relative_to_the_reader() {
        val now = StatusesFormat.isoMillis("2026-12-13T18:40:00.000Z")!!
        assertEquals("النهاردة", StatusesFormat.dayWord("2026-12-13T01:00:00Z", now, utc))
        assertEquals("امبارح", StatusesFormat.dayWord("2026-12-12T23:59:00Z", now, utc))
        assertEquals("١١/١٢", StatusesFormat.dayWord("2026-12-11T10:00:00Z", now, utc))
        assertNull(StatusesFormat.dayWord(null, now, utc))
    }

    @Test
    fun published_line_joins_the_time_and_the_countdown() {
        val now = StatusesFormat.isoMillis("2026-12-13T18:40:00.000Z")!!
        assertEquals(
            "اتنشرت النهاردة ٦:٤٠ م · بتتشال بعد ٢٤ س",
            StatusesFormat.publishedLine(
                createdAt = "2026-12-13T18:40:00.000Z",
                expiresAt = "2026-12-14T18:40:00.000Z",
                nowMillis = now,
                zone = utc,
            ),
        )
        // No readable expiry: the publication line stands alone rather than ending in a dangling dot.
        assertEquals(
            "اتنشرت النهاردة ٦:٤٠ م",
            StatusesFormat.publishedLine("2026-12-13T18:40:00.000Z", null, now, utc),
        )
    }

    @Test
    fun viewers_line_reads_as_a_sentence() {
        assertEquals("لسه محدش شافها", StatusesFormat.viewersText(0))
        assertEquals("شاهدها ٥", StatusesFormat.viewersText(5))
        assertEquals("شاهدها ١٢", StatusesFormat.viewersText(12))
    }
}
