package com.ramadanplus.data

import com.ramadanplus.data.json.Json
import com.ramadanplus.data.json.JsonValue
import com.ramadanplus.data.json.array
import com.ramadanplus.data.json.objectOrNull
import com.ramadanplus.data.json.string
import com.ramadanplus.data.model.PointsEventKind
import com.ramadanplus.data.model.CreateReport
import com.ramadanplus.data.model.ReportReason
import com.ramadanplus.data.model.ReportTargetType
import com.ramadanplus.data.model.FriendsShareType
import com.ramadanplus.data.model.FriendsSharePayload
import com.ramadanplus.data.model.Tokens
import com.ramadanplus.data.net.BackendConfig
import com.ramadanplus.data.net.InMemoryTokenStore
import com.ramadanplus.data.net.TokenStore
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * The client against a real HTTP server on loopback: the paths, headers and bodies it actually
 * sends, and what it does with each answer the contract defines.
 */
class HttpApisTest {

    private lateinit var server: LocalApiServer
    private lateinit var tokens: TokenStore
    private lateinit var data: RamadanPlusData

    private val pointsJson = """{"balance":1250,"level":4,"level_name_ar":"رابع","next_level_at":1500,"earned_today":45,"streak_days":6}"""
    private val messageJson = """{"id":"msg_1","conversation_id":"cnv_1","seq":42,"sender":{"user_id":"usr_1","display_name":"أحمد"},"type":"text","body":"سلام","state":"sent","created_at":"2026-12-11T02:15:31.412Z"}"""

    @Before
    fun setUp() {
        server = LocalApiServer().start()
        tokens = InMemoryTokenStore(
            Tokens(
                accessToken = "at-1",
                accessExpiresAt = "2026-12-11T03:00:00.000Z",
                refreshToken = "rt-1",
                refreshExpiresAt = "2027-01-10T03:00:00.000Z",
            ),
        )
        data = RamadanPlusData.http(
            config = BackendConfig(server.baseUrl),
            tokens = tokens,
            deviceId = { "dev-1" },
        )
    }

    @After
    fun tearDown() {
        server.close()
    }

    @Test
    fun `a call carries the bearer token and the v1 path`() = runBlocking {
        server.respond("GET", "/v1/points", 200, pointsJson)

        val snapshot = data.points.snapshot().value()
        assertEquals(1250, snapshot.balance)
        assertEquals(4, snapshot.level)
        assertEquals(1500, snapshot.nextLevelAt)

        val request = server.requestsTo("GET", "/v1/points").single()
        assertEquals(listOf("Bearer at-1"), request.header("Authorization"))
        assertEquals(listOf("application/json"), request.header("Accept"))
    }

    @Test
    fun `a points event sends a kind and a source id, never an amount`() = runBlocking {
        server.respond("POST", "/v1/points/events", 200, """{"awarded":5,"balance":5,"duplicate":false}""")

        val award = data.points.report(PointsEventKind.QuranPage, "page:42").value()
        assertEquals(5, award.awarded)
        assertTrue(!award.duplicate)

        val sent = Json.parse(server.requestsTo("POST", "/v1/points/events").single().body)
        assertEquals("quran_page", sent.string("kind"))
        assertEquals("page:42", sent.string("source_id"))
        val fields = (sent as JsonValue.Obj).fields.keys
        assertEquals("no amount may be sent: $fields", setOf("kind", "source_id"), fields)
    }

    @Test
    fun `a message send carries the client id a retry reuses`() = runBlocking {
        server.respond("POST", "/v1/conversations/cnv_1/messages", 201, messageJson)

        val message = data.chat.send("cnv_1", clientId = "client-abc", body = "سلام").value()
        assertEquals(42L, message.seq)
        assertEquals("أحمد", message.senderName)

        val body = Json.parse(server.requestsTo("POST", "/v1/conversations/cnv_1/messages").single().body)
        assertEquals("client-abc", body.string("client_id"))
        assertEquals("text", body.string("type"))
        assertEquals("سلام", body.string("body"))
        assertNull(body.string("reply_to_message_id"))
    }

    @Test
    fun `a message page keeps the server's order and clamps the limit`() = runBlocking {
        server.respond(
            "GET",
            "/v1/conversations/cnv_1/messages",
            200,
            """{"items":[$messageJson],"next_cursor":"seq:41"}""",
        )

        val page = data.chat.messages("cnv_1", cursor = "seq:42", limit = 500).value()
        assertEquals(42L, page.items.single().seq)
        assertEquals("seq:41", page.nextCursor)

        val query = server.requestsTo("GET", "/v1/conversations/cnv_1/messages").single().query!!
        assertTrue("limit must be clamped to the contract maximum: $query", query.contains("limit=100"))
        assertTrue("the cursor must be encoded: $query", query.contains("cursor=seq%3A42"))
    }

