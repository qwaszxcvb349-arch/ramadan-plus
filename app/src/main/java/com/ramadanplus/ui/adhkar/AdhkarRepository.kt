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
        val raw = appContext.assets.open(AdhkarCatalog.DATA_ASSET)
            .bufferedReader(Charsets.UTF_8)
            .use { it.readText() }
        AdhkarCatalog.parse(raw)
    }

    fun items(): List<Dhikr> = items
}
