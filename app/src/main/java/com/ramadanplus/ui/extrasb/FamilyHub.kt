package com.ramadanplus.ui.extrasb

import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.AccountsApi
import com.ramadanplus.data.api.GroupsApi
import java.util.TimeZone

/** A group, as the family screen lists it. */
data class FamilyGroup(val id: String, val nameAr: String, val memberCount: Int, val myRole: String)

/** The three tabs of the family screen: one per Phase 13 row it closes. */
enum class FamilyTab(val labelAr: String) {
    Board("لوحة الإنجازات"),
    Challenge("تحدي العائلة"),
    Khatma("رفيق الختمة"),
}

/** Everything the family screen draws. One state, so the three tabs cannot disagree about the group. */
data class FamilyHubState(
    val loadingGroups: Boolean = true,
    val groups: List<FamilyGroup> = emptyList(),
    val groupsErrorAr: String? = null,
    val selectedGroupId: String? = null,
    val tab: FamilyTab = FamilyTab.Board,
    val boardLoading: Boolean = false,
    val boardRows: List<BoardRow> = emptyList(),
    val boardErrorAr: String? = null,
    val challengeLoading: Boolean = false,
    val challenge: Challenge? = null,
    val challengeErrorAr: String? = null,
    val challengeNoteAr: String? = null,
    val khatmaLoading: Boolean = false,
    val khatma: KhatmaCompanionView? = null,
    val khatmaErrorAr: String? = null,
    val khatmaNoteAr: String? = null,
    val draft: ChallengeDraft = ChallengeDraft(),
    val todayIso: String = "",
    val myUserId: String = "",
) {
    val selectedGroup: FamilyGroup? get() = groups.firstOrNull { it.id == selectedGroupId }

    val daysLeft: Int? get() = challenge?.let { ChallengeMath.daysLeft(it.endsAt, todayIso) }

    val draftVerdict: ChallengeRules.Verdict get() = ChallengeRules.check(draft)

    val canCreate: Boolean
        get() = selectedGroupId != null && draftVerdict is ChallengeRules.Verdict.Ok

    val noGroupsAr: String?
        get() = if (!loadingGroups && groupsErrorAr == null && groups.isEmpty()) {
            "لا مجموعات بعد. أنشئ مجموعة للعائلة من شاشة المجموعات، ثم ارجع إلى هنا."
        } else {
            null
        }
}

/**
 * Where this phone remembers which challenge belongs to which group.
 *
 * The deployed service can create a challenge and read one by id, but it has no "list this
 * group's challenges" call, so the app cannot discover one it was not told about. What it can do
 * honestly is remember the id of the challenge created here and open that one again; a member who
 * did not create it needs the id from the group's notification. That gap is reported rather than
 * papered over with a list the server does not have.
 */
interface ChallengeMemory {
    fun idFor(groupId: String): String?

    fun remember(groupId: String, challengeId: String)
}

/** The default for tests and for a phone that has not created a challenge yet. */
class InMemoryChallengeMemory : ChallengeMemory {
    private val ids = LinkedHashMap<String, String>()

    override fun idFor(groupId: String): String? = ids[groupId]

    override fun remember(groupId: String, challengeId: String) {
        ids[groupId] = challengeId
    }
}

/**
 * The three Phase 13 group features over one screen: the shared board, the family challenge and
 * the khatma companion.
 *
 * It reads the group list from [GroupsApi] (already wired) and the three extras from
 * [ExtrasBApi]. Nothing here writes to the server except the three actions the person taps:
 * create a challenge, join one, start a khatma, report pages.
 */