    @Test
    fun `blocking sends user id to the contract and blocks path`() = runBlocking {
        server.respond("POST", "/v1/blocks", 201, "")
        data.friends.block("usr_2").value()
        val request = server.requestsTo("POST", "/v1/blocks").single()
        assertEquals("{\"user_id\":\"usr_2\"}", request.body)
        assertEquals(listOf("Bearer at-1"), request.header("Authorization"))
    }

    @Test
    fun `report carries the user target reason and optional note`() = runBlocking {
        server.respond("POST", "/v1/reports", 201, """{"report_id":"rpt_7"}""")
        val receipt = data.friends.report(CreateReport(
            targetUserId = "usr_2", targetType = ReportTargetType.USER, reason = ReportReason.HARASSMENT, note = "  يرسل إزعاجًا  ",
        )).value()
        assertEquals("rpt_7", receipt.reportId)
        val body = Json.parse(server.requestsTo("POST", "/v1/reports").single().body)
        assertEquals("usr_2", body.string("target_user_id"))
        assertEquals("user", body.string("target_type"))
        assertEquals("harassment", body.string("reason"))
        assertEquals("يرسل إزعاجًا", body.string("note"))
    }

    @Test
    fun `friend share adapter loads existing chats and sends chosen typed message`() = runBlocking {
        server.respond("GET", "/v1/conversations", 200, """{"items":[{"id":"cnv_1","type":"direct","peer":{"id":"usr_2","display_name":"منى"},"unread_count":0,"my_last_read_seq":0}],"next_cursor":null}""")
        val conversations = data.friends.shareConversations().value().items
        assertEquals("cnv_1", conversations.single().id)
        assertEquals("منى", conversations.single().peer?.displayName)

        server.respond("POST", "/v1/conversations/cnv_1/messages", 201, """{"id":"msg_share","conversation_id":"cnv_1","seq":1,"sender":{"user_id":"usr_1","display_name":"أحمد"},"type":"achievement","body":"إنجاز","state":"sent","created_at":"2026-12-11T02:15:31.412Z"}""")
        val message = data.friends.shareToConversation("cnv_1", FriendsSharePayload(
            FriendsShareType.ACHIEVEMENT, "إنجاز", mapOf("badges_count" to JsonValue.Num(2.0)),
        )).value()
        assertEquals("achievement", message.type)
        assertEquals("msg_share", message.id)
        val body = Json.parse(server.requestsTo("POST", "/v1/conversations/cnv_1/messages").single().body)
        assertEquals("achievement", body.string("type"))
        assertEquals("إنجاز", body.string("body"))
        assertTrue(body.string("client_id")!!.isNotBlank())
        assertEquals("validation_failed", data.friends.shareToConversation("bad/id", FriendsSharePayload(
            FriendsShareType.KHATMA, "ختمة", emptyMap(),
        )).errorCode())
        assertEquals(1, server.requestsTo("POST", "/v1/conversations/cnv_1/messages").size)
    }

    @Test
    fun `every error code in the contract maps to its own failure`() = runBlocking {
        server.respond("GET", "/v1/points", 403, """{"error":{"code":"forbidden","message":"not a friend"}}""")
        assertEquals("forbidden", data.points.snapshot().errorCode())

        server.respond("GET", "/v1/points", 409, """{"error":{"code":"conflict","message":"taken"}}""")
        assertEquals("conflict", data.points.snapshot().errorCode())

        server.respond("GET", "/v1/points", 404, """{"error":{"code":"not_found","message":"gone"}}""")
        assertEquals("not_found", data.points.snapshot().errorCode())

        server.respond(
            "GET",
            "/v1/points",
            429,
            """{"error":{"code":"rate_limited","message":"slow down","retry_after_seconds":30}}""",
        )
        val limited = data.points.snapshot().error()
        assertTrue(limited is DataError.RateLimited)
        assertEquals(30, (limited as DataError.RateLimited).retryAfterSeconds)

        server.respond(
            "POST",
            "/v1/points/events",
            400,
            """{"error":{"code":"validation_failed","message":"bad","fields":{"source_id":"required"}}}""",
        )
        val invalid = data.points.report(PointsEventKind.DailyDeed, "deed:1").error()
        assertTrue(invalid is DataError.Validation)
        assertEquals("required", (invalid as DataError.Validation).fields["source_id"])

        server.respond(
            "POST",
            "/v1/assistant/ask",
            503,
            """{"error":{"code":"assistant_unavailable","message":"provider down"}}""",
        )
        assertEquals("assistant_unavailable", data.assistant.ask("سؤال").errorCode())
    }

