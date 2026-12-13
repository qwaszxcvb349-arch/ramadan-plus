package com.ramadanplus.ui.chat

import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.ChatApi
import java.util.TimeZone

/**
 * Search across the person's conversations, not inside one.
 *
 * The server searches one conversation at a time (`GET /conversations/{id}/search`), so this runs
 * that route across the list and groups what comes back under each conversation. That is a request
 * per conversation, which is why it stops: past [MAX_CONVERSATIONS] it would be a hundred calls for
 * a search box, so it covers the first [MAX_CONVERSATIONS] chats and says so rather than pretending
 * it searched everything.
 *
 * When the server grows a route that searches every conversation in one query, [MAX_CONVERSATIONS]
 * stops meaning anything and only this file changes.
 */
object ChatSearchAll {
    /** How many conversations one search covers. One place, so the UI can say it and the code can use it. */
    const val MAX_CONVERSATIONS: Int = 20

    /** The shortest query worth sending: the server answers nothing below two characters. */
    const val MIN_QUERY: Int = 2
}

/** What the search box on the conversation list is showing. */
sealed interface ChatAllSearchUiState {

    /** Nothing typed yet, or the box was cleared. */
    data object Idle : ChatAllSearchUiState

    /** Fewer than [ChatSearchAll.MIN_QUERY] characters: nothing was sent. */
    data object TooShort : ChatAllSearchUiState

    data object Loading : ChatAllSearchUiState

    /**
     * What came back.
     *
     * [searched] and [total] are both counted from the person's own list, so [truncated] means the
     * search stopped short and the screen can say which. A conversation with no hits is not in
     * [groups]: an empty heading is a row that says nothing.
     */
    data class Ready(
        val groups: List<ChatAllSearchGroup>,
        val searched: Int,
        val total: Int,
        val query: String,
    ) : ChatAllSearchUiState {
        val truncated: Boolean get() = searched < total
        val isEmpty: Boolean get() = groups.isEmpty()
        val hitCount: Int get() = groups.sumOf { it.hits.size }
    }

    data class Failed(val error: DataError) : ChatAllSearchUiState
}

/** One conversation's hits, with the title to head them. */
data class ChatAllSearchGroup(
    val conversationId: String,
    val title: String,
    val isGroup: Boolean,
    val hits: List<ChatSearchHit>,
)

/**
 * Runs the per-conversation search across the list.
 *
 * A conversation whose search fails is left out rather than failing the whole search: one refused
 * call should not cost the person the hits from the other nineteen. If every call fails the search
 * is [ChatAllSearchUiState.Failed], because then there is nothing to show and the reason is the
 * only useful thing left.
 */
class ChatAllSearchController(
    private val api: ChatApi,
    private val zone: TimeZone = TimeZone.getDefault(),
) {

    suspend fun search(query: String, myUserId: String): ChatAllSearchUiState {
        val q = query.trim()
        if (q.length < ChatSearchAll.MIN_QUERY) return ChatAllSearchUiState.TooShort

        val conversations = when (val result = api.conversations()) {
            is DataResult.Success -> result.value.items
            is DataResult.Failure -> return ChatAllSearchUiState.Failed(result.error)
        }
        if (conversations.isEmpty()) {
            return ChatAllSearchUiState.Ready(emptyList(), searched = 0, total = 0, query = q)
        }

        val covered = conversations.take(ChatSearchAll.MAX_CONVERSATIONS)
        val groups = mutableListOf<ChatAllSearchGroup>()
        var failures = 0
        var firstFailure: DataError? = null

        for (conversation in covered) {
            when (val result = api.search(conversation.id, q)) {
                is DataResult.Success -> {
                    val hits = result.value.items
                        .map { message -> ChatFormat.searchHit(message, myUserId, q, zone) }
                    if (hits.isNotEmpty()) {
                        groups += ChatAllSearchGroup(
                            conversationId = conversation.id,
                            title = ChatFormat.title(conversation),
                            isGroup = conversation.isGroup,
                            hits = hits,
                        )
                    }
                }
                is DataResult.Failure -> {
                    failures += 1
                    if (firstFailure == null) firstFailure = result.error
                }
            }
        }

        // Every call refused: the honest answer is the reason, not an empty result that reads as
        // "there is nothing in your chats".
        if (failures == covered.size && firstFailure != null) {
            return ChatAllSearchUiState.Failed(firstFailure)
        }
        return ChatAllSearchUiState.Ready(
            groups = groups,
            searched = covered.size,
            total = conversations.size,
            query = q,
        )
    }
}