class FamilyHubController(
    private val groups: GroupsApi,
    private val accounts: AccountsApi,
    private val extras: ExtrasBApi = ExtrasBDeps.api(),
    private val memory: ChallengeMemory = InMemoryChallengeMemory(),
    private val clock: () -> Long = System::currentTimeMillis,
    private val zone: TimeZone = TimeZone.getDefault(),
) {

    /** The group list, who I am, and today's date. Everything the other tabs need to start. */
    suspend fun load(previous: FamilyHubState = FamilyHubState()): FamilyHubState {
        val now = clock()
        val today = IsoDates.isoDay(now, zone.getOffset(now))
        val me = when (val result = accounts.me()) {
            is DataResult.Success -> result.value.user.id
            is DataResult.Failure -> ""
        }
        return when (val result = groups.mine()) {
            is DataResult.Success -> {
                val listed = result.value.items.map {
                    FamilyGroup(
                        id = it.id,
                        nameAr = it.name.ifBlank { "مجموعة" },
                        memberCount = it.memberCount,
                        myRole = it.myRole,
                    )
                }
                previous.copy(
                    loadingGroups = false,
                    groups = listed,
                    groupsErrorAr = null,
                    selectedGroupId = previous.selectedGroupId ?: listed.firstOrNull()?.id,
                    todayIso = today,
                    myUserId = me,
                )
            }
            is DataResult.Failure -> previous.copy(
                loadingGroups = false,
                groupsErrorAr = ExtrasBErrorCopy.of(result.error),
                todayIso = today,
                myUserId = me,
            )
        }
    }

    suspend fun loadBoard(state: FamilyHubState, groupId: String): FamilyHubState {
        if (groupId.isBlank()) return state.copy(boardLoading = false, boardErrorAr = "اختر مجموعة أولًا.")
        return when (val result = extras.board(groupId)) {
            is DataResult.Success -> state.copy(
                boardLoading = false,
                boardRows = BoardRanking.rows(result.value),
                boardErrorAr = null,
            )
            is DataResult.Failure -> state.copy(
                boardLoading = false,
                boardRows = emptyList(),
                boardErrorAr = ExtrasBErrorCopy.of(result.error),
            )
        }
    }

    /**
     * The challenge this group has, if this phone knows its id.
     *
     * A `not_found` here is the ordinary case - nobody has made one yet - so it reads as "no
     * challenge", not as an error.
     */
    suspend fun loadChallenge(state: FamilyHubState, groupId: String): FamilyHubState {
        // The id this phone created, or - for anyone who did not create it - the group's own list.
        // The screen used to stop at the first case, so a second member read "لا يوجد تحدٍّ في هذه
        // المجموعة بعد" while the challenge was right there.
        val known = memory.idFor(groupId) ?: run {
            when (val listed = extras.challenges(groupId)) {
                is DataResult.Success -> listed.value.firstOrNull()?.also { memory.remember(groupId, it.id) }?.id
                is DataResult.Failure -> return state.copy(
                    challengeLoading = false,
                    challenge = null,
                    challengeErrorAr = ExtrasBErrorCopy.of(listed.error),
                    challengeNoteAr = null,
                )
            }
        } ?: return state.copy(
            challengeLoading = false,
            challenge = null,
            challengeErrorAr = null,
            challengeNoteAr = "لا يوجد تحدٍّ في هذه المجموعة بعد.",
        )
        return when (val result = extras.challenge(known)) {
            is DataResult.Success -> state.copy(
                challengeLoading = false,
                challenge = result.value,
                challengeErrorAr = null,
                challengeNoteAr = null,
            )
            is DataResult.Failure -> state.copy(
                challengeLoading = false,
                challenge = null,
                challengeErrorAr = ExtrasBErrorCopy.of(result.error),
                challengeNoteAr = null,
            )
        }
    }

    /** Creates the draft as a challenge in [groupId] and remembers it for next time. */
    suspend fun createChallenge(state: FamilyHubState, groupId: String): FamilyHubState {
        if (groupId.isBlank()) return state.copy(challengeErrorAr = "اختر مجموعة أولًا.")
        val verdict = ChallengeRules.check(state.draft)
        if (verdict is ChallengeRules.Verdict.Problem) {
            return state.copy(challengeErrorAr = verdict.messageAr)
        }
        return when (val result = extras.createChallenge(groupId, state.draft)) {
            is DataResult.Success -> {
                memory.remember(groupId, result.value.id)
                state.copy(
                    challengeLoading = false,
                    challenge = result.value,
                    challengeErrorAr = null,
                    challengeNoteAr = "أُنشئ التحدي، ووصل أعضاء المجموعة إشعار به.",
                    draft = ChallengeDraft(),
                )
            }
            is DataResult.Failure -> state.copy(challengeErrorAr = ExtrasBErrorCopy.of(result.error))
        }
    }

    /** Joins the challenge this phone knows about, then reloads it so the member list is current. */
    suspend fun joinChallenge(state: FamilyHubState, groupId: String): FamilyHubState {
        val current = state.challenge ?: return state.copy(challengeErrorAr = "لا يوجد تحدٍّ للانضمام إليه.")
        return when (val result = extras.joinChallenge(current.id)) {
            is DataResult.Success -> loadChallenge(
                state.copy(challengeNoteAr = "انضممت إلى التحدي."),
                groupId,
            )
            is DataResult.Failure -> state.copy(challengeErrorAr = ExtrasBErrorCopy.of(result.error))
        }
    }

    suspend fun loadKhatma(state: FamilyHubState, groupId: String): FamilyHubState {
        if (groupId.isBlank()) return state.copy(khatmaLoading = false, khatmaErrorAr = "اختر مجموعة أولًا.")
        return when (val result = extras.khatma(groupId)) {
            is DataResult.Success -> state.copy(
                khatmaLoading = false,
                khatma = KhatmaMath.view(result.value, state.myUserId),
                khatmaErrorAr = null,
                khatmaNoteAr = null,
            )
            is DataResult.Failure -> state.copy(
                khatmaLoading = false,
                khatma = null,
                // No khatma yet is the ordinary case, not a failure to shout about.
                khatmaErrorAr = if (result.error is com.ramadanplus.data.DataError.NotFound) {
                    null
                } else {
                    ExtrasBErrorCopy.of(result.error)
                },
                khatmaNoteAr = if (result.error is com.ramadanplus.data.DataError.NotFound) {
                    "لا ختمة في هذه المجموعة بعد."
                } else {
                    null
                },
            )
        }
    }

    suspend fun startKhatma(state: FamilyHubState, groupId: String): FamilyHubState {
        if (groupId.isBlank()) return state.copy(khatmaErrorAr = "اختر مجموعة أولًا.")
        return when (val result = extras.startKhatma(groupId)) {
            is DataResult.Success -> state.copy(
                khatmaLoading = false,
                khatma = KhatmaMath.view(result.value, state.myUserId),
                khatmaErrorAr = null,
                khatmaNoteAr = "بدأت الختمة، ووُزّعت الصفحات على الأعضاء.",
            )
            is DataResult.Failure -> state.copy(khatmaErrorAr = ExtrasBErrorCopy.of(result.error))
        }
    }

    /** Reports [step] more pages read, capped at what is left of my share. */
    suspend fun reportPages(state: FamilyHubState, groupId: String, step: Int): FamilyHubState {
        val current = state.khatma ?: return state.copy(khatmaErrorAr = "لا ختمة في هذه المجموعة.")
        val pages = KhatmaMath.pagesToReport(current, step)
        if (pages <= 0) return state.copy(khatmaNoteAr = "لا صفحات متبقية في نصيبك.")
        val assignment = current.myAssignment
        val already = assignment?.pagesRead ?: 0
        return when (val result = extras.reportKhatma(groupId, already + pages)) {
            is DataResult.Success -> state.copy(
                khatmaLoading = false,
                khatma = KhatmaMath.view(result.value, state.myUserId),
                khatmaErrorAr = null,
                khatmaNoteAr = "سُجّل " + ExtrasBNumbers.digits(pages) + " صفحة.",
            )
            is DataResult.Failure -> state.copy(khatmaErrorAr = ExtrasBErrorCopy.of(result.error))
        }
    }
}
