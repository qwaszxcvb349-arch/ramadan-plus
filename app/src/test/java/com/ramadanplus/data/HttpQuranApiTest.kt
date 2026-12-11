package com.ramadanplus.data

import com.ramadanplus.data.http.HttpQuranApi
import com.ramadanplus.data.model.Tokens
import com.ramadanplus.data.net.ApiClient
import com.ramadanplus.data.net.BackendConfig
import com.ramadanplus.data.net.HttpRequest
import com.ramadanplus.data.net.HttpResponse
import com.ramadanplus.data.net.HttpTransport
import com.ramadanplus.data.net.InMemoryTokenStore
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The requests this app builds for the Quran endpoints, and the bodies it reads back.
 *
 * The response bodies below are the shapes the deployed service answers - read from the worker's
 * own route code (ramadan-plus-backend `src/routes/worship.ts` and `src/routes/groups.ts`) and
 * confirmed reachable on production with an unauthenticated call, which answers 401 rather than
 * 404 for every one of these paths. No authenticated call was made from here: there is no session
 * in this sandbox, so what is asserted is the wire format, not a live exchange.
 *
 * The transport is a stub on purpose: this test is about the request the client sends and the
 * answer it can read, and a socket would make it a test of the network.
 */
class HttpQuranApiTest {

    private class StubTransport(private val response: HttpResponse) : HttpTransport {
        val seen = mutableListOf<HttpRequest>()
        override suspend fun execute(request: HttpRequest): DataResult<HttpResponse> {
            seen += request
            return DataResult.Success(response)
        }
    }

    private fun api(response: String, status: Int = 200): Pair<HttpQuranApi, StubTransport> {
        val transport = StubTransport(HttpResponse(status, response))
        val client = ApiClient(
            transport = transport,
            config = BackendConfig("https://example.test/v1"),
            tokens = InMemoryTokenStore(
                Tokens(
                    accessToken = "access",
                    accessExpiresAt = "2026-12-12T00:00:00Z",
                    refreshToken = "refresh",
                    refreshExpiresAt = "2027-01-12T00:00:00Z",
                ),
            ),
        )
        return HttpQuranApi(client) to transport
    }

    @Test
    fun `the progress read is a GET of the contract path with the session`() = runBlocking {
        val (quran, transport) = api(
            """{"surah":2,"ayah":255,"page":42,"juz":3,"client_updated_at":"2026-12-11T12:00:00Z","updated_at":"2026-12-11T12:00:01Z","stale":false}""",
        )

        val result = quran.progress()

        assertEquals("GET", transport.seen[0].method)
        assertEquals("https://example.test/v1/quran/progress", transport.seen[0].url)
        assertEquals("Bearer access", transport.seen[0].headers["Authorization"])
        val progress = (result as DataResult.Success).value
        assertEquals(2, progress.surah)
        assertEquals(255, progress.ayah)
        assertEquals(42, progress.page)
        assertEquals(3, progress.juz)
        assertTrue(progress.hasPosition)
        assertTrue(!progress.stale)
    }

    @Test
    fun `an account that never read anything reads as no place at all`() = runBlocking {
        val (quran, _) = api(
            """{"surah":null,"ayah":null,"page":null,"juz":null,"client_updated_at":null}""",
        )

        val progress = (quran.progress() as DataResult.Success).value

        assertTrue(!progress.hasPosition)
        assertNull(progress.page)
    }

    @Test
    fun `a refused write is read as stale, with the place the server kept`() = runBlocking {
        val (quran, transport) = api(
            """{"surah":18,"ayah":10,"page":293,"juz":15,"client_updated_at":"2026-12-11T13:00:00Z","stale":true}""",
        )

        val result = quran.saveProgress(2, 255, 42, 3, "2026-12-11T12:00:00Z")

        assertEquals("PUT", transport.seen[0].method)
        assertEquals("https://example.test/v1/quran/progress", transport.seen[0].url)
        assertTrue(transport.seen[0].body!!.contains("\"client_updated_at\":\"2026-12-11T12:00:00Z\""))
        assertTrue(transport.seen[0].body!!.contains("\"juz\":3"))
        val progress = (result as DataResult.Success).value
        assertTrue(progress.stale)
        assertEquals(293, progress.page)
    }

    @Test
    fun `a position outside the mushaf never reaches the network`() = runBlocking {
        val (quran, transport) = api("{}")

        val badSurah = quran.saveProgress(115, 1, 1, 1, "2026-12-11T12:00:00Z")
        val badPage = quran.addBookmark(2, 255, 605)

        assertTrue(badSurah is DataResult.Failure)
        assertTrue(badPage is DataResult.Failure)
        assertTrue(transport.seen.isEmpty())
    }

