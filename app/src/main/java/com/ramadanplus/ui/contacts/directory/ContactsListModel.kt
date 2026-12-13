package com.ramadanplus.ui.contacts.directory

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.FriendsApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * The contacts list's state and its one call.
 *
 * It is a plain state holder, like `ContactInfoModel`: the screen remembers it, calls [load] once,
 * and reads what it publishes. The list is `GET /friends` and nothing else - the server has no
 * contact book, no address-book upload and no way to add a person by number, so this screen is the
 * app's own directory of the people this account is friends with.
 *
 * Three states are kept apart on purpose. [error] non-null with an empty list is "we could not ask";
 * an empty list with no error is "the server says you have no friends yet"; and a query that
 * matches nobody is neither of those. A screen that folds them together shows "no contacts" to
 * someone whose network just dropped.
 */
class ContactsListModel(
    private val friends: FriendsApi,
    private val scope: CoroutineScope,
) {

    var loading by mutableStateOf(true)
        private set

    var loadingMore by mutableStateOf(false)
        private set

    var error by mutableStateOf<DataError?>(null)
        private set

    var people by mutableStateOf<List<DirectoryPerson>>(emptyList())
        private set

    /** The search field's own text. Filtering happens over the loaded pages, not on the server. */
    var query by mutableStateOf("")
        private set

    /** True while the server has more pages than the list is showing. */
    var hasMore by mutableStateOf(false)
        private set

    /** True once the server answered at least once, so an empty list means "nobody", not "not yet". */
    var loadedOnce by mutableStateOf(false)
        private set

    private var cursor: String? = null
    private var inFlight = false

    /** The rows the search leaves, in the order the server sent them. */
    val visible: List<DirectoryPerson> get() = DirectoryPeople.search(people, query)

    /**
     * Reads the first pages of `GET /friends`.
     *
     * [AUTO_PAGES] pages are read in one go so the list opens with an alphabet rather than with a
     * "load more" button; anything past that waits for [loadMore], and the screen says so.
     */
    fun load() {
        if (inFlight) return
        inFlight = true
        loading = true
        scope.launch {
            val collected = mutableListOf<DirectoryPerson>()
            var next: String? = null
            var failure: DataError? = null
            var pages = 0
            do {
                when (val result = friends.friends(next)) {
                    is DataResult.Success -> {
                        collected += result.value.items.map(DirectoryPeople::of)
                        next = result.value.nextCursor
                        pages += 1
                    }

                    is DataResult.Failure -> {
                        failure = result.error
                        next = null
                    }
                }
            } while (failure == null && next != null && pages < AUTO_PAGES)

            if (failure == null) {
                people = collected
                cursor = next
                hasMore = next != null
                loadedOnce = true
                error = null
            } else {
                // The last good list stays on screen: a dropped connection is not evidence that
                // this account has no friends.
                error = failure
            }
            loading = false
            inFlight = false
        }
    }

    /** Reads the next page, keeping what is already listed. */
    fun loadMore() {
        val next = cursor ?: return
        if (inFlight) return
        inFlight = true
        loadingMore = true
        scope.launch {
            when (val result = friends.friends(next)) {
                is DataResult.Success -> {
                    people = people + result.value.items.map(DirectoryPeople::of)
                    cursor = result.value.nextCursor
                    hasMore = result.value.nextCursor != null
                    error = null
                }

                is DataResult.Failure -> error = result.error
            }
            loadingMore = false
            inFlight = false
        }
    }

    /** The search field's own text. Filtering is local, so this never touches the network. */
    fun updateQuery(value: String) {
        query = value
    }

    companion object {
        /** How many pages of `GET /friends` the first load reads without being asked. */
        const val AUTO_PAGES = 4
    }
}
