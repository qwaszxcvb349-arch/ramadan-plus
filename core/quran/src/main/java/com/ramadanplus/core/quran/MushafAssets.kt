package com.ramadanplus.core.quran

import android.content.Context

/**
 * The divisions that ship inside the APK, read once per process.
 *
 * Both files come from Tanzil's Quran Metadata (v1.0, CC BY 3.0), the same source as the text, so
 * the juz and page indexes work offline and need no account.
 */
object MushafAssets {

    @Volatile
    private var pages: MushafPages? = null

    @Volatile
    private var juzs: JuzStarts? = null

    fun pages(context: Context): MushafPages = pages ?: synchronized(this) {
        pages ?: MushafPages.parse(read(context, "quran/pages.txt")).also { pages = it }
    }

    fun juzs(context: Context): JuzStarts = juzs ?: synchronized(this) {
        juzs ?: JuzStarts.parse(read(context, "quran/juzs.txt")).also { juzs = it }
    }

    private fun read(context: Context, path: String): List<String> =
        context.applicationContext.assets.open(path)
            .bufferedReader(Charsets.UTF_8)
            .use { it.readLines() }
}
