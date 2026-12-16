package com.ramadanplus.ui.extrasb

import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.json.JsonValue
import com.ramadanplus.data.json.array
import com.ramadanplus.data.json.int
import com.ramadanplus.data.json.jsonNumber
import com.ramadanplus.data.json.jsonObject
import com.ramadanplus.data.json.jsonString
import com.ramadanplus.data.json.string
import com.ramadanplus.data.net.ApiClient

/**
 * The three calls the Phase 13 extras need and the eight existing interfaces do not carry: a
 * greeting card sent as a chat message, a group's challenge, and a group's khatma.
 *
 * Everything else these extras use is already on [com.ramadanplus.data.RamadanPlusData]: friends
 * for the card's recipient, chat to open the direct thread, groups for the list of groups.
 *
 * The paths below are the deployed service's, read from the backend's own route table on
 * 2026-12-11, not invented here:
 *
 * - `POST /conversations/{id}/messages` with `type: "card"` - the server's message types already
 *   include `card`, so a greeting card is a message and not a new table.
 * - `GET /groups/{id}/leaderboard` - the shared board is the group's own points ranking.
 * - `POST /groups/{id}/challenges`, `GET /challenges/{id}`, `POST /challenges/{id}/join`.
 * - `POST /groups/{id}/khatma`, `GET /groups/{id}/khatma`, `POST /groups/{id}/khatma/progress`.
 */
interface ExtrasBApi {

    /** Sends a card into an existing conversation. The body is what a plain bubble can show. */
    suspend fun sendCard(
        conversationId: String,
        clientId: String,
        designId: String,
        titleAr: String,
        body: String,
    ): DataResult<Unit>

    /** The group's shared board: every member and their points, highest first. */
    suspend fun board(groupId: String): DataResult<List<BoardEntry>>

    suspend fun createChallenge(groupId: String, draft: ChallengeDraft): DataResult<Challenge>

    /**
     * `GET /groups/{group_id}/challenges`: every challenge in the group, newest first.
     *
     * The client used to keep the id of the challenge it created and read only that one, so a second
     * member opened the tab on "لا يوجد تحدٍّ في هذه المجموعة بعد" while the challenge was right
     * there. The endpoint exists and answers 404 for a non-member, which is not an empty list.
     */
    suspend fun challenges(groupId: String): DataResult<List<Challenge>> =
        DataResult.Failure(DataError.NotConfigured("GET /groups/{id}/challenges"))

    suspend fun challenge(challengeId: String): DataResult<Challenge>

    suspend fun joinChallenge(challengeId: String): DataResult<Unit>

    /** The group's newest khatma. `not_found` when the group has none yet. */
    suspend fun khatma(groupId: String): DataResult<GroupKhatma>

    /** Starts a khatma and deals the 604 pages across the members. */
    suspend fun startKhatma(groupId: String): DataResult<GroupKhatma>

    /** Reports how many of my own pages I have read. The server caps it at my share. */
    suspend fun reportKhatma(groupId: String, pagesRead: Int): DataResult<GroupKhatma>
}

/** One member's line on a group's shared board. */
data class BoardEntry(
    val userId: String,
    val displayName: String,
    val avatarUrl: String?,
    val points: Int,
)

/** One member's progress in a challenge. */
data class ChallengeParticipant(
    val userId: String,
    val displayName: String,
    val avatarUrl: String?,
    val progress: Int,
)

/** A challenge as the server keeps it. */
data class Challenge(
    val id: String,
    val groupId: String,
    val title: String,
    val description: String?,
    val targetType: String,
    val targetValue: Int,
    val startsAt: String,
    val endsAt: String,
    val participants: List<ChallengeParticipant>,
)

/** One member's share of a group khatma. */
data class KhatmaAssignment(
    val userId: String,
    val displayName: String,
    val fromPage: Int,
    val toPage: Int,
    val pagesRead: Int,
) {
    /** The pages this person owes, whatever they have read so far. */
    val pages: Int get() = if (toPage >= fromPage) toPage - fromPage + 1 else 0
}

/** A group khatma: 604 pages dealt across the members. */
data class GroupKhatma(
    val id: String,
    val groupId: String,
    val totalPages: Int,
    val pagesRead: Int,
    val assignments: List<KhatmaAssignment>,
    val createdAt: String?,
)

