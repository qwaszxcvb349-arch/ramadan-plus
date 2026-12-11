package com.ramadanplus.ui.rewards

import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.PointsApi
import com.ramadanplus.data.model.PointsTransaction
import com.ramadanplus.data.model.RewardsView

/**
 * What the rewards screens draw.
 *
 * [Loaded.view] is the server's answer as it arrived. Nothing here derives a balance, a level or
 * "earned": those come from [RewardsView] and are only ever replaced by a newer answer from the
 * server, so two screens cannot show two different numbers and the app cannot grant itself a title.
 */
sealed interface RewardsUiState {

    data object Loading : RewardsUiState

    /** [needsSession] is true when the only missing thing is a signed-in account. */
    data class Unavailable(val messageAr: String, val needsSession: Boolean = false) : RewardsUiState

    data class Loaded(
        val view: RewardsView,
        /** The id of the title or frame a choice is being saved for, so the row can say "جارٍ الحفظ". */
        val savingId: String? = null,
        val noticeAr: String? = null,
        val actionErrorAr: String? = null,
    ) : RewardsUiState
}

/**
 * The rewards calls, over the real [PointsApi].
 *
 * Not a ViewModel: it holds no Android type and no dispatcher, so a plain JVM test drives it
 * against the in-memory backend through the same interface the app uses.
 *
 * It reads one endpoint and writes one: `GET /me/rewards` and `PUT /me/rewards`. It does not call
 * `GET /points` separately, because the rewards answer already carries the server's summary and a
 * second call could disagree with the first.
 */
class RewardsController(private val points: PointsApi) {

    suspend fun load(): RewardsUiState = when (val result = points.rewards()) {
        is DataResult.Success -> RewardsUiState.Loaded(result.value)
        is DataResult.Failure -> RewardsUiState.Unavailable(
            messageAr = RewardsCopy.errorAr(result.error),
            needsSession = RewardsCopy.needsSession(result.error),
        )
    }

    /**
     * Chooses the title to show. [titleId] null clears the choice.
     *
     * The answer is the server's whole view again, so the screen after a choice is the server's
     * state, not the client's guess at it.
     */
    suspend fun chooseTitle(titleId: String?, current: RewardsUiState): RewardsUiState {
        if (current !is RewardsUiState.Loaded) return current
        val result = points.selectTitle(titleId)
        return apply(current, result, savingId = titleId ?: current.view.selection.titleId, noticeAr = "تم اختيار اللقب.")
    }

    /** Chooses the frame to show. [frameId] null clears the choice. */
    suspend fun chooseFrame(frameId: String?, current: RewardsUiState): RewardsUiState {
        if (current !is RewardsUiState.Loaded) return current
        val result = points.selectFrame(frameId)
        return apply(current, result, savingId = frameId ?: current.view.selection.frameId, noticeAr = "تم اختيار الإطار.")
    }

    private fun apply(
        current: RewardsUiState.Loaded,
        result: DataResult<RewardsView>,
        savingId: String?,
        noticeAr: String,
    ): RewardsUiState = when (result) {
        is DataResult.Success -> current.copy(view = result.value, savingId = null, noticeAr = noticeAr, actionErrorAr = null)
        is DataResult.Failure -> current.copy(
            savingId = null,
            noticeAr = null,
            actionErrorAr = RewardsCopy.errorAr(result.error),
        )
    }
}

/** One row of the points history. [balanceAfter] is the server's running total at that entry. */
data class PointsHistoryRow(
    val id: String,
    val kindAr: String,
    val amountAr: String,
    val balanceAfterAr: String,
    val dateAr: String?,
)

/**
 * The points history: `GET /points/transactions`, one page at a time.
 *
 * The rows are the server's ledger, newest first as the server orders them. The controller keeps
 * the cursor it was given and never invents one, and it drops a repeated id so a retried page
 * cannot draw the same entry twice.
 */
data class PointsHistoryState(
    val loading: Boolean = true,
    val rows: List<PointsHistoryRow> = emptyList(),
    val nextCursor: String? = null,
    val errorAr: String? = null,
    val needsSession: Boolean = false,
    val loadingMore: Boolean = false,
    val moreErrorAr: String? = null,
) {
    val emptyAr: String?
        get() = when {
            loading || errorAr != null || rows.isNotEmpty() -> null
            else -> "لا نقاط مسجّلة بعد."
        }

    val canLoadMore: Boolean get() = nextCursor != null && !loading && !loadingMore
}

class PointsHistoryController(
    private val points: PointsApi,
    private val zone: java.util.TimeZone = java.util.TimeZone.getDefault(),
) {

    /** The first page. A failure replaces the state rather than keeping rows that may be stale. */
    suspend fun load(): PointsHistoryState = when (val result = points.transactions(null)) {
        is DataResult.Success -> PointsHistoryState(
            loading = false,
            rows = rows(result.value.items),
            nextCursor = result.value.nextCursor,
        )
        is DataResult.Failure -> PointsHistoryState(
            loading = false,
            errorAr = RewardsCopy.errorAr(result.error),
            needsSession = RewardsCopy.needsSession(result.error),
        )
    }

    /** The next page, appended. A failure keeps the rows already read and says what went wrong. */
    suspend fun loadMore(current: PointsHistoryState): PointsHistoryState {
        val cursor = current.nextCursor ?: return current
        if (current.loading || current.loadingMore) return current
        val pending = current.copy(loadingMore = true, moreErrorAr = null)
        return when (val result = points.transactions(cursor)) {
            is DataResult.Success -> pending.copy(
                loadingMore = false,
                rows = (current.rows + rows(result.value.items)).distinctBy { it.id },
                nextCursor = result.value.nextCursor,
            )
            is DataResult.Failure -> pending.copy(
                loadingMore = false,
                moreErrorAr = RewardsCopy.errorAr(result.error),
            )
        }
    }

    private fun rows(items: List<PointsTransaction>): List<PointsHistoryRow> = items.map { entry ->
        PointsHistoryRow(
            id = entry.id,
            kindAr = RewardsFormat.kindAr(entry.kind),
            amountAr = RewardsFormat.amountAr(entry.amount),
            balanceAfterAr = RewardsFormat.number(entry.balanceAfter),
            dateAr = RewardsFormat.dateAr(entry.createdAt, zone),
        )
    }
}