    @Test
    fun `the bookmark list is read from the items array the service sends`() = runBlocking {
        val (quran, transport) = api(
            """{"items":[{"id":"bm-1","surah":2,"ayah":255,"page":42,"label":"آية الكرسي","created_at":"2026-12-11T12:00:00Z"}],"next_cursor":null}""",
        )

        val rows = (quran.bookmarks() as DataResult.Success).value

        assertEquals("https://example.test/v1/quran/bookmarks", transport.seen[0].url)
        assertEquals(1, rows.size)
        assertEquals("bm-1", rows[0].id)
        assertEquals("آية الكرسي", rows[0].label)
    }

    @Test
    fun `a bookmark is posted with the label dropped when it is blank`() = runBlocking {
        val (quran, transport) = api("""{"id":"bm-2","surah":36,"ayah":1,"page":440}""")

        quran.addBookmark(36, 1, 440, "   ")

        assertEquals("POST", transport.seen[0].method)
        assertTrue(transport.seen[0].body!!.contains("\"surah\":36"))
        assertTrue(!transport.seen[0].body!!.contains("label"))
    }

    @Test
    fun `deleting a bookmark uses the server's id in the path`() = runBlocking {
        val (quran, transport) = api("", status = 204)

        val result = quran.deleteBookmark("bm-1")

        assertEquals("DELETE", transport.seen[0].method)
        assertEquals("https://example.test/v1/quran/bookmarks/bm-1", transport.seen[0].url)
        assertTrue(result is DataResult.Success)
    }

    @Test
    fun `a share to a friend names the friend and the verse`() = runBlocking {
        val (quran, transport) = api("""{"message_id":"msg-1","conversation_id":"conv-1"}""")

        val receipt = (quran.sharePosition(2, 255, toUserId = "u-1") as DataResult.Success).value

        assertEquals("https://example.test/v1/quran/share", transport.seen[0].url)
        assertTrue(transport.seen[0].body!!.contains("\"to_user_id\":\"u-1\""))
        assertTrue(!transport.seen[0].body!!.contains("group_id"))
        assertEquals("msg-1", receipt.messageId)
        assertEquals("conv-1", receipt.conversationId)
    }

    @Test
    fun `a share with no target or two targets is refused before a request`() = runBlocking {
        val (quran, transport) = api("{}")

        val none = quran.sharePosition(2, 255)
        val both = quran.sharePosition(2, 255, toUserId = "u-1", groupId = "g-1")

        assertTrue(none is DataResult.Failure)
        assertTrue(both is DataResult.Failure)
        assertTrue(transport.seen.isEmpty())
    }

    @Test
    fun `a group khatma is read with its members' ranges`() = runBlocking {
        val (quran, transport) = api(
            """{"id":"k-1","group_id":"g-1","total_pages":604,"pages_read":40,
               "assignments":[{"user_id":"u-1","display_name":"أحمد","from_page":1,"to_page":202,"pages_read":40}],
               "created_at":"2026-12-11T12:00:00Z"}""",
        )

        val plan = (quran.groupKhatma("g-1") as DataResult.Success).value

        assertEquals("https://example.test/v1/groups/g-1/khatma", transport.seen[0].url)
        assertEquals(604, plan.totalPages)
        val mine = requireNotNull(plan.mine("u-1"))
        assertEquals(1, mine.fromPage)
        assertEquals(202, mine.toPage)
        assertEquals(202, mine.pageCount)
        assertEquals(41, mine.nextPage)
    }

    @Test
    fun `reporting progress sends only a page count`() = runBlocking {
        val (quran, transport) = api(
            """{"id":"k-1","group_id":"g-1","total_pages":604,"pages_read":41,"assignments":[]}""",
        )

        quran.reportGroupProgress("g-1", 41)

        assertEquals("POST", transport.seen[0].method)
        assertEquals("https://example.test/v1/groups/g-1/khatma/progress", transport.seen[0].url)
        assertEquals("""{"pages_read":41}""", transport.seen[0].body)
    }

    @Test
    fun `a group with no plan yet is not_found, which is the state that offers the start button`() = runBlocking {
        val (quran, _) = api(
            """{"error":{"code":"not_found","message":"No group khatma yet."}}""",
            status = 404,
        )

        val result = quran.groupKhatma("g-1")

        assertTrue(result is DataResult.Failure)
        assertTrue((result as DataResult.Failure).error is DataError.NotFound)
    }
}
