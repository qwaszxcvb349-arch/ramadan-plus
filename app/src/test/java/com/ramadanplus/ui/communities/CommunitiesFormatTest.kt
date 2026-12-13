package com.ramadanplus.ui.communities

import com.ramadanplus.data.DataError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The rules behind the community and channel screens, on the JVM.
 *
 * The counts get the most attention because §30 exists precisely because the reference printed the
 * same kind of number four different ways on one screen, and because a count is the one thing on
 * these pages a person reads at a glance.
 */
class CommunitiesFormatTest {

    private val arabic = CommunitiesCopy(true)
    private val english = CommunitiesCopy(false)

    @Test
    fun `Arabic is the default and English is the mirror`() {
        assertTrue(CommunitiesCopy.forLanguage("ar").arabic)
        assertTrue(CommunitiesCopy.forLanguage("ar-EG").arabic)
        assertTrue(CommunitiesCopy.forLanguage("fr").arabic)
        assertEquals(false, CommunitiesCopy.forLanguage("en").arabic)
        assertEquals(false, CommunitiesCopy.forLanguage("en-GB").arabic)
    }

    @Test
    fun `digits follow the interface language`() {
        assertEquals("٤٢", arabic.digits(42))
        assertEquals("42", english.digits(42))
    }

    @Test
    fun `a big count is shortened to one decimal and a thousand`() {
        assertEquals("٩٩٩", arabic.count(999))
        assertEquals("١ ألف", arabic.count(1000))
        assertEquals("١.٩ ألف", arabic.count(1900))
        assertEquals("٨.٢ ألف", arabic.count(8200))
        assertEquals("١٢.٤ ألف", arabic.count(12400))
        assertEquals("٣١ ألف", arabic.count(31000))
        assertEquals("8.2K", english.count(8200))
        assertEquals("31K", english.count(31000))
    }

    @Test
    fun `the letter counter is in the interface digits and isolated`() {
        assertEquals("\u2066٠/١٠٠\u2069", arabic.letterCounter(0, 100))
        assertEquals("\u2066١٢/١٠٠\u2069", arabic.letterCounter(12, 100))
        assertEquals("\u20660/100\u2069", english.letterCounter(0, 100))
    }

    @Test
    fun `small counts are whole and agree with what they count`() {
        assertEquals("مفيش أعضاء", arabic.membersLine(0))
        assertEquals("عضو واحد", arabic.membersLine(1))
        assertEquals("عضوان", arabic.membersLine(2))
        assertEquals("٤ أعضاء", arabic.membersLine(4))
        assertEquals("٤٥ عضوًا", arabic.membersLine(45))
        assertEquals("1 member", english.membersLine(1))
        assertEquals("4 members", english.membersLine(4))

        assertEquals("جروب واحد", arabic.groupsLine(1))
        assertEquals("جروبين", arabic.groupsLine(2))
        assertEquals("٤ جروبات", arabic.groupsLine(4))
        assertEquals("4 groups", english.groupsLine(4))

        assertEquals("مفيش متابعين", arabic.followersLine(0))
        assertEquals("متابع واحد", arabic.followersLine(1))
        assertEquals("٨.٢ ألف متابع", arabic.followersLine(8200))
        assertEquals("8.2K followers", english.followersLine(8200))
    }

    @Test
    fun `a community says what it is and how many groups it holds`() {
        assertEquals("مجتمع · ٤ جروبات", arabic.communitySubtitle(4))
        assertEquals("Community · 4 groups", english.communitySubtitle(4))
    }

    @Test
    fun `the reaction bar puts the biggest count first`() {
        val sorted = CommunitiesFormat.sortReactions(
            listOf(
                ChannelReaction(ChannelReactionKind.Heart, 124),
                ChannelReaction(ChannelReactionKind.Like, 8200),
            ),
        )
        assertEquals(ChannelReactionKind.Like, sorted[0].kind)
        assertEquals(ChannelReactionKind.Heart, sorted[1].kind)
    }

    @Test
    fun `a tie keeps the heart before the like`() {
        val sorted = CommunitiesFormat.sortReactions(
            listOf(
                ChannelReaction(ChannelReactionKind.Heart, 6),
                ChannelReaction(ChannelReactionKind.Like, 6),
            ),
        )
        assertEquals(ChannelReactionKind.Heart, sorted[0].kind)
        assertEquals(ChannelReactionKind.Like, sorted[1].kind)
    }

    @Test
    fun `a name is blank, too long, or fine`() {
        assertEquals(NameProblem.Blank, CommunitiesFormat.nameProblem("   "))
        assertEquals(NameProblem.TooLong, CommunitiesFormat.nameProblem("م".repeat(101)))
        assertNull(CommunitiesFormat.nameProblem("م".repeat(100)))
        assertNull(CommunitiesFormat.nameProblem("مجتمع القراءة"))
    }

    @Test
    fun `an age is a bucket, and a clock that is ahead reads as now`() {
        val now = 1_800_000_000_000L
        assertEquals(TimeBucket.JustNow, CommunitiesFormat.relativeBucket(now, now - 30_000L))
        assertEquals(TimeBucket.JustNow, CommunitiesFormat.relativeBucket(now, now + 60_000L))
        assertEquals(TimeBucket.Minutes(5), CommunitiesFormat.relativeBucket(now, now - 5L * 60_000L))
        assertEquals(TimeBucket.Hours(3), CommunitiesFormat.relativeBucket(now, now - 3L * 3_600_000L))
        assertEquals(TimeBucket.Yesterday, CommunitiesFormat.relativeBucket(now, now - 30L * 3_600_000L))
        assertTrue(
            CommunitiesFormat.relativeBucket(now, now - 10L * 24L * 3_600_000L) is TimeBucket.Older,
        )
    }

    @Test
    fun `the initials are the first letter of the first two words`() {
        assertEquals("ما", CommunitiesFormat.initials("مجتمع القراءة"))
        assertEquals("RC", CommunitiesFormat.initials("Reading Circle"))
        assertEquals("", CommunitiesFormat.initials("   "))
    }

    @Test
    fun `a failure the server has no endpoint for says so instead of showing an empty list`() {
        val missing = DataError.NotConfigured("communities.list")
        assertEquals("المجتمعات والقنوات لسه مش على الخادم.", arabic.errorLabel(missing))
        assertEquals("Communities and channels are not on the server yet.", english.errorLabel(missing))
    }

    @Test
    fun `time labels are written in the interface's digits`() {
        assertEquals("الآن", arabic.timeLabel(TimeBucket.JustNow))
        assertEquals("٥ د", arabic.timeLabel(TimeBucket.Minutes(5)))
        assertEquals("5m", english.timeLabel(TimeBucket.Minutes(5)))
        assertEquals("\u2066١٢/٣\u2069", arabic.timeLabel(TimeBucket.Older(day = 12, month = 3)))
    }
}
