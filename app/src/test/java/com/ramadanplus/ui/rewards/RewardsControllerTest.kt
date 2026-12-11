package com.ramadanplus.ui.rewards

import com.ramadanplus.data.fake.InMemoryBackend
import com.ramadanplus.data.fake.InMemoryPointsApi
import com.ramadanplus.data.model.PointsEventKind
import com.ramadanplus.data.model.RewardItem
import java.util.TimeZone
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The rewards calls, driven against the in-memory backend through the same
 * [com.ramadanplus.data.api.PointsApi] interface the app uses.
 *
 * What is under test is the controller: which state it builds from an answer, and what it does
 * with a refusal. The fake is a real implementation of the contract's rules (points thresholds, a
 * rule everybody has, and the counters a test can set), so a controller that invented a number or
 * treated a locked reward as earned would fail here.
 */
class RewardsControllerTest {

    private var now = 1_800_000_000_000L
    private val backend = InMemoryBackend(clock = { now += 1_000; now })
    private val ahmed = backend.addAccount("أحمد")
    private val cairo = TimeZone.getTimeZone("Africa/Cairo")

    private fun controller() = RewardsController(backend.points)

    /** The counters the fake cannot read from a ledger: Fajr days and finished khatmas. */
    private val fakeRewards get() = (backend.points as InMemoryPointsApi).rewards

    @Test
    fun `a signed-out account is told it needs a session, not given a zero balance`() = runBlocking {
        val state = controller().load()

        assertTrue(state is RewardsUiState.Unavailable)
        val unavailable = state as RewardsUiState.Unavailable
        assertTrue(unavailable.needsSession)
        assertEquals("سجّل الدخول أولًا لتظهر مكافآتك.", unavailable.messageAr)
    }

    @Test
    fun `a fresh account loads the server's catalogue with only the free rewards earned`() = runBlocking {
        backend.signInAs(ahmed.id)

        val state = controller().load()
        val loaded = state as RewardsUiState.Loaded
        val view = loaded.view

        assertEquals(0, view.points.balance)
        assertEquals(1, view.points.level)
        // The catalogue is the fake's, and it is complete: locked rows included.
        assertEquals(4, view.badges.size)
        assertEquals(3, view.titles.size)
        assertEquals(3, view.frames.size)
        assertEquals(listOf("title_beginner"), view.titles.filter { it.earned }.map { it.id })
        assertEquals(listOf("frame_plain"), view.frames.filter { it.earned }.map { it.id })
        assertTrue(view.badges.none { it.earned })
        assertEquals(0, view.counts.badgesEarned)
        assertEquals(4, view.counts.badgesTotal)
        assertTrue(view.certificates.isEmpty())
    }

    @Test
    fun `the balance and the level shown are the server's, not the client's arithmetic`() = runBlocking {
        backend.signInAs(ahmed.id)
        // 20 pages at five points each: 100 points, which is level two on the server's table.
        repeat(20) { index ->
            backend.points.report(PointsEventKind.QuranPage, "page:$index")
        }

        val view = (controller().load() as RewardsUiState.Loaded).view
        assertEquals(100, view.points.balance)
        assertEquals(2, view.points.level)
        assertEquals(300, view.points.nextLevelAt)
        assertEquals(200, view.points.pointsToNextLevel)
        // The badge the rule earns, and the title that is still out of reach at 100 points.
        assertTrue(view.badges.first { it.id == "points_100" }.earned)
        assertTrue(!view.titles.first { it.id == "title_reader" }.earned)
    }

    @Test
    fun `choosing an earned title sticks, and the answer is the server's view again`() = runBlocking {
        backend.signInAs(ahmed.id)
        val current = controller().load()

        val next = controller().chooseTitle("title_beginner", current) as RewardsUiState.Loaded

        assertEquals("title_beginner", next.view.selection.titleId)
        assertEquals("تم اختيار اللقب.", next.noticeAr)
        assertNull(next.actionErrorAr)
        // The choice survives a fresh read, because it was the server that recorded it.
        val reloaded = controller().load() as RewardsUiState.Loaded
        assertEquals("title_beginner", reloaded.view.selection.titleId)
    }