    @Test
    fun `an expired access token is refreshed once and the call is retried`() = runBlocking {
        server.respond("GET", "/v1/points", 401, """{"error":{"code":"token_expired","message":"expired"}}""")
        server.respond(
            "POST",
            "/v1/auth/refresh",
            200,
            """{"access_token":"at-2","access_expires_at":"2026-12-11T04:00:00.000Z","refresh_token":"rt-2","refresh_expires_at":"2027-01-10T04:00:00.000Z","token_type":"Bearer"}""",
        )
        server.respond("GET", "/v1/points", 200, pointsJson)

        val snapshot = data.points.snapshot().value()
        assertEquals(1250, snapshot.balance)

        val attempts = server.requestsTo("GET", "/v1/points")
        assertEquals(2, attempts.size)
        assertEquals(listOf("Bearer at-1"), attempts[0].header("Authorization"))
        assertEquals(listOf("Bearer at-2"), attempts[1].header("Authorization"))

        val refresh = server.requestsTo("POST", "/v1/auth/refresh").single()
        assertEquals("""{"refresh_token":"rt-1"}""", refresh.body)

        // The rotated pair is kept: reusing the old refresh token would revoke the session.
        assertEquals("at-2", tokens.read()?.accessToken)
        assertEquals("rt-2", tokens.read()?.refreshToken)
    }

    @Test
    fun `a refused refresh clears the session instead of retrying a dead token`() = runBlocking {
        server.respond("GET", "/v1/points", 401, """{"error":{"code":"token_expired","message":"expired"}}""")
        server.respond("POST", "/v1/auth/refresh", 401, """{"error":{"code":"unauthorized","message":"revoked"}}""")

        // The refusal carries no readable envelope here; the 401 status is still the contract's
        // "unauthorized", so the call reports that and the session is dropped.
        assertEquals("unauthorized", data.points.snapshot().errorCode())
        assertNull(tokens.read())
        assertEquals(1, server.requestsTo("GET", "/v1/points").size)
    }

    @Test
    fun `signing in saves the session for the next call`() = runBlocking {
        val store = InMemoryTokenStore()
        val client = RamadanPlusData.http(BackendConfig(server.baseUrl), tokens = store, deviceId = { "dev-1" })
        server.respond(
            "POST",
            "/v1/auth/anonymous",
            201,
            """{"user":{"id":"usr_9","display_name":"ضيف","account_type":"anonymous","friend_code":"RM7K2Q"},"tokens":{"access_token":"at-9","refresh_token":"rt-9","access_expires_at":"2026-12-11T05:00:00.000Z","refresh_expires_at":"2027-01-10T05:00:00.000Z","token_type":"Bearer"}}""",
        )

        val session = client.accounts.anonymous(com.ramadanplus.data.model.DeviceInfo("dev-1", "OPPO A78")).value()
        assertEquals("usr_9", session.user.id)
        assertEquals("at-9", store.read()?.accessToken)

        val request = server.requestsTo("POST", "/v1/auth/anonymous").single()
        assertEquals(listOf("dev-1"), request.header("X-Device-Id"))
        assertNull("an auth call carries no bearer token", request.header("Authorization"))
        val body = Json.parse(request.body)
        assertEquals("dev-1", body.string("device_id"))
        assertEquals("OPPO A78", body.string("device_name"))
        assertEquals("android", body.string("platform"))
    }

    @Test
    fun `the gifts catalogue reads the server's list`() = runBlocking {
        server.respond(
            "GET",
            "/v1/gifts/catalog",
            200,
            """{"items":[{"id":"gift_rose","name_ar":"وردة","emoji":"🌹","description_ar":"وردة رمضانية","category":"flowers"}]}""",
        )
        val catalogue = data.gifts.catalogue().value()
        assertEquals(1, catalogue.size)
        assertEquals("وردة", catalogue.single().nameAr)
        assertEquals("🌹", catalogue.single().emoji)
    }

    @Test
    fun `a bare status with no envelope still means what the contract says`() = runBlocking {
        server.respond("GET", "/v1/friends", 404, "")
        assertEquals("not_found", data.friends.friends().errorCode())

        server.respond("GET", "/v1/groups", 500, "Internal Server Error")
        val failure = data.groups.mine().error()
        assertTrue(failure is DataError.Server)
        assertEquals(500, (failure as DataError.Server).statusCode)

        server.respond("GET", "/v1/conversations", 429, "")
        val limited = data.chat.conversations().error()
        assertTrue(limited is DataError.RateLimited)
    }

