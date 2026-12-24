package com.ramadanplus.web

import android.content.Context
import android.util.Base64
import android.util.Log
import android.webkit.WebView
import org.json.JSONTokener
import java.io.File

/**
 * «أذان من ملفك»: a recording the person picked from their own phone, for one prayer.
 *
 * The page keeps the file as a blob in its own storage, and a blob is only readable inside the page -
 * a notification channel needs a URI the phone can open, and when the app is closed there is no page
 * at all. So the bytes are pulled out of the page once, written into the app's own `adhan/` folder,
 * and played from there. The page's copy stays where it is; this one is what rings.
 *
 * Nothing is invented here. A prayer whose file the page no longer has is left with no recording, and
 * that prayer stays silent rather than ringing somebody else's adhan.
 */
object OwnAdhan {

    private const val TAG = "RamadanPlusAdhan"
    private const val CHUNK = 262144          // a multiple of four, so each piece decodes on its own
    private const val POLL_MS = 700L
    private const val GIVE_UP_POLLS = 60      // forty-two seconds for a twelve-megabyte file

    private fun unquote(raw: String?): String =
        runCatching { JSONTokener(raw ?: "null").nextValue() as? String }.getOrNull() ?: ""

    private fun extensionFor(mime: String): String = when (mime.lowercase()) {
        "audio/mpeg", "audio/mp3" -> "mp3"
        "audio/mp4", "audio/aac", "audio/x-m4a" -> "m4a"
        "audio/ogg" -> "ogg"
        "audio/wav", "audio/x-wav" -> "wav"
        "audio/flac", "audio/x-flac" -> "flac"
        else -> "bin"
    }

    /** Asks the page for one prayer's recording and copies it into the app's folder. */
    fun pull(webView: WebView, prayer: String) {
        val start = "(function(){try{" +
            "window.__rpOwnB64=null;window.__rpOwnMime='';window.__rpOwnState='start';" +
            "var u=(window.RPAdhanFile&&RPAdhanFile.url)?RPAdhanFile.url('" + prayer + "'):'';" +
            "if(!u){window.__rpOwnState='none';return 'none';}" +
            "fetch(u).then(function(r){return r.blob();})" +
            ".then(function(b){return new Promise(function(res,rej){var fr=new FileReader();" +
            "fr.onload=function(){res(String(fr.result||''));};fr.onerror=function(e){rej(e);};" +
            "fr.readAsDataURL(b);});})" +
            ".then(function(d){window.__rpOwnMime=(d.match(/^data:([^;,]+)/)||[])[1]||'';" +
            "window.__rpOwnB64=d.slice(d.indexOf(',')+1);" +
            "window.__rpOwnState='done:'+window.__rpOwnB64.length;})" +
            ".catch(function(e){window.__rpOwnState='error:'+e;});" +
            "return 'started';}catch(e){return 'err:'+e;}})()"
        webView.evaluateJavascript(start) { raw ->
            val how = unquote(raw)
            when {
                how == "none" -> {
                    Log.i(TAG, "own recording for " + prayer + ": the page has none, so this prayer stays silent")
                    removeOwn(webView.context, prayer)
                }
                how.startsWith("err") -> Log.w(TAG, "own recording for " + prayer + " was not asked for: " + how)
                else -> poll(webView, prayer, 0)
            }
        }
    }

    private fun poll(webView: WebView, prayer: String, tries: Int) {
        if (tries > GIVE_UP_POLLS) {
            Log.w(TAG, "own recording for " + prayer + ": the page did not hand it over in time")
            return
        }
        webView.postDelayed({
            webView.evaluateJavascript("(function(){try{return String(window.__rpOwnState||'');}catch(e){return 'error:'+e;}})()") { raw ->
                val state = unquote(raw)
                when {
                    state.startsWith("done:") -> {
                        val length = state.removePrefix("done:").toIntOrNull() ?: 0
                        if (length <= 0) {
                            Log.w(TAG, "own recording for " + prayer + ": the page handed over nothing")
                            return@evaluateJavascript
                        }
                        webView.evaluateJavascript("(function(){try{return String(window.__rpOwnMime||'');}catch(e){return '';}})()") { mimeRaw ->
                            write(webView, prayer, unquote(mimeRaw), length)
                        }
                    }
                    state == "none" -> {
                        Log.i(TAG, "own recording for " + prayer + ": the page has none, so this prayer stays silent")
                        removeOwn(webView.context, prayer)
                    }
                    state.startsWith("error") -> Log.w(TAG, "own recording for " + prayer + " failed in the page: " + state)
                    else -> poll(webView, prayer, tries + 1)
                }
            }
        }, POLL_MS)
    }

    private fun write(webView: WebView, prayer: String, mime: String, length: Int) {
        val context = webView.context
        val folder = File(context.filesDir, "adhan").apply { mkdirs() }
        val name = "user_" + prayer + "." + extensionFor(mime)
        val part = File(folder, name + ".part")
        runCatching { if (part.exists()) part.delete() }
        chunk(webView, prayer, 0, length, part, name)
    }

    private fun chunk(webView: WebView, prayer: String, offset: Int, length: Int, part: File, name: String) {
        if (offset >= length) {
            val context = webView.context
            val folder = part.parentFile ?: return
            val final = File(folder, name)
            // Only one recording per prayer: the older extension would otherwise be picked first.
            folder.listFiles()?.forEach { other ->
                if (other.name.startsWith("user_" + prayer + ".") && other.name != name && !other.name.endsWith(".part")) {
                    runCatching { other.delete() }
                }
            }
            val ok = runCatching { part.renameTo(final) }.getOrDefault(false)
            Log.i(
                TAG,
                "own recording for " + prayer + ": " + (if (ok) final.length() else part.length()) +
                    " bytes saved as " + (if (ok) name else part.name) + " (page said " + length + " characters of base64)",
            )
            if (!ok) Log.w(TAG, "own recording for " + prayer + ": could not be put in place")
            return
        }
        val end = minOf(offset + CHUNK, length)
        webView.evaluateJavascript("(function(){try{return window.__rpOwnB64.slice($offset,$end);}catch(e){return '';}})()") { raw ->
            val piece = unquote(raw)
            if (piece.isEmpty()) {
                Log.w(TAG, "own recording for " + prayer + ": the page returned no bytes at " + offset)
                runCatching { part.delete() }
                return@evaluateJavascript
            }
            val bytes = runCatching { Base64.decode(piece, Base64.NO_WRAP) }.getOrNull()
            if (bytes == null || bytes.isEmpty()) {
                Log.w(TAG, "own recording for " + prayer + ": a piece would not decode at " + offset)
                runCatching { part.delete() }
                return@evaluateJavascript
            }
            runCatching { part.appendBytes(bytes) }.onFailure {
                Log.w(TAG, "own recording for " + prayer + ": could not be written: " + it.message)
                return@evaluateJavascript
            }
            chunk(webView, prayer, end, length, part, name)
        }
    }

    /** Drops the app's copy: the page's answer is that there is nothing to play. */
    fun removeOwn(context: Context, prayer: String) {
        val folder = File(context.filesDir, "adhan")
        folder.listFiles()?.forEach { file ->
            if (file.name.startsWith("user_" + prayer + ".")) {
                if (file.delete()) Log.i(TAG, "own recording for " + prayer + " removed: " + file.name)
            }
        }
    }
}
