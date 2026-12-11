package com.ramadanplus.ui.rewards

import com.ramadanplus.data.net.BackendConfig
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.LocalApiServer
import com.ramadanplus.data.RamadanPlusData
import com.ramadanplus.data.json.string
import com.ramadanplus.data.model.Tokens
import com.ramadanplus.data.net.InMemoryTokenStore
import com.ramadanplus.data.value
import java.util.TimeZone
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * The rewards client over a real socket.
 *
 * [LocalApiServer] is an HTTP server on a loopback port, so this exercises the real request line,
 * the real headers, the real body and the real JSON reading - not a mocked transport that could
 * agree with a bug in the client. The answers are the shapes the deployed service sends.
 */
class RewardsHttpTest {

    private lateinit var server: LocalApiServer
    private lateinit var data: RamadanPlusData

    private val rewardsJson = """
        {
          "points": {"balance": 1250, "level": 4, "level_name_ar": "إخلاص", "next_level_at": 1500,
                     "points_to_next_level": 250, "earned_today": 45},
          "badges": [
            {"id": "points_100", "name_ar": "بداية", "icon": "🌱", "rule_kind": "points",
             "rule_value": 100, "earned_at": "2026-12-01T10:00:00.000Z"},
            {"id": "fajr_30", "name_ar": "رجال الفجر ٣٠", "icon": "🏅", "rule_kind": "fajr_days",
             "rule_value": 30, "earned_at": null}
          ],
          "titles": [
            {"id": "title_beginner", "name_ar": "بداية الطريق", "icon": "🌱", "rule_kind": "none",
             "rule_value": 0, "earned_at": "2026-12-01T10:00:00.000Z"},
            {"id": "title_summit", "name_ar": "أعلى المقام", "icon": "🏔️", "rule_kind": "points",
             "rule_value": 10000, "earned_at": null}
          ],
          "frames": [
            {"id": "frame_plain", "name_ar": "إطار بسيط", "icon": "⬜", "rule_kind": "none",
             "rule_value": 0, "earned_at": "2026-12-01T10:00:00.000Z"}
          ],
          "certificates": [
            {"id": "cert_1", "type": "khatma", "title_ar": "شهادة إتمام الختمة",
             "serial": "KH-ABCD1234", "issued_at": "2026-12-10T09:30:00.000Z"}
          ],
          "selected": {"title_id": "title_beginner", "frame_id": null},
          "counts": {"badges_earned": 1, "badges_total": 2, "titles_earned": 1, "titles_total": 2,
                     "frames_earned": 1, "frames_total": 1, "certificates": 1}
        }
    """.trimIndent()

    @Before
    fun setUp() {
        server = LocalApiServer().start()
        data = RamadanPlusData.http(
            config = BackendConfig(server.baseUrl),
            tokens = InMemoryTokenStore(
                Tokens(
                    accessToken = "at-1",
                    accessExpiresAt = "2026-12-11T03:00:00.000Z",
                    refreshToken = "rt-1",
                    refreshExpiresAt = "2027-01-10T03:00:00.000Z",
                ),
            ),
            deviceId = { "dev-1" },
        )
    }

    @After
    fun tearDown() {
        server.close()
    }

    @Test
    fun `the rewards answer is read field for field, and a locked reward stays locked`() = runBlocking {
        server.respond("GET", "/v1/me/rewards", 200, rewardsJson)

        val view = data.points.rewards().value()

        assertEquals(1250, view.points.balance)
        assertEquals(4, view.points.level)
        assertEquals("إخلاص", view.points.levelNameAr)
        assertEquals(250, view.points.pointsToNextLevel)
        assertEquals(45, view.points.earnedToday)

        assertEquals(2, view.badges.size)
        assertTrue(view.badges.first { it.id == "points_100" }.earned)
        // `earned_at: null` is the server saying "not earned", and the client must not soften it.
        assertTrue(!view.badges.first { it.id == "fajr_30" }.earned)
        assertNull(view.badges.first { it.id == "fajr_30" }.earnedAt)

        assertEquals("بداية الطريق", view.selectedTitle?.nameAr)
        assertNull(view.selectedFrame)

        assertEquals(1, view.certificates.size)
        assertEquals("KH-ABCD1234", view.certificates.single().serial)
        assertEquals(1, view.counts.certificates)
        assertEquals(2, view.counts.badgesTotal)

        val request = server.requestsTo("GET", "/v1/me/rewards").single()
        assertEquals(listOf("Bearer at-1"), request.header("Authorization"))
    }

