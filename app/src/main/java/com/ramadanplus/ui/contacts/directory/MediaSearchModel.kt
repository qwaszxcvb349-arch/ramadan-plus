package com.ramadanplus.ui.contacts.directory

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * What one filter of the media screen is showing.
 *
 * [loadedOnce] is what keeps an empty filter apart from an unread one: a filter that has not been
 * read yet draws nothing, and a filter the server answered with nothing draws its own empty state.
 */
data class MediaFilterPage(
    val items: List<SharedMediaItem> = emptyList(),
    val loading: Boolean = false,
    val error: DataError? = null,
    val cursor: String? = null,
    val hasMore: Boolean = false,
    val messagesRead: Int = 0,
    val loadedOnce: Boolean = false,
)

/**
 * The media and link search's state, one page set per filter.
 *
 * Each filter keeps its own read position, so switching back to one already read costs nothing and
 * does not throw away what it found. The model holds no rules: what a filter can find, and how far
 * a read got, come from [ConversationMediaIndex].
 */
class MediaSearchModel(
    private val index: ConversationMediaIndex,
    private val conversationId: String,
    private val scope: CoroutineScope,
) {

    var filter by mutableStateOf(MediaFilter.Images)
        private set

    var pages by mutableStateOf<Map<MediaFilter, MediaFilterPage>>(emptyMap())
        private set

    /** What the server can do for the filter on screen. */
    val support: FilterSupport get() = index.support(filter)

    /** The filter on screen, as it stands. */
    val current: MediaFilterPage get() = pages[filter] ?: MediaFilterPage()

    /**
     * Shows [next], reading it the first time it is asked for.
     *
     * A filter whose type the server cannot carry is not read at all: it would be a request that
     * can only ever come back empty, and the screen says why instead.
     */
    fun select(next: MediaFilter) {
        filter = next
        val page = pages[next] ?: MediaFilterPage()
        if (page.loadedOnce || page.loading) return
        if (index.support(next) is FilterSupport.NoMessageType) {
            pages = pages + (next to page.copy(loadedOnce = true))
            return
        }
        read(next, cursor = null)
    }

    /** Reads the page before the oldest one this filter has. */
    fun loadMore() {
        val page = current
        if (page.loading || !page.hasMore) return
        read(filter, page.cursor)
    }

    /** Tries the same read again after a failure. */
    fun retry() {
        val page = current
        if (page.loading) return
        read(filter, page.cursor)
    }

    /** True when this filter has been read and came back empty. */
    val currentIsEmpty: Boolean get() = current.loadedOnce && current.items.isEmpty() && current.error == null

    private fun read(target: MediaFilter, cursor: String?) {
        val before = pages[target] ?: MediaFilterPage()
        pages = pages + (target to before.copy(loading = true, error = null))
        scope.launch {
            when (val result = index.page(conversationId, target, cursor)) {
                is DataResult.Success -> {
                    val page = result.value
                    val merged = if (cursor == null) page.items else before.items + page.items
                    pages = pages + (
                        target to MediaFilterPage(
                            items = merged,
                            loading = false,
                            error = null,
                            cursor = page.nextCursor,
                            hasMore = page.nextCursor != null,
                            messagesRead = before.messagesRead + page.messagesRead,
                            loadedOnce = true,
                        )
                        )
                }

                is DataResult.Failure -> {
                    pages = pages + (target to before.copy(loading = false, error = result.error, loadedOnce = true))
                }
            }
        }
    }
}
