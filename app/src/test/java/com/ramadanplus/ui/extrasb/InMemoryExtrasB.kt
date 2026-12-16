package com.ramadanplus.ui.extrasb

import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult

/**
 * The extras' three calls, implemented in memory the way the deployed service implements them.
 *
 * This is not a recorder: it deals a khatma's 604 pages across the members, caps a progress report
 * at the reporter's own share, keeps one challenge per group and refuses a card when the test asks
 * it to fail. The controllers under test talk to [ExtrasBApi], the same interface the real client
 * implements, so what they are tested against is the contract rather than a stub.
 */
class InMemoryExtrasB : ExtrasBApi {

    data class SentCard(
        val conversationId: String,
        val clientId: String,
        val designId: String,
        val titleAr: String,
        val body: String,
    )

    val cards = mutableListOf<SentCard>()

    /** The next call fails with this, then the field clears. */
    var failNext: DataError? = null

    private val boards = mutableMapOf<String, List<BoardEntry>>()
    private val challenges = mutableMapOf<String, Challenge>()
    private val challengeByGroup = mutableMapOf<String, String>()
    private val khatmas = mutableMapOf<String, GroupKhatma>()
    private val members = mutableMapOf<String, List<Pair<String, String>>>()
    private var counter = 0

    fun seedBoard(groupId: String, entries: List<BoardEntry>) {
        boards[groupId] = entries
    }

    fun seedMembers(groupId: String, members: List<Pair<String, String>>) {
        this.members[groupId] = members
    }

    private fun takeFailure(): DataError? {
        val failure = failNext
        failNext = null
        return failure
    }

    override suspend fun sendCard(
        conversationId: String,
        clientId: String,
        designId: String,
        titleAr: String,
        body: String,
    ): DataResult<Unit> {
        takeFailure()?.let { return DataResult.Failure(it) }
        cards += SentCard(conversationId, clientId, designId, titleAr, body)
        return DataResult.Success(Unit)
    }

    override suspend fun board(groupId: String): DataResult<List<BoardEntry>> {
        takeFailure()?.let { return DataResult.Failure(it) }
        val entries = boards[groupId] ?: return DataResult.Failure(DataError.NotFound("no group $groupId"))
        return DataResult.Success(entries)
    }

    override suspend fun createChallenge(groupId: String, draft: ChallengeDraft): DataResult<Challenge> {
        takeFailure()?.let { return DataResult.Failure(it) }
        val challenge = Challenge(
            id = "ch_" + (++counter),
            groupId = groupId,
            title = draft.title.trim(),
            description = draft.description.trim().ifEmpty { null },
            targetType = draft.target.key,
            targetValue = draft.targetValue,
            startsAt = draft.startsAt,
            endsAt = draft.endsAt,
            participants = emptyList(),
        )
        challenges[challenge.id] = challenge
        challengeByGroup[groupId] = challenge.id
        return DataResult.Success(challenge)
    }

    override suspend fun challenges(groupId: String): DataResult<List<Challenge>> {
        takeFailure()?.let { return DataResult.Failure(it) }
        return DataResult.Success(
            challengeByGroup[groupId]?.let { id -> challenges[id] }?.let { listOf(it) } ?: emptyList(),
        )
    }

    override suspend fun challenge(challengeId: String): DataResult<Challenge> {
        takeFailure()?.let { return DataResult.Failure(it) }
        val challenge = challenges[challengeId]
            ?: return DataResult.Failure(DataError.NotFound("no challenge $challengeId"))
        return DataResult.Success(challenge)
    }

    override suspend fun joinChallenge(challengeId: String): DataResult<Unit> {
        takeFailure()?.let { return DataResult.Failure(it) }
        val challenge = challenges[challengeId]
            ?: return DataResult.Failure(DataError.NotFound("no challenge $challengeId"))
        val me = me ?: return DataResult.Failure(DataError.Unauthorized("no session"))
        if (challenge.participants.none { it.userId == me }) {
            challenges[challengeId] = challenge.copy(
                participants = challenge.participants + ChallengeParticipant(me, myName, null, 0),
            )
        }
        return DataResult.Success(Unit)
    }

    override suspend fun khatma(groupId: String): DataResult<GroupKhatma> {
        takeFailure()?.let { return DataResult.Failure(it) }
        val khatma = khatmas[groupId]
            ?: return DataResult.Failure(DataError.NotFound("No group khatma yet."))
        return DataResult.Success(khatma)
    }

    override suspend fun startKhatma(groupId: String): DataResult<GroupKhatma> {
        takeFailure()?.let { return DataResult.Failure(it) }
        val people = members[groupId].orEmpty()
        if (people.isEmpty()) return DataResult.Failure(DataError.Validation("no members"))
        val per = (KhatmaPages.TOTAL / people.size) + if (KhatmaPages.TOTAL % people.size == 0) 0 else 1
        val assignments = people.mapIndexed { index, (userId, name) ->
            val from = index * per + 1
            val to = minOf(KhatmaPages.TOTAL, (index + 1) * per)
            KhatmaAssignment(userId, name, from, to, 0)
        }
        val khatma = GroupKhatma(
            id = "kh_" + (++counter),
            groupId = groupId,
            totalPages = KhatmaPages.TOTAL,
            pagesRead = 0,
            assignments = assignments,
            createdAt = "2026-12-11T00:00:00Z",
        )
        khatmas[groupId] = khatma
        return DataResult.Success(khatma)
    }

    override suspend fun reportKhatma(groupId: String, pagesRead: Int): DataResult<GroupKhatma> {
        takeFailure()?.let { return DataResult.Failure(it) }
        val khatma = khatmas[groupId]
            ?: return DataResult.Failure(DataError.NotFound("No group khatma yet."))
        val me = me ?: return DataResult.Failure(DataError.Unauthorized("no session"))
        val updated = khatma.assignments.map { assignment ->
            if (assignment.userId != me) {
                assignment
            } else {
                assignment.copy(pagesRead = pagesRead.coerceIn(0, assignment.pages))
            }
        }
        val next = khatma.copy(assignments = updated, pagesRead = updated.sumOf { it.pagesRead })
        khatmas[groupId] = next
        return DataResult.Success(next)
    }

    /** Who is signed in, so joining and reporting behave as they do for a real caller. */
    var me: String? = null

    var myName: String = "أنا"

    fun challengeIdFor(groupId: String): String? = challengeByGroup[groupId]
}

/** The mushaf's page count, written once for the in-memory khatma. */
private object KhatmaPages {
    const val TOTAL = 604
}
