package com.ramadanplus.ui.chat.list

import android.content.Context

/**
 * Where the chosen filter is remembered.
 *
 * The list opens on the filter the user left it on, not on "الكل" every time, so the choice is
 * written the moment it is made and read once when the controller starts. The store is an interface
 * so the rule can be tested without a device.
 */
interface ChatFilterStore {
    fun read(): ChatFilter
    fun write(filter: ChatFilter)
}

/** The real store: one string in the app's own preferences. */
class PrefsChatFilterStore(context: Context) : ChatFilterStore {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    override fun read(): ChatFilter = ChatFilter.fromStored(prefs.getString(KEY_FILTER, null))

    override fun write(filter: ChatFilter) {
        prefs.edit().putString(KEY_FILTER, filter.name).apply()
    }

    private companion object {
        const val PREFS = "chat_list"
        const val KEY_FILTER = "filter"
    }
}

/** The store for tests and previews: same behaviour, kept in memory. */
class InMemoryChatFilterStore(initial: ChatFilter = ChatFilter.All) : ChatFilterStore {
    private var current: ChatFilter = initial
    override fun read(): ChatFilter = current
    override fun write(filter: ChatFilter) {
        current = filter
    }
}
