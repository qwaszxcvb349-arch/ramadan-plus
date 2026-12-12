package com.ramadanplus.ui.adhkar

import android.content.Context

/**
 * The bundled adhkar, read once from the APK.
 *
 * The text is in the assets because adhkar are said at Fajr and after Maghrib, on a phone that may
 * have no connection at either. Loading is lazy: the screen asks for the catalog when it opens,
 * not when the app starts.
 */
class AdhkarRepository(context: Context) {

    private val appContext = context.applicationContext

    private val items: List<Dhikr> by lazy {
        // Two tables, one list: the book's section 27 and the post-prayer set. Each is parsed by the
        // same strict parser, so a malformed line in either fails loudly instead of shrinking a
        // session without a word.
        AdhkarCatalog.parse(read(AdhkarCatalog.DATA_ASSET)) +
            AdhkarCatalog.parse(read(AdhkarCatalog.POST_PRAYER_ASSET))
    }

    private fun read(asset: String): String =
        appContext.assets.open(asset).bufferedReader(Charsets.UTF_8).use { it.readText() }

    fun items(): List<Dhikr> = items
}
