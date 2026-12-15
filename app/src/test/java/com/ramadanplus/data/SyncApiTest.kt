package com.ramadanplus.data

import com.ramadanplus.data.http.HttpSyncApi
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * `GET /sync`, read against the real body the deployed service returned on 2026-12-12.
 *
 * The two traps in that payload are what this file is for: the friendly settings are under
 * `me.settings` while a raw database row sits at the top level, and fajr days appears twice. A reader
 * that took the top-level settings row would flip every notification to whatever 0 means, which is
 * exactly the kind of quiet wrongness that is invisible until someone misses a prayer reminder.
 */
class SyncApiTest {

    private lateinit var server: LocalApiServer

    @Before
    fun setUp() {
        server = LocalApiServer().start()
    }

    @After
    fun tearDown() {
        server.close()
    }

    private val body = """
        {
          "server_time": "2026-12-12T08:11:32.514Z",
          "me": {
            "id": "u1", "display_name": "عينة", "username": null, "avatar_url": null, "bio": null,
            "level": 1, "points": 40, "points_to_next_level": 60, "badges_count": 0,
            "friend_code": "ABC123", "account_type": "anonymous", "email": null,
            "email_verified": false, "created_at": "2026-12-12T08:00:00Z",
            "counters": { "friends": 0, "fajr_days": 1, "bookmarks": 1 },
            "settings": {
              "phone_visible_to_friends": false, "read_receipts": true,
              "status_visibility": "friends",
              "notifications": { "prayer": true, "iftar": false },
              "quiet_hours": { "from": null, "to": null, "enabled": true },
              "locale": "ar", "theme": "dark"
            }
          },
          "points": { "balance": 40, "level": 1, "level_name_ar": "بداية الطريق", "next_level_at": 100, "points_to_next_level": 60 },
          "settings": { "user_id": "u1", "phone_visible_to_friends": 0, "read_receipts": 0, "notif_iftar": 1 },
          "quran": {
            "progress": { "user_id": "u1", "surah": 2, "ayah": 185, "page": 28, "juz": 2, "client_updated_at": "2026-12-12T07:00:00Z", "updated_at": "2026-12-12T07:00:00Z" },
            "bookmarks": [ { "id": "b1", "surah": 2, "ayah": 185, "page": 28, "label": "آية الصيام", "created_at": "2026-12-12T07:00:00Z" } ],
            "bookmarks_total": 7,
            "khatma": { "id": "k1", "user_id": "u1", "pages_per_day": 20, "start_date": "2026-12-12", "status": "active", "completed_at": null, "created_at": "2026-12-12T07:00:00Z" }
          },
          "fajr_days": 1,
          "daily": { "date": "2026-12-12", "items": [ { "assignment_id": "a1", "deed_id": "deed-36", "title_ar": "صلاة في جماعة", "description_ar": "صلِّ فرضًا في المسجد إن أمكن.", "points": 15, "completed_at": null, "retired": false, "successor_id": null } ] },
          "rewards": { "badges": 0, "titles": 0, "frames": 0, "certificates": 0 },
          "friends_changed": true,
          "cursor": "2026-12-12T08:11:32.625Z"
        }
    """.trimIndent()

    @Test
    fun `the whole account reads from one call`() = runBlocking {
        server.respond("GET", "/v1/sync", 200, body)

        val snapshot = (HttpSyncApi(clientFor(server)).sync() as DataResult.Success).value

        assertEquals("u1", snapshot.me.id)
        assertEquals("عينة", snapshot.me.displayName)
        assertEquals(40, snapshot.me.points)
        assertEquals("ABC123", snapshot.me.friendCode)
        assertEquals(1, snapshot.fajrDays)
        assertEquals(1, snapshot.counters.fajrDays)

        assertEquals(2, snapshot.progress?.surah)
        assertEquals(185, snapshot.progress?.ayah)
        assertEquals(1, snapshot.bookmarks.size)
        assertEquals("آية الصيام", snapshot.bookmarks.single().label)
        // The real total, not the size of the newest page: paging is what the difference is for.
        assertEquals(7, snapshot.bookmarksTotal)

        assertEquals(20, snapshot.khatma?.pagesPerDay)
        assertEquals("active", snapshot.khatma?.status)

        assertEquals(1, snapshot.daily.size)
        assertEquals("صلاة في جماعة", snapshot.daily.single().titleAr)
        assertEquals(15, snapshot.daily.single().points)
        assertEquals("2026-12-12T08:11:32.625Z", snapshot.cursor)
    }

    @Test
    fun `the friendly settings are read and the raw row is not`() = runBlocking {
        server.respond("GET", "/v1/sync", 200, body)

        val snapshot = (HttpSyncApi(clientFor(server)).sync() as DataResult.Success).value
        val settings = snapshot.settings!!

        assertEquals(false, settings.phoneVisibleToFriends)
        // The raw row says 0 for read_receipts; the friendly one says true. Reading the wrong object
        // would silently turn a setting the person chose off.
        assertEquals(true, settings.readReceipts)
        assertEquals("friends", settings.statusVisibility)
        assertEquals(true, settings.quietHoursEnabled)
        assertEquals(true, settings.notifications["prayer"])
        assertEquals(false, settings.notifications["iftar"])
        assertNull(settings.quietFrom)
        assertTrue("the raw row should be reported as deliberately skipped", snapshot.rawSettingsIgnored)
    }

    @Test
    fun `changing one privacy switch sends that switch and not the other`() = runBlocking {
        server.respond("PATCH", "/v1/me/settings", 200, "{}")
        val api = HttpSyncApi(clientFor(server))

        val result = api.updatePrivacy(readReceipts = false)

        assertTrue(result is DataResult.Success)
        val sent = server.requests.last { it.method == "PATCH" }
        assertEquals("/v1/me/settings", sent.path)
        // Only the field that changed travels: the other switch's value is not the person's choice on
        // this tap, and sending it would write a decision they never made.
        assertTrue("the changed switch is in the body: ${sent.body}", sent.body.contains("\"read_receipts\""))
        assertTrue(
            "the untouched switch must not be in the body: ${sent.body}",
            !sent.body.contains("phone_visible_to_friends"),
        )
    }

    @Test
    fun `a privacy call with nothing to change sends no request at all`() = runBlocking {
        val api = HttpSyncApi(clientFor(server))

        val result = api.updatePrivacy()

        assertTrue(result is DataResult.Success)
        // An empty PATCH would be a write nobody asked for, and the server would have to guess what
        // it meant.
        assertTrue(server.requests.none { it.method == "PATCH" })
    }

    @Test
    fun `an account with no khatma and no position reads as absent, not as zero`() = runBlocking {
        server.respond(
            "GET",
            "/v1/sync",
            200,
            """{"me":{"id":"u2","display_name":"جديد"},"quran":{"progress":null,"bookmarks":[],""" +
                """"bookmarks_total":0,"khatma":null},"daily":{"items":[]},"cursor":"c1"}""",
        )

        val snapshot = (HttpSyncApi(clientFor(server)).sync() as DataResult.Success).value

        assertNull(snapshot.progress)
        assertNull(snapshot.khatma)
        assertTrue(snapshot.bookmarks.isEmpty())
        assertNotNull(snapshot.me)
    }
}