/**
 * The real service, over the one [ApiClient] the app already built.
 *
 * It is handed the existing client rather than making its own: a second client would hold its own
 * refresh lock, and two racing refreshes revoke the whole device session (`ApiClient` says so).
 * `docs/EXTRAS_B_WIRING.md` carries the two lines that construct this at merge time.
 */
class HttpExtrasBApi(private val client: ApiClient) : ExtrasBApi {

    override suspend fun sendCard(
        conversationId: String,
        clientId: String,
        designId: String,
        titleAr: String,
        body: String,
    ): DataResult<Unit> = client.post(
        path = "/conversations/$conversationId/messages",
        body = jsonObject(
            "client_id" to jsonString(clientId),
            "type" to jsonString("card"),
            "body" to jsonString(body),
            "metadata" to jsonObject(
                "design" to jsonString(designId),
                "title_ar" to jsonString(titleAr),
            ),
        ),
    ) { Unit }

    override suspend fun board(groupId: String): DataResult<List<BoardEntry>> =
        client.get("/groups/$groupId/leaderboard") { json ->
            json.array("items").map { item ->
                BoardEntry(
                    userId = item.string("user_id") ?: "",
                    displayName = item.string("display_name") ?: "",
                    avatarUrl = item.string("avatar_url"),
                    points = item.int("points"),
                )
            }
        }

    override suspend fun createChallenge(groupId: String, draft: ChallengeDraft): DataResult<Challenge> =
        client.post(
            path = "/groups/$groupId/challenges",
            body = jsonObject(
                "title" to jsonString(draft.title.trim()),
                "description" to draft.description.trim().ifEmpty { null }?.let { jsonString(it) },
                "target_type" to jsonString(draft.target.key),
                "target_value" to jsonNumber(draft.targetValue),
                "starts_at" to jsonString(draft.startsAt),
                "ends_at" to jsonString(draft.endsAt),
            ),
        ) { json -> readChallenge(json, groupId) }

    override suspend fun challenges(groupId: String): DataResult<List<Challenge>> =
        client.get("/groups/$groupId/challenges") { json ->
            json.array("items").map { item -> readChallenge(item, groupId) }
        }

    override suspend fun challenge(challengeId: String): DataResult<Challenge> =
        client.get("/challenges/$challengeId") { json -> readChallenge(json, json.string("group_id") ?: "") }

    override suspend fun joinChallenge(challengeId: String): DataResult<Unit> =
        client.post(path = "/challenges/$challengeId/join") { Unit }

    override suspend fun khatma(groupId: String): DataResult<GroupKhatma> =
        client.get("/groups/$groupId/khatma") { json -> readKhatma(json) }

    override suspend fun startKhatma(groupId: String): DataResult<GroupKhatma> =
        client.post(path = "/groups/$groupId/khatma") { json -> readKhatma(json) }

    override suspend fun reportKhatma(groupId: String, pagesRead: Int): DataResult<GroupKhatma> =
        client.post(
            path = "/groups/$groupId/khatma/progress",
            body = jsonObject("pages_read" to jsonNumber(pagesRead)),
        ) { json -> readKhatma(json) }

    private fun readChallenge(json: JsonValue, groupId: String): Challenge = Challenge(
        id = json.string("id") ?: "",
        groupId = json.string("group_id") ?: groupId,
        title = json.string("title") ?: "",
        description = json.string("description"),
        targetType = json.string("target_type") ?: ChallengeTarget.QuranPages.key,
        targetValue = json.int("target_value"),
        startsAt = json.string("starts_at") ?: "",
        endsAt = json.string("ends_at") ?: "",
        participants = json.array("participants").map { participant ->
            ChallengeParticipant(
                userId = participant.string("user_id") ?: "",
                displayName = participant.string("display_name") ?: "",
                avatarUrl = participant.string("avatar_url"),
                progress = participant.int("progress"),
            )
        },
    )

    private fun readKhatma(json: JsonValue): GroupKhatma = GroupKhatma(
        id = json.string("id") ?: "",
        groupId = json.string("group_id") ?: "",
        totalPages = json.int("total_pages", 604),
        pagesRead = json.int("pages_read"),
        createdAt = json.string("created_at"),
        assignments = json.array("assignments").map { assignment ->
            KhatmaAssignment(
                userId = assignment.string("user_id") ?: "",
                displayName = assignment.string("display_name") ?: "",
                fromPage = assignment.int("from_page"),
                toPage = assignment.int("to_page"),
                pagesRead = assignment.int("pages_read"),
            )
        },
    )
}