    @Test
    fun `a 204 delete is a success with no body`() = runBlocking {
        server.respond("DELETE", "/v1/auth/devices/dev-1", 204, "")
        data.devices.remove("dev-1").value()
        assertEquals(1, server.requestsTo("DELETE", "/v1/auth/devices/dev-1").size)
    }

    @Test
    fun `a response that is not JSON is a malformed failure, not a crash`() = runBlocking {
        server.respond("GET", "/v1/me", 200, "<html>proxy</html>")
        assertEquals("malformed", data.accounts.me().errorCode())
    }

    @Test
    fun `a response missing a required field is malformed`() = runBlocking {
        server.respond("GET", "/v1/conversations/cnv_1/messages", 200, """{"items":[{"body":"no id"}],"next_cursor":null}""")
        assertEquals("malformed", data.chat.messages("cnv_1").errorCode())
    }

    @Test
    fun `the assistant sends the screen context and shows the disclaimer`() = runBlocking {
        server.respond(
            "POST",
            "/v1/assistant/ask",
            200,
            """{"answer":"جواب","sources":[{"title":"مصدر","url":"https://example.org/a"}],"confidence":"limited","disclaimer_ar":"راجع عالماً","request_id":"ask_1"}""",
        )
        val answer = data.assistant.ask("ما حكم من نسي الصيام؟", screen = "quran").value()
        assertEquals("جواب", answer.answer)
        assertEquals("limited", answer.confidence)
        assertEquals("راجع عالماً", answer.disclaimerAr)
        assertEquals(1, answer.sources.size)

        val body = Json.parse(server.requestsTo("POST", "/v1/assistant/ask").single().body)
        assertEquals("ar", body.string("locale"))
        assertEquals("quran", body.objectOrNull("context")?.string("screen"))
    }

    @Test
    fun `group invites, accepts, kicks and role changes use the documented paths`() = runBlocking {
        val groupJson = """{"id":"grp_1","name":"أهل القرآن","owner_id":"usr_1","my_role":"member","member_count":2,"join_code":"ABC123","conversation_id":"cnv_9"}"""
        server.respond("POST", "/v1/groups/grp_1/invites", 201, """{"created":["inv_1"]}""")
        server.respond("POST", "/v1/groups/invites/inv_1/accept", 200, groupJson)
        server.respond("DELETE", "/v1/groups/grp_1/members/usr_2", 204, "")
        server.respond("PATCH", "/v1/groups/grp_1/members/usr_2", 200, """{"user_id":"usr_2","role":"admin"}""")

        val outcome = data.groups.invite("grp_1", listOf("usr_2")).value()
        assertTrue(outcome.sent)
        assertEquals(listOf("inv_1"), outcome.created)
        val sent = Json.parse(server.requestsTo("POST", "/v1/groups/grp_1/invites").single().body)
        assertEquals(listOf("usr_2"), sent.array("user_ids").map { (it as JsonValue.Str).value })

        val joined = data.groups.acceptInvite("inv_1").value()
        assertEquals("grp_1", joined.id)
        assertEquals("cnv_9", joined.conversationId)

        data.groups.kick("grp_1", "usr_2").value()
        assertEquals(1, server.requestsTo("DELETE", "/v1/groups/grp_1/members/usr_2").size)

        val change = data.groups.setMemberRole("grp_1", "usr_2", "ADMIN").value()
        assertEquals("usr_2", change.userId)
        assertEquals("admin", change.role)
    }

    @Test
    fun `an invite that created nothing is reported as not sent`() = runBlocking {
        server.respond("POST", "/v1/groups/grp_1/invites", 201, """{"created":[]}""")

        val outcome = data.groups.invite("grp_1", listOf("usr_2")).value()
        assertTrue("a 201 with an empty created list means no invite was sent", !outcome.sent)
        assertEquals("validation_failed", data.groups.setMemberRole("grp_1", "usr_2", "boss").errorCode())
    }

    @Test
    fun `a call without a configured host is never attempted`() = runBlocking {
        val unconfigured = RamadanPlusData.http(BackendConfig.NotConfigured)
        assertEquals("not_configured", unconfigured.points.snapshot().errorCode())
        assertEquals("not_configured", unconfigured.chat.conversations().errorCode())
        assertEquals("not_configured", unconfigured.accounts.me().errorCode())
        assertTrue(server.requests.isEmpty())
    }
}
