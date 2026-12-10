package com.ramadanplus.ui.quran

import android.content.Context
import android.util.Log
import com.ramadanplus.core.quran.PrintedPage
import com.ramadanplus.core.quran.PrintedPageParser
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Loads one printed page when it is opened, and keeps it for at most a week.
 *
 * The Quran Foundation developer terms allow caching their content for one week and forbid
 * scraping, so this asks for the single page being opened, never ahead, and never keeps a copy
 * older than [MAX_AGE_MS]. It returns null when it cannot get a page, and the screen then shows the
 * Tanzil text with no error.
 */
class PrintedPageStore(context: Context) {
    private val dir = File(context.cacheDir, "printed-pages").apply { mkdirs() }

    suspend fun load(page: Int): PrintedPage? = withContext(Dispatchers.IO) {
        val file = File(dir, "page-$page.json")
        if (file.exists() && System.currentTimeMillis() - file.lastModified() < MAX_AGE_MS) {
            PrintedPageParser.parse(page, file.readText())?.let { return@withContext it }
        }
        if (file.exists()) file.delete()
        val body = try {
            val connection = URL(urlFor(page)).openConnection() as HttpURLConnection
            connection.connectTimeout = 8_000
            connection.readTimeout = 10_000
            val text = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            connection.disconnect()
            text
        } catch (failure: Exception) {
            Log.i(TAG, "printed page $page unavailable: ${failure.javaClass.simpleName}")
            return@withContext null
        }
        val parsed = PrintedPageParser.parse(page, body)
        if (parsed != null) {
            file.writeText(body)
            Log.i(TAG, "printed page $page fetched, ${parsed.lines.size} lines")
        } else {
            Log.i(TAG, "printed page $page had an unexpected shape")
        }
        parsed
    }

    companion object {
        const val MAX_AGE_MS = 7L * 24 * 60 * 60 * 1000
        private const val TAG = "RamadanPrinted"

        fun urlFor(page: Int): String =
            "https://api.quran.com/api/v4/verses/by_page/$page" +
                "?mushaf=5&words=true&word_fields=text_qpc_hafs,line_number&per_page=50"
    }
}
