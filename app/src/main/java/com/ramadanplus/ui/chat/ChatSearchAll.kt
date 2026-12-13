package com.ramadanplus.ui.chat

import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.ChatApi
import java.util.TimeZone

/**
 * Search across every conversation the person is in, in one call.
 *
 * `GET /search/messages` does the searching and does the filtering: membership is the server's join
 * rather than a check here, so a conversation this person left or was removed from cannot appear,
 * and an expired or deleted message is not a hit. That is why there is no limit to disclose and no
 * "searched 20 of 34" line: one query covers everything, and the only page is the server's.
 *
 * The screen still groups the hits by conversation, because each hit carries the conversation it
 * came from, and a list of messages with no idea where they live is a list you cannot act on.
 */
object ChatSearchAll {
    /** The shortest query worth sending. The server answers an empty list below two characters. */
    const val MIN_QUERY: Int = 2

    /** One page of hits. The server takes up to fifty; this is what one screen asks for. */
    const val PAGE_SIZE: Int = 20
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
     * [groups] holds only conversations with a hit: an empty heading is a row that says nothing.
     * [nextCursor] is the server's, and null means this is all of them.
     */
    data class Ready(
        val groups: List<ChatAllSearchGroup>,
        val query: String,
        val nextCursor: String? = null,
    ) : ChatAllSearchUiState {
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
 * Runs the one search and groups what comes back.
 *
 * The hits are already newest first across every conversation, so the order of [groups] is the
 * order of their newest hit: the conversation with the most recent match is the one the person
 * most likely meant.
 */
class ChatAllSearchController(
    private val api: ChatApi,
    private val zone: TimeZone = TimeZone.getDefault(),
) {

    suspend fun search(query: String, myUserId: String): ChatAllSearchUiState =
        fetch(query, myUserId, cursor = null, previous = null)

    /**
     * The next page, appended to what is already on screen.
     *
     * The server's page is twenty hits, so without this the screen would show the newest twenty and
     * stop without saying so - which is the same lie as a search that quietly covers half the chats.
     */
    suspend fun more(current: ChatAllSearchUiState.Ready, myUserId: String): ChatAllSearchUiState {
        val cursor = current.nextCursor ?: return current
        return fetch(current.query, myUserId, cursor, previous = current)
    }

    private suspend fun fetch(
        query: String,
        myUserId: String,
        cursor: String?,
        previous: ChatAllSearchUiState.Ready?,
    ): ChatAllSearchUiState {
        val q = query.trim()
        if (q.length < ChatSearchAll.MIN_QUERY) return ChatAllSearchUiState.TooShort

        val page = when (val result = api.searchEverywhere(q, ChatSearchAll.PAGE_SIZE, cursor)) {
            is DataResult.Success -> result.value
            is DataResult.Failure -> return ChatAllSearchUiState.Failed(result.error)
        }

        val groups = LinkedHashMap<String, ChatAllSearchGroup>()
        for (hit in page.items) {
            val row = ChatFormat.searchHit(hit.message, myUserId, q, zone, snippet = hit.snippet)
            val existing = groups[hit.conversationId]
            groups[hit.conversationId] = if (existing == null) {
                ChatAllSearchGroup(
                    conversationId = hit.conversationId,
                    title = hit.conversationName.ifBlank { ChatFormat.UNKNOWN_TITLE },
                    isGroup = hit.conversationType == "group",
                    hits = listOf(row),
                )
            } else {
                existing.copy(hits = existing.hits + row)
            }
        }
        // A later page continues the conversations already on screen rather than starting again:
        // a conversation that appears on both pages keeps the hits from both.
        previous?.groups?.forEach { earlier ->
            val later = groups[earlier.conversationId]
            groups[earlier.conversationId] = if (later == null) {
                earlier
            } else {
                earlier.copy(hits = earlier.hits + later.hits)
            }
        }
        return ChatAllSearchUiState.Ready(groups.values.toList(), q, page.nextCursor)
    }
}