    @Test
    fun `a title that was not earned is refused, and the previous choice is kept`() = runBlocking {
        backend.signInAs(ahmed.id)
        val current = controller().chooseTitle("title_beginner", controller().load())

        val refused = controller().chooseTitle("title_dawn", current) as RewardsUiState.Loaded

        assertEquals("هذا اللقب أو الإطار لم تحصل عليه بعد.", refused.actionErrorAr)
        assertNull(refused.noticeAr)
        assertEquals("title_beginner", refused.view.selection.titleId)
    }

    @Test
    fun `a frame is chosen the same way, and clearing it takes nothing away`() = runBlocking {
        backend.signInAs(ahmed.id)
        val chosen = controller().chooseFrame("frame_plain", controller().load()) as RewardsUiState.Loaded
        assertEquals("frame_plain", chosen.view.selection.frameId)

        val cleared = controller().chooseFrame(null, chosen) as RewardsUiState.Loaded
        assertNull(cleared.view.selection.frameId)
        assertTrue(cleared.view.frames.first { it.id == "frame_plain" }.earned)
    }

    @Test
    fun `a finished khatma issues its certificate once, and the count follows`() = runBlocking {
        backend.signInAs(ahmed.id)
        fakeRewards.khatmaCompleted = 1

        val first = (controller().load() as RewardsUiState.Loaded).view
        assertEquals(1, first.certificates.size)
        assertEquals("khatma", first.certificates.single().type)
        assertEquals(1, first.counts.certificates)

        val second = (controller().load() as RewardsUiState.Loaded).view
        assertEquals(1, second.certificates.size)
        assertEquals(first.certificates.single().serial, second.certificates.single().serial)
    }

    @Test
    fun `thirty Fajr days earn the certificate, and its serial is the server's`() = runBlocking {
        backend.signInAs(ahmed.id)
        fakeRewards.fajrDays = 30

        val view = (controller().load() as RewardsUiState.Loaded).view
        val certificate = view.certificates.single { it.type == "fajr_30" }
        assertEquals("شهادة رجال الفجر ٣٠ يومًا", certificate.titleAr)
        assertTrue(certificate.serial.startsWith("FJ30-"))
        // The Fajr badge catalogue in the fake is earned from the same counter.
        assertTrue(view.badges.first { it.id == "fajr_3" }.earned)
    }

    @Test
    fun `the rule text a row shows comes from the server's rule, in the app's words`() {
        val points = RewardItem("x", "وسام", "🌱", "points", 100, null)
        val fajr = RewardItem("y", "وسام", "🌅", "fajr_days", 3, "2026-12-11T00:00:00.000Z")
        val free = RewardItem("z", "لقب", "🌱", "none", 0, "2026-12-11T00:00:00.000Z")
        val unknown = RewardItem("w", "لقب", "🌱", "something_new", 7, null)

        assertEquals("١٠٠ نقطة", RewardsFormat.ruleAr(points))
        assertEquals("٣ يومًا من رجال الفجر", RewardsFormat.ruleAr(fajr))
        assertEquals("متاح من البداية", RewardsFormat.ruleAr(free))
        // An unknown rule is admitted, not guessed at.
        assertEquals("شرط غير معروف", RewardsFormat.ruleAr(unknown))
    }

    @Test
    fun `the certificate line carries the serial and the day in Arabic`() {
        val certificate = com.ramadanplus.data.model.RewardCertificate(
            id = "cert_1",
            type = "khatma",
            titleAr = "شهادة إتمام الختمة",
            serial = "KH-1234ABCD",
            issuedAt = "2026-12-11T09:30:00.000Z",
        )
        assertEquals(
            "شهادة إتمام الختمة · رقم KH-1234ABCD · ١١ ديسمبر ٢٠٢٦",
            RewardsFormat.certificateLineAr(certificate, cairo),
        )
    }
}
