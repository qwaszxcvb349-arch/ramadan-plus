package com.ramadanplus.data.fake

import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.AssistantApi
import com.ramadanplus.data.api.PointsApi
import com.ramadanplus.data.model.AssistantAnswer
import com.ramadanplus.data.model.AssistantHistoryItem
import com.ramadanplus.data.model.Page
import com.ramadanplus.data.model.PointsAward
import com.ramadanplus.data.model.PointsEventKind
import com.ramadanplus.data.model.PointsSnapshot
import com.ramadanplus.data.model.PointsTransaction
import com.ramadanplus.data.model.RewardsView

/**
 * The contract's points behaviour, in memory.
 *
 * The ledger is the authority, exactly as the server's is: the amount comes from the kind's
 * table, a replay of the same kind and source id credits nothing and answers `duplicate`, and
 * the balance is the sum of what was credited. A client that sent an amount could not change
 * anything here, because there is no parameter to carry one.
 */
internal class InMemoryPointsApi(private val backend: InMemoryBackend) : PointsApi {

    /** The rewards the contract's section 7 describes, on the same backend and the same lock. */
    val rewards = InMemoryRewards(backend)

    override suspend fun rewards(): DataResult<RewardsView> = rewards.view()

    override suspend fun selectTitle(titleId: String?): DataResult<RewardsView> = rewards.selectTitle(titleId)

    override suspend fun selectFrame(frameId: String?): DataResult<RewardsView> = rewards.selectFrame(frameId)

    override suspend fun snapshot(): DataResult<PointsSnapshot> = synchronized(backend.lock) {
        val me = backend.meOrNull() ?: return@synchronized unauthorized()
        val balance = backend.balanceOf(me)
        DataResult.Success(
            PointsSnapshot(
                balance = balance,
                level = backend.levelFor(balance),
                levelNameAr = null,
                nextLevelAt = backend.nextLevelAt(balance),
                pointsToNextLevel = (backend.nextLevelAt(balance) - balance).coerceAtLeast(0),
                earnedToday = 0,
                streakDays = null,
            ),
        )
    }

    override suspend fun transactions(cursor: String?): DataResult<Page<PointsTransaction>> =
        synchronized(backend.lock) {
            val me = backend.meOrNull() ?: return@synchronized unauthorized()
            DataResult.Success(Page(backend.ledgerFor(me).toList(), nextCursor = null))
        }

    override suspend fun report(kind: PointsEventKind, sourceId: String): DataResult<PointsAward> =
        synchronized(backend.lock) {
            val me = backend.meOrNull() ?: return@synchronized unauthorized()
            val source = sourceId.trim()
            if (source.isEmpty()) return@synchronized validation("a source id is required")

            val ledger = backend.ledgerFor(me)
            val balance = ledger.sumOf { it.amount }
            if (ledger.any { it.kind == kind.wire && it.sourceId == source }) {
                return@synchronized DataResult.Success(
                    PointsAward(awarded = 0, balance = balance, duplicate = true),
                )
            }
            val amount = kind.award.points
            ledger += PointsTransaction(
                id = backend.nextId("ptx"),
                kind = kind.wire,
                amount = amount,
                balanceAfter = balance + amount,
                sourceId = source,
                createdAt = backend.now(),
            )
            DataResult.Success(
                PointsAward(awarded = amount, balance = balance + amount, duplicate = false),
            )
        }
}

/**
 * The assistant's contract, answered from a fixed script.
 *
 * There is no model here and no Islamic content of its own: every answer says it is a test
 * answer. A fake that invented religious guidance would be the most dangerous thing in this
 * package, so it refuses that role outright.
 */
internal class InMemoryAssistantApi(private val backend: InMemoryBackend) : AssistantApi {

    override suspend fun ask(question: String, screen: String?, locale: String): DataResult<AssistantAnswer> =
        synchronized(backend.lock) {
            val me = backend.meOrNull() ?: return@synchronized unauthorized()
            val text = question.trim()
            if (text.isEmpty()) return@synchronized validation("a question is required")

            val answer = AssistantAnswer(
                answer = "إجابة تجريبية من الخادم الوهمي: لا يوجد نموذج حقيقي في هذا الاختبار. " +
                    "تم تسجيل سؤالك كما هو.",
                sources = emptyList(),
                confidence = "limited",
                disclaimerAr = "هذه إجابة اختبارية من خادم وهمي، وليست فتوى ولا معلومة شرعية موثوقة.",
                requestId = backend.nextId("ask"),
            )
            backend.assistantQuestions += AssistantHistoryItem(
                id = answer.requestId ?: "",
                question = text,
                answer = answer.answer,
                createdAt = backend.now(),
            )
            DataResult.Success(answer)
        }

    override suspend fun history(cursor: String?): DataResult<Page<AssistantHistoryItem>> =
        synchronized(backend.lock) {
            val me = backend.meOrNull() ?: return@synchronized unauthorized()
            DataResult.Success(Page(backend.assistantQuestions.toList().reversed(), nextCursor = null))
        }
}
