package com.ramadanplus.ui.groups

import com.ramadanplus.data.DataError
import com.ramadanplus.data.model.GroupMember
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The rules behind the two group screens, on the JVM.
 *
 * The join code gets the most attention because it is the one thing a person has to move between
 * two phones by hand: it has to survive an Arabic keyboard, spaces, dashes and lower case, and it
 * has to be drawn so a right-to-left paragraph cannot shuffle it.
 */
class GroupsFormatTest {

    @Test
    fun `a typed code is normalised whatever the keyboard did`() {
        assertEquals("B4JN2M", GroupsFormat.normalizeJoinCode("B4JN2M"))
        assertEquals("B4JN2M", GroupsFormat.normalizeJoinCode("b4j n2m"))
        assertEquals("B4JN2M", GroupsFormat.normalizeJoinCode(" B4J-N2M "))
        assertEquals("B4JN2M", GroupsFormat.normalizeJoinCode("b4j\u00A0n2m"))
        assertEquals("", GroupsFormat.normalizeJoinCode("   "))
    }

    @Test
    fun `Arabic-Indic and Persian digits read as the digits they are`() {
        // An Arabic keyboard types ٤ and ٢, not 4 and 2, and the code is Latin.
        assertEquals("B42N2M", GroupsFormat.normalizeJoinCode("B٤٢N٢M"))
        assertEquals("B42N2M", GroupsFormat.normalizeJoinCode("B۴۲N۲M"))
        assertEquals("123", GroupsFormat.normalizeJoinCode("١٢٣"))
    }

    @Test
    fun `the code is shown in groups of three`() {
        assertEquals("B4J N2M", GroupsFormat.formatJoinCode("B4JN2M"))
        assertEquals("B4J N2", GroupsFormat.formatJoinCode("b4jn2"))
        assertEquals("B4J N2M 7", GroupsFormat.formatJoinCode("B4JN2M7"))
        assertEquals("", GroupsFormat.formatJoinCode(""))
    }

    @Test
    fun `the displayed code is isolated so RTL text cannot reorder it`() {
        val shown = GroupsFormat.isolatedJoinCode("B4JN2M")
        assertEquals("\u2066B4J N2M\u2069", shown)
        assertEquals("", GroupsFormat.isolatedJoinCode(""))
    }

    @Test
    fun `characters that are easy to misread are flagged, ordinary ones are not`() {
        assertFalse(GroupsFormat.hasAmbiguousCharacters("B4JN2M"))
        assertTrue(GroupsFormat.hasAmbiguousCharacters("B4J0N2M"))
        assertTrue(GroupsFormat.hasAmbiguousCharacters("B4JON2M"))
        assertTrue(GroupsFormat.hasAmbiguousCharacters("B4J1N2M"))
        assertTrue(GroupsFormat.hasAmbiguousCharacters("B4JIN2M"))
    }

    @Test
    fun `an empty or very short code is refused before it is sent`() {
        assertEquals("اكتب كود المجموعة", GroupsFormat.joinCodeProblem("   "))
        assertEquals("الكود أقصر من أن يكون صحيحًا", GroupsFormat.joinCodeProblem("ab"))
        assertNull(GroupsFormat.joinCodeProblem("B4JN2M"))
        assertNull("the check runs on the normalised code", GroupsFormat.joinCodeProblem(" b4j n2m "))
    }

    @Test
    fun `the member count reads as Arabic, with Arabic-Indic figures`() {
        assertEquals("لا أعضاء", GroupsFormat.membersLine(0))
        assertEquals("عضو واحد", GroupsFormat.membersLine(1))
        assertEquals("عضوان", GroupsFormat.membersLine(2))
        assertEquals("٣ أعضاء", GroupsFormat.membersLine(3))
        assertEquals("١٠ أعضاء", GroupsFormat.membersLine(10))
        assertEquals("١١ عضوًا", GroupsFormat.membersLine(11))
        assertEquals("١٢٥ عضوًا", GroupsFormat.membersLine(125))
    }

    @Test
    fun `a role reads in Arabic and an unknown one is left as the server sent it`() {
        assertEquals("المالك", GroupsFormat.roleLabel("owner"))
        assertEquals("مشرف", GroupsFormat.roleLabel("admin"))
        assertEquals("عضو", GroupsFormat.roleLabel("member"))
        assertEquals("auditor", GroupsFormat.roleLabel("auditor"))
    }

    @Test
    fun `the owner comes first, then admins, then members by name`() {
        val members = listOf(
            GroupMember("u3", "بهاء", null, "member", null, 10),
            GroupMember("u1", "أحمد", null, "owner", null, 90),
            GroupMember("u2", "سارة", null, "admin", null, 50),
            GroupMember("u4", "آية", null, "member", null, 5),
        )
        assertEquals(
            listOf("أحمد", "سارة", "آية", "بهاء"),
            GroupsFormat.sortMembers(members).map { it.displayName },
        )
    }

    @Test
    fun `the member search keeps the order it was given and only narrows it`() {
        val members = listOf(
            GroupMember("u1", "أحمد", null, "owner", null, 90),
            GroupMember("u2", "سارة", null, "admin", null, 50),
            GroupMember("u3", "بهاء", null, "member", null, 10),
        )
        // An empty field, and a field holding only spaces, show the roster untouched.
        assertEquals(members, GroupsFormat.filterMembers(members, ""))
        assertEquals(members, GroupsFormat.filterMembers(members, "   "))
        // A fragment finds the member, and the order is the caller's, not the filter's.
        assertEquals(listOf("سارة"), GroupsFormat.filterMembers(members, "سار").map { it.displayName })
        // A name that is not in the roster comes back empty rather than as everybody.
        assertEquals(1, GroupsFormat.filterMembers(members, "بهاء").size)
        assertTrue(GroupsFormat.filterMembers(members, "يوسف").isEmpty())
    }

    @Test
    fun `a latin name matches whatever case it was typed in`() {
        val members = listOf(
            GroupMember("u1", "Noor", null, "member", null, 0),
            GroupMember("u2", "سارة", null, "member", null, 0),
        )
        assertEquals(listOf("Noor"), GroupsFormat.filterMembers(members, "noo").map { it.displayName })
        assertEquals(listOf("Noor"), GroupsFormat.filterMembers(members, "NOO").map { it.displayName })
    }

    @Test
    fun `a share message carries the group name and the grouped code`() {
        val text = GroupsFormat.shareText("عيلة رمضان", "B4JN2M")
        assertTrue(text.contains("عيلة رمضان"))
        assertTrue(text.contains("B4J N2M"))
    }

    @Test
    fun `every failure has its own Arabic line, and none of them is blank`() {
        val errors = listOf(
            DataError.Validation("bad body"),
            DataError.Unauthorized("no session"),
            DataError.TokenExpired("stale"),
            DataError.Forbidden("not allowed"),
            DataError.NotFound("group"),
            DataError.Conflict("already a member"),
            DataError.RateLimited(30, "slow down"),
            DataError.Transport("no network"),
            DataError.Malformed("bad json"),
            DataError.NotConfigured("groups.mine"),
            DataError.AssistantUnavailable("model down"),
            DataError.Server(500, "internal", "boom"),
        )
        val lines = errors.map { GroupsFormat.errorText(it) }
        for (line in lines) {
            assertTrue("blank line for a failure", line.isNotBlank())
            assertTrue("not Arabic: $line", line.any { it in '\u0600'..'\u06FF' })
        }
        assertEquals("every failure gets its own copy", lines.size, lines.toSet().size)
        assertFalse(lines.any { it.contains("bad body") || it.contains("no session") })
    }
}
