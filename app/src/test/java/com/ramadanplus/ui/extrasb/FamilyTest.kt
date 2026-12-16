package com.ramadanplus.ui.extrasb

import com.ramadanplus.data.DataError
import com.ramadanplus.data.fake.InMemoryBackend
import java.util.TimeZone
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The three group features of Phase 13: the shared board, the family challenge and the khatma
 * companion.
 *
 * The ranking, the challenge rules and the khatma arithmetic are pure and are asserted directly.
 * The controller's flows run against the app's in-memory backend for groups and accounts, and
 * against [InMemoryExtrasB] for the three calls the real service implements.
 */
class FamilyTest {

    private val backend = InMemoryBackend()
    private val ahmed = backend.addAccount("أحمد")
    private val sara = backend.addAccount("سارة")
    private val extras = InMemoryExtrasB()

    private fun controller() = FamilyHubController(
        groups = backend.groups,
        accounts = backend.accounts,
        extras = extras,
        clock = { 0L },
        zone = TimeZone.getTimeZone("UTC"),
    )

    // --- the shared board -------------------------------------------------------------------

    @Test
    fun `the board ranks by points, and people on the same points share a rank`() {
        val rows = BoardRanking.rows(
            listOf(
                BoardEntry("u1", "أحمد", null, 120),
                BoardEntry("u2", "سارة", null, 300),
                BoardEntry("u3", "خالد", null, 120),
                BoardEntry("u4", "منى", null, 0),
            ),
        )

        assertEquals("rows come back ranked, so the top row is first", listOf(1, 2, 2, 4), rows.map { it.rank })
        assertEquals(listOf("u2", "u1", "u3", "u4"), rows.map { it.userId })
        assertEquals(540, BoardRanking.total(rows))
        assertEquals("سارة", BoardRanking.leader(rows)?.nameAr)
        assertEquals(4, BoardRanking.rankOf(rows, "u4"))
    }

    @Test
    fun `a member with no name still draws as a member`() {
        val rows = BoardRanking.rows(listOf(BoardEntry("u9", "  ", null, 5)))
        assertEquals("عضو", rows.single().nameAr)
    }

    @Test
    fun `the board is the group's, and an unreadable one says why`() = runBlocking {
        val state = FamilyHubState()
        extras.seedBoard("g1", listOf(BoardEntry(ahmed.id, "أحمد", null, 40)))

        val loaded = controller().loadBoard(state, "g1")
        assertEquals(1, loaded.boardRows.size)
        assertNull(loaded.boardErrorAr)

        val missing = controller().loadBoard(state, "g2")
        assertNull("no rows", missing.boardRows.firstOrNull())
        assertNotNull("and the reason is on screen", missing.boardErrorAr)
    }

    // --- the family challenge ---------------------------------------------------------------

    @Test
    fun `a challenge needs a title, a target and a window that ends after it starts`() {
        val base = ChallengeDraft(
            title = "ختمة العائلة",
            target = ChallengeTarget.QuranPages,
            targetValue = 30,
            startsAt = "2026-12-11T00:00:00Z",
            endsAt = "2027-01-10T00:00:00Z",
        )

        assertEquals(ChallengeRules.Verdict.Ok, ChallengeRules.check(base))
        assertTrue(ChallengeRules.check(base.copy(title = " ")) is ChallengeRules.Verdict.Problem)
        assertTrue(ChallengeRules.check(base.copy(targetValue = 0)) is ChallengeRules.Verdict.Problem)
        assertTrue(
            "an end before the start is refused, not sent and rejected later",
            ChallengeRules.check(base.copy(endsAt = "2026-12-01T00:00:00Z")) is ChallengeRules.Verdict.Problem,
        )
        assertTrue(ChallengeRules.check(base.copy(endsAt = "")) is ChallengeRules.Verdict.Problem)
    }

    @Test
    fun `progress is a whole percent that never passes a hundred`() {
        assertEquals(0, ChallengeMath.percent(0, 30))
        assertEquals(50, ChallengeMath.percent(15, 30))
        assertEquals(100, ChallengeMath.percent(30, 30))
        assertEquals("more than the target still reads as complete", 100, ChallengeMath.percent(90, 30))
        assertEquals("a target of zero cannot divide", 0, ChallengeMath.percent(5, 0))
    }

