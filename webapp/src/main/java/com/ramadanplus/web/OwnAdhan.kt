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
    private const val PREFS = "adhan_voice"

    /**
     * One copy at a time, per prayer.
     *
     * The page pushes its schedule every few seconds, so two copies of the same recording can be
     * asked for before the first has finished. They both append to the same file, and the run of
     * 23:27 wrote 4,387,111 bytes for a 2,224,423-byte recording and then put a 61,735-byte piece of
     * it in place. The flag is what makes the second ask a no-op instead.
     */
    private val inFlight = java.util.Collections.synchronizedSet(HashSet<String>())

    private fun done(prayer: String) {
        inFlight.remove(prayer)
    }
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

    /**
     * Keeps the app's copy in step with the page's, and does nothing when they already agree.
     *
     * This runs on every schedule push, which is every few seconds while the page is open, so the
     * cheap question is asked first: what is the page holding, and is it already here? Copying a
     * five-megabyte recording out of the page every five seconds would be a battery bug wearing a
     * feature's clothes.
     */
    fun sync(webView: WebView, prayer: String) {
        if (!inFlight.add(prayer)) {
            Log.i(TAG, "own recording for " + prayer + ": a copy is already running, this ask is skipped")
            return
        }
        val look = "(function(){try{" +
            "window.__rpOwnSize=-1;window.__rpOwnName='';" +
            "var u=(window.RPAdhanFile&&RPAdhanFile.url)?RPAdhanFile.url('" + prayer + "'):'';" +
            "var n=(window.RPAdhanFile&&RPAdhanFile.name)?String(RPAdhanFile.name('" + prayer + "')||''):'';" +
            "if(!u){return 'none';}" +
            "fetch(u).then(function(r){return r.blob();})" +
            ".then(function(b){window.__rpOwnSize=b.size;window.__rpOwnName=n;})" +
            ".catch(function(e){window.__rpOwnSize=-2;});" +
            "return 'asked';}catch(e){return 'err:'+e;}})()"
        webView.evaluateJavascript(look) { raw ->
            val how = unquote(raw)
            if (how == "none") {
                Log.i(TAG, "own recording for " + prayer + ": the page has none, so this prayer stays silent")
                removeOwn(webView.context, prayer)
                done(prayer)
                return@evaluateJavascript
            }
            if (how.startsWith("err")) {
                Log.w(TAG, "own recording for " + prayer + " was not asked for: " + how)
                done(prayer)
                return@evaluateJavascript
            }
            size(webView, prayer, 0)
        }
    }

    private fun size(webView: WebView, prayer: String, tries: Int) {
        if (tries > 12) {
            Log.w(TAG, "own recording for " + prayer + ": the page did not say what it holds")
            done(prayer)
            return
        }
        webView.postDelayed({
            webView.evaluateJavascript("(function(){try{return String(window.__rpOwnSize)+'|'+String(window.__rpOwnName||'');}catch(e){return '-2|';}})()") { raw ->
                val answer = unquote(raw)
                val bytes = answer.substringBefore('|').toLongOrNull() ?: -2L
                val name = answer.substringAfter('|', "")
                if (bytes == -1L) {
                    size(webView, prayer, tries + 1)
                    return@evaluateJavascript
                }
                if (bytes < 0L) {
                    Log.w(TAG, "own recording for " + prayer + ": the page could not read its own file")
                    done(prayer)
                    return@evaluateJavascript
                }
                val here = AdhanVoice.ownFileFor(webView.context, prayer)
                val knownName = knownName(webView.context, prayer)
                if (here != null && here.length() == bytes && knownName == name) {
                    Log.i(TAG, "own recording for " + prayer + " is already on the phone (" + bytes + " bytes)")
                    done(prayer)
                    return@evaluateJavascript
                }
                Log.i(TAG, "own recording for " + prayer + ": copying " + bytes + " bytes out of the page")
                transfer(webView, prayer)
            }
        }, POLL_MS)
    }

    private fun knownName(context: Context, prayer: String): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("own_name_" + prayer, "") ?: ""

    private fun rememberName(context: Context, prayer: String, name: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("own_name_" + prayer, name).apply()
    }

    /** Asks the page for one prayer's recording and copies it into the app's folder. */
    private fun transfer(webView: WebView, prayer: String) {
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
                    done(prayer)
                }
                how.startsWith("err") -> {
                    Log.w(TAG, "own recording for " + prayer + " was not asked for: " + how)
                    done(prayer)
                }
                else -> poll(webView, prayer, 0)
            }
        }
    }

    private fun poll(webView: WebView, prayer: String, tries: Int) {
        if (tries > GIVE_UP_POLLS) {
            Log.w(TAG, "own recording for " + prayer + ": the page did not hand it over in time")
            done(prayer)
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
                            done(prayer)
                            return@evaluateJavascript
                        }
                        webView.evaluateJavascript("(function(){try{return String(window.__rpOwnMime||'');}catch(e){return '';}})()") { mimeRaw ->
                            write(webView, prayer, unquote(mimeRaw), length)
                        }
                    }
                    state == "none" -> {
                        Log.i(TAG, "own recording for " + prayer + ": the page has none, so this prayer stays silent")
                        removeOwn(webView.context, prayer)
                        done(prayer)
                    }
                    state.startsWith("error") -> {
                        Log.w(TAG, "own recording for " + prayer + " failed in the page: " + state)
                        done(prayer)
                    }
                    else -> poll(webView, prayer, tries + 1)
                }
            }
        }, POLL_MS)
    }

    private fun write(webView: WebView, prayer: String, mime: String, length: Int) {
        val context = webView.context
        val folder = File(context.filesDir, "adhan").apply { mkdirs() }
        val name = "user_" + prayer + "." + extensionFor(mime)
        // A part file of its own, so an earlier one that was interrupted can never be mistaken for
        // this copy, and the pieces of two copies can never land in the same file.
        val part = File(folder, name + ".part-" + System.nanoTime())
        folder.listFiles()?.forEach { other ->
            if (other.name.startsWith(name + ".part-")) runCatching { other.delete() }
        }
        chunk(webView, prayer, 0, length, part, name)
    }

    private fun chunk(webView: WebView, prayer: String, offset: Int, length: Int, part: File, name: String) {
        if (offset >= length) {
            // What the base64 should decode to, so a short copy is caught here rather than ringing as
            // a recording that stops in the middle.
            val expected = (length / 4) * 3
            if (part.length() < expected - 2) {
                Log.w(
                    TAG,
                    "own recording for " + prayer + ": " + part.length() + " bytes where " + expected +
                        " were expected, so it is thrown away and this prayer stays silent",
                )
                runCatching { part.delete() }
                done(prayer)
                return
            }
            val context = webView.context
            val folder = part.parentFile ?: return
            val final = File(folder, name)
            // Only one recording per prayer: the older extension would otherwise be picked first.
            folder.listFiles()?.forEach { other ->
                // Not this copy's own part file, and not any other part: the run of 00:02 deleted the
                // file it had just written and then failed to rename it, because a part file of its own
                // matched the pattern it was sweeping.
                val mine = other.name == part.name || other.name.startsWith(name + ".part")
                if (other.name.startsWith("user_" + prayer + ".") && other.name != name && !mine) {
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
            done(prayer)
            webView.evaluateJavascript("(function(){try{return String(window.__rpOwnName||'');}catch(e){return '';}})()") { nameRaw ->
                rememberName(context, prayer, unquote(nameRaw))
            }
            return
        }
        val end = minOf(offset + CHUNK, length)
        webView.evaluateJavascript("(function(){try{return window.__rpOwnB64.slice($offset,$end);}catch(e){return '';}})()") { raw ->
            val piece = unquote(raw)
            if (piece.isEmpty()) {
                Log.w(TAG, "own recording for " + prayer + ": the page returned no bytes at " + offset)
                runCatching { part.delete() }
                done(prayer)
                return@evaluateJavascript
            }
            val bytes = runCatching { Base64.decode(piece, Base64.NO_WRAP) }.getOrNull()
            if (bytes == null || bytes.isEmpty()) {
                Log.w(TAG, "own recording for " + prayer + ": a piece would not decode at " + offset)
                runCatching { part.delete() }
                done(prayer)
                return@evaluateJavascript
            }
            runCatching { part.appendBytes(bytes) }.onFailure {
                Log.w(TAG, "own recording for " + prayer + ": could not be written: " + it.message)
                done(prayer)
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