    @Test
    fun `choosing a title sends that field and nothing else`() = runBlocking {
        server.respond("PUT", "/v1/me/rewards", 200, rewardsJson)

        data.points.selectTitle("title_beginner").value()

        val sent = com.ramadanplus.data.json.Json.parse(
            server.requestsTo("PUT", "/v1/me/rewards").single().body,
        ) as com.ramadanplus.data.json.JsonValue.Obj
        assertEquals(setOf("title_id"), sent.fields.keys)
        assertEquals("title_beginner", sent.string("title_id"))
    }

    @Test
    fun `clearing a title sends an explicit null, not an absent field`() = runBlocking {
        server.respond("PUT", "/v1/me/rewards", 200, rewardsJson)

        data.points.selectTitle(null).value()

        val sent = com.ramadanplus.data.json.Json.parse(
            server.requestsTo("PUT", "/v1/me/rewards").single().body,
        ) as com.ramadanplus.data.json.JsonValue.Obj
        // An absent field means "leave it alone" on this endpoint, so a clear must be a real null.
        assertEquals(setOf("title_id"), sent.fields.keys)
        assertEquals(com.ramadanplus.data.json.JsonValue.Null, sent.fields["title_id"])
    }

    @Test
    fun `a refused title comes back as forbidden, not as a silent success`() = runBlocking {
        server.respond(
            "PUT",
            "/v1/me/rewards",
            403,
            """{"error":{"code":"forbidden","message":"That title has not been earned."}}""",
        )

        val result = data.points.selectFrame("frame_gold")

        assertTrue(result is DataResult.Failure)
        assertEquals("forbidden", (result as DataResult.Failure).error.code)
    }

    @Test
    fun `the history reads a page and keeps the server's cursor`() = runBlocking {
        server.respond(
            "GET",
            "/v1/points/transactions",
            200,
            """{"items":[{"id":"tx_2","kind":"quran_page","amount":5,"balance_after":1250,
                 "source_id":"page:42","created_at":"2026-12-11T09:00:00.000Z"}],"next_cursor":"c2"}""",
        )

        val controller = PointsHistoryController(data.points, TimeZone.getTimeZone("Africa/Cairo"))
        val state = controller.load()

        assertTrue(!state.loading)
        assertNull(state.errorAr)
        assertEquals("c2", state.nextCursor)
        assertEquals(1, state.rows.size)
        assertEquals("صفحة قرآن", state.rows.single().kindAr)
        assertEquals("\u200E+٥", state.rows.single().amountAr)
        assertEquals("١٢٥٠", state.rows.single().balanceAfterAr)
        assertEquals("١١ ديسمبر ٢٠٢٦", state.rows.single().dateAr)
    }

    @Test
    fun `the second page asks with the cursor and appends without repeating a row`() = runBlocking {
        server.respond(
            "GET",
            "/v1/points/transactions",
            200,
            """{"items":[{"id":"tx_2","kind":"daily_deed","amount":15,"balance_after":1250,
                 "source_id":"deed-1","created_at":"2026-12-11T09:00:00.000Z"}],"next_cursor":"c2"}""",
        )
        server.respond(
            "GET",
            "/v1/points/transactions",
            200,
            """{"items":[{"id":"tx_2","kind":"daily_deed","amount":15,"balance_after":1250,
                 "source_id":"deed-1","created_at":"2026-12-11T09:00:00.000Z"},
                {"id":"tx_1","kind":"fajr_record","amount":25,"balance_after":1235,
                 "source_id":"2026-12-10","created_at":"2026-12-10T04:10:00.000Z"}],"next_cursor":null}""",
        )

        val controller = PointsHistoryController(data.points, TimeZone.getTimeZone("Africa/Cairo"))
        val first = controller.load()
        val second = controller.loadMore(first)

        assertEquals(listOf("tx_2", "tx_1"), second.rows.map { it.id })
        assertNull(second.nextCursor)
        assertTrue(!second.canLoadMore)

        val secondRequest = server.requestsTo("GET", "/v1/points/transactions")[1]
        assertEquals("cursor=c2", secondRequest.query)
    }

    @Test
    fun `a failed first page says what failed and keeps no rows`() = runBlocking {
        server.respond(
            "GET",
            "/v1/points/transactions",
            503,
            """{"error":{"code":"unavailable","message":"try later"}}""",
        )

        val state = PointsHistoryController(data.points, TimeZone.getTimeZone("Africa/Cairo")).load()

        assertTrue(state.rows.isEmpty())
        assertEquals("الخادم لم يستجب كما ينبغي.", state.errorAr)
        assertTrue(!state.needsSession)
    }
}