    @Test
    fun `the days left are calendar days, counted from today`() {
        assertEquals(30, ChallengeMath.daysLeft("2027-01-10T00:00:00Z", "2026-12-11"))
        assertEquals(0, ChallengeMath.daysLeft("2026-12-11T00:00:00Z", "2026-12-11"))
        assertEquals(-1, ChallengeMath.daysLeft("2026-12-10T00:00:00Z", "2026-12-11"))
        assertEquals("باقي يوم واحد.", ChallengeMath.windowAr(1))
        assertEquals("انتهى التحدي.", ChallengeMath.windowAr(-2))
        assertNull(ChallengeMath.daysLeft("not a date", "2026-12-11"))
    }

    @Test
    fun `iso days add up across month and year ends`() {
        assertEquals("2027-01-01", IsoDates.plusDays("2026-12-31", 1))
        assertEquals("2026-12-01", IsoDates.plusDays("2026-11-30", 1))
        assertEquals("2028-02-29", IsoDates.plusDays("2028-02-28", 1))
        assertEquals(1, IsoDates.dayNumber("1970-01-02"))
        assertEquals(0, IsoDates.dayNumber("1970-01-01"))
    }

    @Test
    fun `creating a challenge remembers it, and it can be read back`() = runBlocking {
        backend.signInAs(ahmed.id)
        val group = backend.groups.create("العائلة").let { (it as com.ramadanplus.data.DataResult.Success).value }
        extras.seedMembers(group.id, listOf(ahmed.id to "أحمد"))

        val hub = controller()
        var state = hub.load()
        assertEquals("the group the family made", group.id, state.selectedGroupId)
        assertEquals("who is asking", ahmed.id, state.myUserId)

        state = state.copy(
            draft = ChallengeDraft(
                title = "ختمة العائلة",
                target = ChallengeTarget.QuranPages,
                targetValue = 30,
                startsAt = "2026-12-11T00:00:00Z",
                endsAt = "2027-01-10T00:00:00Z",
            ),
        )
        state = hub.createChallenge(state, group.id)

        assertNotNull(state.challenge)
        assertEquals("ختمة العائلة", state.challenge?.title)
        assertEquals("the draft clears once it is a challenge", "", state.draft.title)

        val reloaded = hub.loadChallenge(state, group.id)
        assertEquals("the challenge this phone made is found again", "ch_1", reloaded.challenge?.id)
    }

    @Test
    fun `a member who did not create the challenge still finds it in the group's list`() = runBlocking {
        backend.signInAs(ahmed.id)
        val group = backend.groups.create("العائلة").let { (it as com.ramadanplus.data.DataResult.Success).value }
        extras.seedMembers(group.id, listOf(ahmed.id to "أحمد"))

        // One member makes the challenge; this phone has no memory of it, which is what a second
        // member's phone looks like.
        val made = controller().let { hub ->
            hub.createChallenge(
                hub.load().copy(
                    draft = ChallengeDraft(
                        title = "ختمة العائلة",
                        target = ChallengeTarget.QuranPages,
                        targetValue = 30,
                        startsAt = "2026-12-11T00:00:00Z",
                        endsAt = "2027-01-10T00:00:00Z",
                    ),
                ),
                group.id,
            )
        }
        assertNotNull(made.challenge)

        val fresh = controller()
        val found = fresh.loadChallenge(FamilyHubState(), group.id)
        assertEquals("the group's own list names it", made.challenge?.id, found.challenge?.id)
        assertEquals("ختمة العائلة", found.challenge?.title)
        assertNull("and it is not an error", found.challengeErrorAr)
    }

    @Test
    fun `a group with no challenge says so instead of showing an error`() = runBlocking {
        val state = controller().loadChallenge(FamilyHubState(), "g-none")
        assertNull(state.challenge)
        assertNull("not a failure", state.challengeErrorAr)
        assertNotNull("it is a note", state.challengeNoteAr)
    }

