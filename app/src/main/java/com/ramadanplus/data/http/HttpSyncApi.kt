package com.ramadanplus.data.http

import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.SyncApi
import com.ramadanplus.data.api.SyncDeed
import com.ramadanplus.data.api.SyncKhatma
import com.ramadanplus.data.api.SyncRewards
import com.ramadanplus.data.api.SyncSettings
import com.ramadanplus.data.api.SyncSnapshot
import com.ramadanplus.data.json.jsonObject
import com.ramadanplus.data.json.jsonString
import com.ramadanplus.data.json.JsonValue
import com.ramadanplus.data.json.array
import com.ramadanplus.data.json.boolean
import com.ramadanplus.data.json.field
import com.ramadanplus.data.json.int
import com.ramadanplus.data.json.nested
import com.ramadanplus.data.json.objectOrNull
import com.ramadanplus.data.json.string
import com.ramadanplus.data.model.Counters
import com.ramadanplus.data.model.QuranBookmark
import com.ramadanplus.data.model.QuranProgress
import com.ramadanplus.data.model.User
import com.ramadanplus.data.net.ApiClient

/**
 * `GET /sync`, read exactly as the deployed service answers it.
 *
 * `me` is the same object `GET /me` returns, so it is read by the same reader. The reading position,
 * the bookmarks and the khatma plan are nested under `quran`; the friendly settings are under
 * `me.settings`, and the top-level `settings` row is skipped deliberately (see [SyncSnapshot]).
 */
class HttpSyncApi(private val client: ApiClient) : SyncApi {

    override suspend fun updateStatusVisibility(value: String, list: List<String>): DataResult<Unit> {
        // The list travels every time, empty for friends and nobody: the server replaces it whole,
        // so a mode that keeps no list must send one or the previous mode's entries would survive.
        return client.patch(
            "/me/settings",
            jsonObject(
                "status_visibility" to jsonString(value),
                "status_visibility_list" to JsonValue.Arr(list.map { jsonString(it) }),
            ),
        ) { Unit }
    }

    override suspend fun updatePrivacy(
        phoneVisibleToFriends: Boolean?,
        readReceipts: Boolean?,
    ): DataResult<Unit> {
        val fields = buildList {
            phoneVisibleToFriends?.let { add("phone_visible_to_friends" to JsonValue.Bool(it)) }
            readReceipts?.let { add("read_receipts" to JsonValue.Bool(it)) }
        }
        // Nothing to change is not a call: an empty PATCH would be a write the person never asked for.
        if (fields.isEmpty()) return DataResult.Success(Unit)
        return client.patch("/me/settings", jsonObject(*fields.toTypedArray())) { Unit }
    }

    override suspend fun sync(): DataResult<SyncSnapshot> = client.get("/sync") { json ->
        val me = json.objectOrNull("me") ?: json
        val quran = json.objectOrNull("quran")
        val settings = me.objectOrNull("settings")
        val counters = me.objectOrNull("counters")
        val khatma = quran?.objectOrNull("khatma")

        SyncSnapshot(
            me = User.read(me),
            counters = Counters(
                friends = counters?.int("friends") ?: 0,
                fajrDays = counters?.int("fajr_days") ?: json.int("fajr_days"),
                bookmarks = counters?.int("bookmarks") ?: 0,
            ),
            settings = settings?.let { readSettings(it) },
            progress = quran?.nested("progress")?.let { QuranProgress.read(it) },
            bookmarks = quran?.arrayOf("bookmarks").orEmpty().map { QuranBookmark.read(it) },
            bookmarksTotal = quran?.int("bookmarks_total") ?: 0,
            khatma = khatma?.let { readKhatma(it) },
            // Two places carry this number; the counters one is the one the rest of the app reads.
            fajrDays = counters?.int("fajr_days") ?: json.int("fajr_days"),
            daily = json.objectOrNull("daily")?.arrayOf("items").orEmpty().map { readDeed(it) },
            rewards = json.objectOrNull("rewards")?.let { readRewards(it) } ?: SyncRewards(),
            cursor = json.string("cursor"),
            serverTime = json.string("server_time"),
            rawSettingsIgnored = json.field("settings") != null,
        )
    }

    private fun readSettings(json: JsonValue): SyncSettings {
        val notifications = json.objectOrNull("notifications")?.fields.orEmpty()
            .mapNotNull { (key, value) -> (value as? JsonValue.Bool)?.let { key to it.value } }
            .toMap()
        val quiet = json.objectOrNull("quiet_hours")
        return SyncSettings(
            phoneVisibleToFriends = json.booleanOrNull("phone_visible_to_friends"),
            readReceipts = json.booleanOrNull("read_receipts"),
            statusVisibility = json.string("status_visibility"),
            statusVisibilityList = json.array("status_visibility_list")
                .mapNotNull { (it as? JsonValue.Str)?.value },
            locale = json.string("locale"),
            theme = json.string("theme"),
            quietHoursEnabled = quiet?.booleanOrNull("enabled"),
            quietFrom = quiet?.string("from"),
            quietTo = quiet?.string("to"),
            notifications = notifications,
        )
    }

    private fun readKhatma(json: JsonValue): SyncKhatma? {
        val id = json.string("id") ?: return null
        return SyncKhatma(
            id = id,
            pagesPerDay = json.int("pages_per_day"),
            startDate = json.string("start_date"),
            status = json.string("status"),
            completedAt = json.string("completed_at"),
        )
    }

    private fun readDeed(json: JsonValue): SyncDeed = SyncDeed(
        assignmentId = json.string("assignment_id") ?: "",
        deedId = json.string("deed_id") ?: "",
        titleAr = json.string("title_ar") ?: "",
        descriptionAr = json.string("description_ar"),
        points = json.int("points"),
        completedAt = json.string("completed_at"),
        retired = json.boolean("retired"),
        successorId = json.string("successor_id"),
    )

    private fun readRewards(json: JsonValue): SyncRewards = SyncRewards(
        badges = json.int("badges"),
        titles = json.int("titles"),
        frames = json.int("frames"),
        certificates = json.int("certificates"),
    )

}

/**
 * The array at [name], or empty. The shared reader has `array(name)` for an object it holds; these
 * two live here because the sync payload nests what it needs one level deeper.
 */
private fun JsonValue.arrayOf(name: String): List<JsonValue> =
    (field(name) as? JsonValue.Arr)?.items ?: emptyList()

private fun JsonValue.booleanOrNull(name: String): Boolean? =
    (field(name) as? JsonValue.Bool)?.value
