package com.ramadanplus.ui.extras.status

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What a status is, what the app refuses to write, and how the list is ordered.
 *
 * The status is the profile's own line (`PATCH /me` with `bio`), so the rules here are the rules
 * the server will hold the app to: short, one line, and clearable.
 */
class FriendStatusTest {

    @Test
    fun `the presets are unique, short and Arabic`() {
        assertTrue("a person needs something to tap", FriendStatus.presets.size >= 6)
        assertEquals(FriendStatus.presets.size, FriendStatus.presets.map { it.id }.toSet().size)
        FriendStatus.presets.forEach { preset ->
            assertTrue("${preset.id} has no text", preset.textAr.isNotBlank())
            assertTrue(
                "${preset.id} is longer than the cap",
                preset.textAr.length <= FriendStatus.MAX_LENGTH,
            )
            assertTrue(
                "${preset.id} must be Arabic: ${preset.textAr}",
                preset.textAr.any { it in 'ء'..'ي' },
            )
            assertTrue(
                "${preset.id} must be writable as it stands",
                FriendStatus.validate(preset.textAr) is StatusDraft.Ready,
            )
        }
    }

    @Test
    fun `a blank line clears the status instead of failing`() {
        assertEquals(StatusDraft.Clear, FriendStatus.validate(null))
        assertEquals(StatusDraft.Clear, FriendStatus.validate(""))
        assertEquals(StatusDraft.Clear, FriendStatus.validate("   "))
        assertEquals(StatusDraft.Clear, FriendStatus.validate("\n"))
    }

    @Test
    fun `a status is saved trimmed, and a line break is flattened rather than refused`() {
        assertEquals(StatusDraft.Ready("صائم"), FriendStatus.validate("  صائم  "))
        assertEquals(StatusDraft.Ready("صائم اليوم"), FriendStatus.validate("صائم\nاليوم"))
        assertEquals(StatusDraft.Ready("صائم اليوم"), FriendStatus.validate("صائم\r\nاليوم"))
    }

    @Test
    fun `a status longer than the cap is refused and the cap is named`() {
        val long = "ا".repeat(FriendStatus.MAX_LENGTH + 1)
        val refused = FriendStatus.validate(long)
        assertTrue(refused is StatusDraft.TooLong)
        assertEquals(FriendStatus.MAX_LENGTH, (refused as StatusDraft.TooLong).limit)
        assertTrue(FriendStatus.validate("ا".repeat(FriendStatus.MAX_LENGTH)) is StatusDraft.Ready)
    }

    @Test
    fun `an empty stored line is no status at all`() {
        assertNull(FriendStatus.visible(null))
        assertNull(FriendStatus.visible(""))
        assertNull(FriendStatus.visible("   "))
        assertEquals("أقرأ القرآن", FriendStatus.visible("  أقرأ القرآن "))
    }

    @Test
    fun `friends with a status come first, then the rest by name`() {
        val rows = listOf(
            StatusRow("u1", "بدر", null, null),
            StatusRow("u2", "أحمد", "ahmad", "صائم"),
            StatusRow("u3", "تمام", null, "   "),
            StatusRow("u4", "خالد", null, "في المسجد"),
        )
        val ordered = FriendStatus.order(rows)
        assertEquals(listOf("u2", "u4", "u1", "u3"), ordered.map { it.userId })
        assertEquals(
            "two friends with a status keep a stable order between them",
            listOf("u2", "u4"),
            ordered.take(2).map { it.userId },
        )
        assertEquals(2, FriendStatus.withStatus(rows))
    }
}