    // --- the khatma companion ---------------------------------------------------------------

    @Test
    fun `my share, my next page and what is left come from the assignments`() {
        val khatma = GroupKhatma(
            id = "k1",
            groupId = "g1",
            totalPages = 604,
            pagesRead = 210,
            assignments = listOf(
                KhatmaAssignment("u1", "أحمد", 1, 202, 210),
                KhatmaAssignment("u2", "سارة", 203, 404, 0),
                KhatmaAssignment("u3", "خالد", 405, 604, 0),
            ),
            createdAt = null,
        )

        val view = KhatmaMath.view(khatma, "u1")

        assertEquals(202, view.myAssignment?.pages)
        assertEquals(0, view.myPagesLeft)
        assertNull("nothing left, so there is no next page", view.myNextPage)
        assertEquals(34, view.percent)
        assertEquals("the member who read the most is first", "u1", view.members.first().userId)
        assertTrue(view.mineAr.contains("أتممت"))

        val saraView = KhatmaMath.view(khatma, "u2")
        assertEquals(203, saraView.myNextPage)
        assertEquals(202, saraView.myPagesLeft)
        assertEquals("the closest to finishing is named first", "u3", KhatmaMath.behind(khatma).first().userId)
    }

    @Test
    fun `a progress tap never asks for more pages than are left`() {
        val khatma = GroupKhatma(
            id = "k1",
            groupId = "g1",
            totalPages = 604,
            pagesRead = 0,
            assignments = listOf(KhatmaAssignment("u1", "أحمد", 1, 3, 0)),
            createdAt = null,
        )
        val view = KhatmaMath.view(khatma, "u1")

        assertEquals("three pages left, so a five page tap asks for three", 3, KhatmaMath.pagesToReport(view, 5))
        assertEquals(0, KhatmaMath.pagesToReport(view, 0))
        assertEquals(0, KhatmaMath.pagesToReport(view.copy(myPagesLeft = 0), 5))
    }

    @Test
    fun `starting a khatma deals every page, and reporting moves the group's total`() = runBlocking {
        backend.signInAs(ahmed.id)
        val group = backend.groups.create("العائلة").let { (it as com.ramadanplus.data.DataResult.Success).value }
        extras.seedMembers(group.id, listOf(ahmed.id to "أحمد", sara.id to "سارة"))
        extras.me = ahmed.id

        var state = controller().load()
        state = controller().startKhatma(state, group.id)

        val khatma = state.khatma
        assertNotNull(khatma)
        assertEquals(604, khatma?.totalPages)
        assertEquals("every page is somebody's", 604, khatma!!.members.sumOf { it.pages })
        assertEquals("I am on the board", ahmed.id, khatma.myAssignment?.userId)

        state = controller().reportPages(state, group.id, 5)
        assertEquals(5, state.khatma?.pagesRead)
        assertEquals(5, state.khatma?.myAssignment?.pagesRead)
        assertNotNull(state.khatmaNoteAr)
    }

    @Test
    fun `a group with no khatma offers to start one, not an error`() = runBlocking {
        val state = controller().loadKhatma(FamilyHubState(myUserId = ahmed.id), "g-empty")
        assertNull(state.khatma)
        assertNull(state.khatmaErrorAr)
        assertNotNull(state.khatmaNoteAr)
    }

    @Test
    fun `a refused call is reported with the server's reason`() = runBlocking {
        backend.signInAs(ahmed.id)
        val group = backend.groups.create("العائلة").let { (it as com.ramadanplus.data.DataResult.Success).value }
        extras.failNext = DataError.Forbidden("not an admin")

        val state = controller().startKhatma(FamilyHubState(myUserId = ahmed.id), group.id)

        assertNotNull(state.khatmaErrorAr)
        assertTrue(state.khatmaErrorAr!!.contains("أعضاء المجموعة"))
    }

    @Test
    fun `a phone with no groups is told where to make one`() = runBlocking {
        backend.signInAs(ahmed.id)
        val state = controller().load()
        assertTrue(state.groups.isEmpty())
        assertNotNull(state.noGroupsAr)
        assertFalse(state.canCreate)
    }
}