/**
 * Where the screens get the extra calls.
 *
 * Until the build stream wires [HttpExtrasBApi] into the app's single [ApiClient], every call
 * answers `not_configured` and the screens say so in Arabic. That is deliberate: a stand-in that
 * pretended to send a card would be the fake test this project refuses.
 */
object ExtrasBDeps {

    @Volatile
    private var wired: ExtrasBApi? = null

    /** Called once, at merge time, with the app's own client. See `docs/EXTRAS_B_WIRING.md`. */
    fun install(api: ExtrasBApi) {
        wired = api
    }

    fun api(): ExtrasBApi = wired ?: NotWired

    /** The honest answer before the wiring lands: nothing leaves the phone, and the screen says why. */
    private object NotWired : ExtrasBApi {
        private fun missing(operation: String): DataResult<Nothing> =
            DataResult.Failure(DataError.NotConfigured(operation))

        override suspend fun sendCard(
            conversationId: String,
            clientId: String,
            designId: String,
            titleAr: String,
            body: String,
        ): DataResult<Unit> = missing("POST /conversations/$conversationId/messages")

        override suspend fun board(groupId: String): DataResult<List<BoardEntry>> =
            missing("GET /groups/$groupId/leaderboard")

        override suspend fun createChallenge(groupId: String, draft: ChallengeDraft): DataResult<Challenge> =
            missing("POST /groups/$groupId/challenges")

        override suspend fun challenges(groupId: String): DataResult<List<Challenge>> =
            missing("GET /groups/$groupId/challenges")

        override suspend fun challenge(challengeId: String): DataResult<Challenge> =
            missing("GET /challenges/$challengeId")

        override suspend fun joinChallenge(challengeId: String): DataResult<Unit> =
            missing("POST /challenges/$challengeId/join")

        override suspend fun khatma(groupId: String): DataResult<GroupKhatma> =
            missing("GET /groups/$groupId/khatma")

        override suspend fun startKhatma(groupId: String): DataResult<GroupKhatma> =
            missing("POST /groups/$groupId/khatma")

        override suspend fun reportKhatma(groupId: String, pagesRead: Int): DataResult<GroupKhatma> =
            missing("POST /groups/$groupId/khatma/progress")
    }
}

/** The Arabic error copy the extras share, one line per failure the data layer can return. */
object ExtrasBErrorCopy {

    fun of(error: DataError): String = when (error) {
        is DataError.NotConfigured ->
            "هذه الميزة تحتاج الخادم، ولم يُوصل بعد على هذا الإصدار."
        is DataError.Unauthorized, is DataError.TokenExpired ->
            "سجّل الدخول أولًا."
        is DataError.Forbidden ->
            "هذا بين الأصدقاء أو أعضاء المجموعة فقط."
        is DataError.NotFound ->
            "لم نجد هذا العنصر."
        is DataError.Conflict ->
            "تمت العملية من قبل."
        is DataError.RateLimited ->
            "محاولات كثيرة في وقت قصير. انتظر قليلًا ثم أعد المحاولة."
        is DataError.Validation ->
            "لم يُقبل الطلب. راجع البيانات."
        is DataError.Transport ->
            "لا اتصال بالشبكة الآن."
        is DataError.Malformed ->
            "وصل رد غير مفهوم من الخادم."
        is DataError.Server ->
            "الخادم لم يستجب كما ينبغي."
        is DataError.AssistantUnavailable ->
            "الخدمة غير متاحة الآن."
    }
}

/**
 * Arabic-Indic digits, written here rather than imported so the logic in this package stays plain
 * Kotlin and can be compiled and tested without Android. Same output as `ArabicText.digits`.
 */
object ExtrasBNumbers {

    private val DIGITS = charArrayOf('٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩')

    fun digits(value: Int): String = digits(value.toString())

    fun digits(text: String): String = buildString(text.length) {
        for (character in text) {
            val index = character - '0'
            append(if (index in 0..9) DIGITS[index] else character)
        }
    }
}
