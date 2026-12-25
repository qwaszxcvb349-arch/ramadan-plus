package com.ramadanplus.web

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.DownloadManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Environment
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.Gravity
import android.view.KeyEvent
import android.view.ViewGroup
import android.webkit.GeolocationPermissions
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.ValueCallback
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.ProgressBar

/**
 * رمضان بلس, the site in a window of its own.
 *
 * This is a wrapper, not a second app: the page at [START_URL] is the whole product, and everything
 * here exists so that page behaves like an app rather than like a browser tab. That is the back
 * button, the position question the page asks for prayer times, links that belong to other apps,
 * and a screen that says something in Arabic when the phone has no network.
 *
 * What it deliberately does not do, so nobody mistakes it for more: a WebView has no web push, so a
 * notification from the site cannot arrive while the app is closed, and audio stops when the app
 * goes to the background. Both come with the Trusted Web Activity build, which runs the same page
 * inside Chrome. This one is what can be installed tonight.
 */
class MainActivity : Activity() {

    companion object {
        /**
         * The live site. Hyphens in the account subdomain, not dots: `hmoo-al.king` does not
         * resolve, `hmoo-al-king` does. The domain was written with a dot once already.
         */
        const val START_URL = "https://ramadan-plus.hmoo-al-king.workers.dev/"
        private const val LOCATION_REQUEST = 41
        private const val FILE_PICKER_REQUEST = 42
        private const val DOWNLOAD_PERMISSION_REQUEST = 43
        private const val NOTIFICATION_REQUEST = 44
        private const val OFFLINE_PAGE = "file:///android_asset/offline.html"

        /**
         * The copy of the site that travels inside the APK, served as if it were a web address.
         *
         * `assets/` has no origin of its own: a `file://` page cannot register a service worker, and
         * its scripts run with rules no site was written for. Serving the same files under an https
         * origin - the one WebViewAssetLoader uses - gives the copy the ordinary web rules, and the
         * app answers those requests itself from `assets/site/`.
         */
        private const val SITE_HOST = "ramadan-plus.hmoo-al-king.workers.dev"
        private const val LOCAL_SITE_HOST = "appassets.androidplatform.net"
        private const val LOCAL_SITE_PREFIX = "https://" + LOCAL_SITE_HOST + "/site/"
        private const val LOCAL_SITE_URL = LOCAL_SITE_PREFIX + "index.html"

        /**
         * The page's own times, read once, for the log.
         *
         * This used to be a patch: the wrapper wrote the app's numbers into `state.times` every ten
         * seconds because the page only ever computed its own. The page does that itself now
         * (`applyDeviceSchedule` reads `RamadanApp.getSchedule()`), and the two writers fought: the
         * patch looked for `source === 'app'`, the page wrote `'device'`, so the patch never saw its
         * own work and re-rendered the screen every ten seconds for ever. Ahmed's "the screen
         * refreshes itself" was that loop. So the wrapper stopped writing and only reads.
         */
        private const val PAGE_TIMES_READ = "(function(){try{" +
            "var t = window.state && window.state.times; if (!t) return 'no-times';" +
            "var at = t.at || {}; var bad = 0; var n = 0;" +
            "Object.keys(at).forEach(function(k){ n += 1; if (typeof at[k] !== 'number' || !isFinite(at[k])) bad += 1; });" +
            "return JSON.stringify({source: t.source || '', asr: (t.today && t.today.Asr) || ''," +
            " atAsr: at.Asr || null, atCount: n, atBad: bad});" +
            "}catch(e){return 'read-failed:' + (e && e.message)}})()"

        /**
         * The object the page expects, built on top of the string-only JavaScript interface.
         *
         * `app-bridge.js` hands `setSchedule` a plain object and checks the answer is exactly `true`,
         * and it waits for a `ramadanapp-ready` event before it boots. A JavaScript interface method
         * takes strings only, so this shim is what makes the contract fit: it stringifies on the way
         * in, parses on the way out, and dispatches the event.
         */
        /**
         * The page's own name for the app's version. The site reads `CONFIG.version`, which the
         * published page does not have, so "عن التطبيق" was saying 1.0 while the APK was 1.3.5. The
         * wrapper knows the real number and puts it here; the page can read this one instead.
         */
        private const val VERSION_GLOBAL = "RAMADAN_APP_VERSION"

        /** The widget's tap: open the app and bring the prayer times into view. */
        const val EXTRA_OPEN_TIMES = "openTimes"

        /**
         * How many files the page has stored for offline use.
         *
         * The first version of this string was a syntax error, which `evaluateJavascript` reports
         * nothing about: the run said "no cache line at all" and looked like the phone had stored
         * nothing, when the question had never been asked. It lives here so scripts/check-bridge.py
         * can hand it to node before the build ships.
         */
        private const val OFFLINE_CACHE_SCRIPT =
            "(function(){try{if(!window.caches){return;}" +
                "caches.keys().then(function(ks){" +
                "return Promise.all(ks.map(function(k){" +
                "return caches.open(k).then(function(c){return c.keys();})" +
                ".then(function(r){return r.length;}).catch(function(){return 0;});" +
                "})).then(function(counts){" +
                "var n=0;for(var i=0;i<counts.length;i++){n+=counts[i];}" +
                "try{window.RPNative.offlineCache(JSON.stringify({caches:ks,files:n}));}catch(e){}" +
                "});}).catch(function(){});}catch(e){}})()"

        /**
         * One pass over everything the app needs to have ready, run whenever there is a network.
         *
         * Ahmed's rule of 19 Dec: the first online open finishes the phone, and after that the app
         * looks after itself - a missing Quran text, a missing offline pack, an update the site is
         * holding: whenever a network appears, one quiet round checks and fixes. Nothing is shown to
         * the person; the log says what happened.
         */
        private const val REPAIR_SCRIPT =
            "(function(){try{var out=[];" +
                "var m=window.RP_mushafText;" +
                "if(!m){if(!window.__rpMushafAsked){window.__rpMushafAsked=1;" +
                "var sc=document.createElement('script');sc.src='quran-mushaf.js';" +
                "(document.head||document.documentElement).appendChild(sc);out.push('mushaf module');}}" +
                "else{Promise.resolve(m.status()).then(function(st){st=st||{};" +
                "if(!st.ready&&typeof m.download==='function'){m.download();}" +
                "try{window.RPNative.repairStep(JSON.stringify({what:'mushaf text',count:st.count||0,total:st.total||0,ready:!!st.ready}));}catch(e){}" +
                "}).catch(function(){});}" +
                "var d=window.DKOffline;" +
                "if(d&&typeof d.status==='function'){Promise.resolve(d.status()).then(function(st){st=st||{};" +
                "var pages=st.pages||0,total=st.pagesTotal||604;" +
                "if(pages<total&&typeof d.start==='function'){d.start();}" +
                "try{window.RPNative.repairStep(JSON.stringify({what:'offline pack',count:pages,total:total,ready:pages>=total}));}catch(e){}" +
                "}).catch(function(){});}" +
                "return out.join(',')||'checked';}catch(e){return 'failed: '+e;}})()"

        /**
         * The Quran text the page keeps for offline reading, asked for by the app.
         *
         * The bundle is the page's own cache, so the wrapper cannot download it - but it can ask the
         * page to. The site exposes `window.RP_mushafText = {status, download}`; without this call the
         * bundle is only fetched when a person happens to open the Quran screen while online, and a
         * phone that never did has no Quran to read with no network.
         */
        private const val MUSHAF_TEXT_ASK_SCRIPT =
            "(function(){try{" +
                "function report(s){try{window.RPNative.mushafText(JSON.stringify(s||{}));}catch(e){}}" +
                "var m=window.RP_mushafText;" +
                // The module that keeps the text lives in quran-mushaf.js, which the page loads when
                // the Quran screen opens. On the home screen it is not there yet, so the app loads it
                // - the module downloads the text by itself once it runs.
                "if(!m){if(!window.__rpMushafAsked){window.__rpMushafAsked=1;" +
                "var sc=document.createElement('script');sc.src='quran-mushaf.js';" +
                "(document.head||document.documentElement).appendChild(sc);return 'asked-module';}" +
                "return 'waiting-module';}" +
                "Promise.resolve(m.status()).then(function(st){st=st||{};" +
                "if(st.ready){report(st);}else if(typeof m.download==='function'){m.download();report({asked:true});}" +
                "}).catch(function(){});" +
                "return 'ok';}catch(e){return 'failed: '+e;}})()"

        /**
         * The five prayer rows' icons, put right when the page draws them all as one empty circle.
         *
         * The page's own table of prayer icons exists (`PC_ICONS`) and it is used for the times list
         * and for the next-prayer card, but the record button beside each row draws a hardcoded empty
         * circle for every prayer - so the home screen shows the same broken shape five times. Ahmed
         * described exactly that on 24 Dec: one shape only, and it is broken anyway.
         *
         * The fix belongs in the page (one line: draw `PC_ICONS[key]` instead of the circle), and it
         * has been handed over with the exact diff. Until that ships, the wrapper fills the same icon
         * in - and only into the bare circle: a row that already has its own icon, or the check mark
         * of a prayer already recorded, is left untouched, so this switches itself off the day the
         * page is fixed.
         */
        private const val PRAYER_ICON_SCRIPT =
            "(function(){try{" +
                "var P={" +
                "Fajr:'<path d=\"M4 18h16\"/><path d=\"M12 4v4\"/><path d=\"M6 10l2 2\"/><path d=\"M18 10l-2 2\"/><path d=\"M3 18a9 9 0 0 1 18 0\"/>'," +
                "Dhuhr:'<circle cx=\"12\" cy=\"12\" r=\"4\"/><path d=\"M12 2v3M12 19v3M2 12h3M19 12h3M5 5l2 2M17 17l2 2M19 5l-2 2M7 17l-2 2\"/>'," +
                "Asr:'<circle cx=\"12\" cy=\"12\" r=\"4\"/><path d=\"M12 3v2M12 19v2M3 12h2M19 12h2M6 6l1.5 1.5M16.5 16.5L18 18M18 6l-1.5 1.5M7.5 16.5L6 18\"/>'," +
                "Maghrib:'<path d=\"M4 18h16\"/><path d=\"M12 14V6\"/><path d=\"M8 10l4 4 4-4\"/><path d=\"M3 18a9 9 0 0 1 18 0\"/>'," +
                "Isha:'<path d=\"M20 14.5A8 8 0 1 1 10 4a6.5 6.5 0 0 0 10 10.5z\"/>'" +
                "};" +
                "function fix(){var n=0;var bs=document.querySelectorAll('.h2-rec[data-action=\"toggle-prayer\"]');" +
                "for(var i=0;i<bs.length;i++){var b=bs[i];var key=b.getAttribute('data-key');var path=P[key];" +
                "if(!path)continue;var svg=b.querySelector('svg');if(!svg)continue;" +
                // Only the placeholder: a bare circle with no other drawing. The done state's check
                // mark has no circle, and a real icon has paths, so neither is ever overwritten.
                "if(!svg.querySelector('circle')||svg.querySelector('path'))continue;" +
                "svg.innerHTML=path;svg.setAttribute('width','18');svg.setAttribute('height','18');n++;}" +
                "return n;}" +
                "window.__rpPrayerIcons=fix;" +
                "var applied=fix();" +
                "if(!window.__rpIconWatch&&document.body){var pending=0;" +
                "window.__rpIconWatch=new MutationObserver(function(){if(pending)return;pending=1;" +
                "setTimeout(function(){pending=0;fix();},250);});" +
                "window.__rpIconWatch.observe(document.body,{childList:true,subtree:true});}" +
                "try{window.RPNative.notePage(JSON.stringify({prayerIcons:applied}));}catch(e){}" +
                "return 'icons:'+applied;}catch(e){return 'icons failed: '+e;}})()"

        /**
         * Closes an open surah by pressing the page's own back button.
         *
         * The Quran screen holds the mushaf as a view, and the run measured that history.back() left
         * it open: the mode stayed read. The page's button is the path the page itself takes.
         */
        private const val MUSHAF_BACK_SCRIPT =
            "(function(){try{" +
                "if(typeof quranView==='object'&&quranView&&quranView.mode==='read'){" +
                "var b=document.querySelector('#screen-quran [data-action=\"quran-back\"]');" +
                "if(b){b.click();return 'closed mushaf';}" +
                "if(typeof quranView==='object'){quranView.mode='list';if(typeof renderQuranScreen==='function')renderQuranScreen();return 'closed mushaf';}" +
                "}}catch(e){}return 'none';})()"

        /** Asks the page to go back in its own history, and says whether it had anywhere to go. */
        private const val PAGE_BACK_SCRIPT =
            "(function(){try{if(history.length>1){history.back();return 'page';}}catch(e){}return 'none';})()"

        /** Wraps the page's router so every screen change reaches the wrapper's own stack. */
        private const val SCREEN_HOOK_SCRIPT =
            "(function(){try{" +
                "if(window.__rpScreenHook)return 'already';" +
                "if(typeof showScreen!=='function')return 'no router';" +
                "var orig=showScreen;" +
                "window.showScreen=function(n){var r=orig.apply(this,arguments);" +
                "try{window.RPNative.notePage(JSON.stringify({screen:String(n)}));}catch(e){}return r;};" +
                "window.__rpScreenHook=1;" +
                "try{window.RPNative.notePage(JSON.stringify({screen:String(currentScreen)}));}catch(e){}" +
                "return 'hooked';}catch(e){return 'hook failed: '+e;}})()"

        /** The page's own convention table, asked for its two angles. */
        private const val ANGLES_SCRIPT =
            "(function(){try{" +
                "var m = (typeof methodParams === 'function') ? methodParams(window.state && window.state.method) : null;" +
                "if (!m) return 'null';" +
                "return JSON.stringify({fajr: m.fajr, isha: m.isha, id: m.id});" +
                "}catch(e){return 'null'}})()"

        private fun bridgeShim(): String = VERSION_SCRIPT +
        // The shape matters: the object is closed before anything that runs, because a statement in the
        // middle of an object literal is a syntax error, and a syntax error here fails silently - the
        // page simply never sees window.RamadanApp and falls back to behaving like a browser, while the
        // app goes on looking healthy. scripts/check-bridge.py runs node --check over this string for
        // exactly that reason.
        "(function(){" +
        "if (window.RamadanApp && window.RamadanApp.__rpNative) return;" +
        "var n = window.RPNative; if (!n) return;" +
        // A method that takes nothing is called with nothing. Passing an extra undefined to a native
        // method that declares no parameters makes the bridge throw, and the throw was swallowed into
        // null - which is why status(), permissionState(), getWirdReminder(), getDhikrVoice() and
        // remindersJson() all answered empty from the page while the same calls worked when made
        // straight on the native object. The device run of 21 Dec measured exactly that: the page got
        // [] while the native call returned six real rows.
        "function call(name, arg){ try { return arguments.length > 1 ? n[name](arg) : n[name](); } catch (e) { return null; } }" +
        "window.RamadanApp = {" +
        "__rpNative: true," +
        "isApp: true," +
        "handlesAdhan: false," +
        "setSchedule: function(data){ return call('setSchedule', JSON.stringify(data)) === 'true'; }," +
        "status: function(){ try { return JSON.parse(call('status') || '{}'); } catch (e) { return {}; } }," +
        "openPermissions: function(){ call('openPermissions'); }," +
        "testReminder: function(){ call('testReminder'); }," +
        "testAdhan: function(){ call('testAdhan'); }," +
        "voiceAvailable: function(){ return call('voiceAvailable') === 'true'; }," +
        // The wird reminder: the page owns the time and the page count, the app owns the ring.
        "setWirdReminder: function(hhmm, pages){ return call('setWirdReminder', JSON.stringify({hhmm: hhmm, pages: pages})) === 'true'; }," +
        "clearWirdReminder: function(){ return call('clearWirdReminder') === 'true'; }," +
        "getWirdReminder: function(){ try { return JSON.parse(call('getWirdReminder') || 'null'); } catch (e) { return null; } }," +
        // Which recording rings: a file name from the site's own /sounds/.
        "setAdhanVoice: function(name){ return call('setAdhanVoice', String(name || '')) === 'true'; }," +
        "getAdhanVoice: function(){ try { return JSON.parse(call('getAdhanVoice') || 'null'); } catch (e) { return null; } }," +
        // The dhikr read aloud: the page keeps the switch and the words, the app keeps the clock.
        "setDhikrVoice: function(plan){ return call('setDhikrVoice', JSON.stringify(plan || {})) === 'true'; }," +
        "getDhikrVoice: function(){ try { return JSON.parse(call('getDhikrVoice') || 'null'); } catch (e) { return null; } }," +
        "stopDhikrVoice: function(){ return call('stopDhikrVoice') === 'true'; }," +
        "stopSpeaking: function(){ return call('stopSpeaking') === 'true'; }," +
        // The repeating dhikr, and one permission screen at a time.
        "setRepeatingDhikr: function(plan){ return call('setRepeatingDhikr', JSON.stringify(plan || {})) === 'true'; }," +
        "getRepeatingDhikr: function(){ try { return JSON.parse(call('getRepeatingDhikr') || 'null'); } catch (e) { return null; } }," +
        "stopRepeatingDhikr: function(){ return call('stopRepeatingDhikr') === 'true'; }," +
        // The iqama gap and the warning before the adhan: the page owns the numbers, the app owns the
        // rings, and every ring has «إيقاف» on it.
        "setReminders: function(plan){ return call('setReminders', JSON.stringify(plan || {})) === 'true'; }," +
        "getReminders: function(){ try { return JSON.parse(call('getReminders') || 'null'); } catch (e) { return null; } }," +
        // The page's reminders list asks for the app's own armed items by this name. It already
        // exists on the native object, but the page talks to this object and not to that one, so a
        // method missing from this list does not exist as far as the page is concerned - the device
        // run of 21 Dec found the function undefined on the page for exactly that reason.
        // Today's five times as the phone computed them - the numbers the adhan rings on and the
        // numbers on the widget. The page's own `applyDeviceSchedule()` reads this so the screen
        // shows the same minute as the widget; without it the page falls back to its own arithmetic
        // and the two disagree by a minute on Asr (measured 24 Dec: widget 14:45, page 14:44).
        //
        // The prayer names are copied to the top level as well as kept under `clocks`, because the
        // page asks for {Fajr, Sunrise, Dhuhr, Asr, Maghrib, Isha} as HH:MM and the rest of the
        // object - `at`, `dayKey`, `source` - is what the older patch path reads.
        "getSchedule: function(){ try { var s = JSON.parse(call('getSchedule') || '{}');" +
        "  if (s && s.clocks) { for (var k in s.clocks) { if (!(k in s)) s[k] = s.clocks[k]; } }" +
        "  return s || {}; } catch (e) { return {}; } }," +
        "remindersJson: function(){ return call('remindersJson') || '[]'; }," +
        "openPermission: function(kind){ return call('openPermission', String(kind || '')) === 'true'; }," +
        "permissionState: function(){ try { return JSON.parse(call('permissionState') || '{}'); } catch (e) { return {}; } }," +
        "appVersion: function(){ try { return JSON.parse(call('appVersion') || 'null'); } catch (e) { return null; } }," +
        // The voice: one listen, and one spoken reply that resolves when the voice is done.
        "listenOnce: function(){ return call('listenOnce') || ''; }," +
        "speak: function(text){ return new Promise(function(resolve){" +
        "  var id = ++window.RamadanApp.__rpSpeakSeq; window.RamadanApp.__rpSpeakWaiters[id] = resolve;" +
        "  var ok = call('speak', JSON.stringify({id: id, text: String(text || '')}));" +
        "  if (ok !== 'true') { delete window.RamadanApp.__rpSpeakWaiters[id]; resolve(false); }" +
        "}); }," +
        "__rpSpeakSeq: 0," +
        "__rpSpeakWaiters: {}" +
        "};" +
        // From here on, statements: the mirrors, the first paint, the event, the reload guard.
        "(function(){ try {" +
        "  var raw = window.localStorage && window.localStorage.getItem('rp-dhikr-voice');" +
        "  if (raw === null) return;" +
        "  var plan = (window.RamadanApp.getDhikrVoice && window.RamadanApp.getDhikrVoice()) || {};" +
        "  plan.enabled = (raw === '1');" +
        "  call('setDhikrVoice', JSON.stringify(plan));" +
        "} catch (e) {} })();" +
        "(function(){ try {" +
        "  var raw = window.localStorage && window.localStorage.getItem('rp-repeat-dhikr');" +
        "  if (raw === null) return;" +
        "  var plan = {}; try { plan = JSON.parse(raw) || {}; } catch (e) { plan = {}; }" +
        "  plan.enabled = !!plan.enabled;" +
        "  call('setRepeatingDhikr', JSON.stringify(plan));" +
        "} catch (e) {} })();" +
        "try { window.addEventListener('storage', function(e){" +
        "  if (!e || e.key !== 'rp-dhikr-voice') return;" +
        "  var plan = (window.RamadanApp.getDhikrVoice && window.RamadanApp.getDhikrVoice()) || {};" +
        "  plan.enabled = (e.newValue === '1');" +
        "  call('setDhikrVoice', JSON.stringify(plan));" +
        "}); } catch (e) {}" +
        // The first painted frame, logged once, so the location question's timing can be read.
        "(function(){ try { requestAnimationFrame(function(){ setTimeout(function(){ try { call('firstPaint', '1'); } catch (e) {} }, 0); }); } catch (e) {} })();" +
        "window.__ramadanSpeakDone = function(id){" +
        "  var resolve = window.RamadanApp.__rpSpeakWaiters[id];" +
        "  if (resolve) { delete window.RamadanApp.__rpSpeakWaiters[id]; resolve(true); }" +
        "};" +
        "try { window.dispatchEvent(new Event('ramadanapp-ready')); } catch (e) {}" +
        "try { document.dispatchEvent(new Event('ramadanapp-ready')); } catch (e) {}" +
        // A service-worker update makes the page reload itself, which in a wrapper means the person
        // loses what they were typing. The reload is delayed, not cancelled: it waits until no field
        // has focus and the app is on screen, then goes through.
        "(function(){" +
        "  try {" +
        "    var real = window.location.reload;" +
        "    var pending = false;" +
        "    window.__rpReloadPending = function(){ return pending; };" +
        "    function busy(){ var el = document.activeElement; return !!(el && (el.tagName === 'INPUT' || el.tagName === 'TEXTAREA' || el.isContentEditable)); }" +
        "    Object.defineProperty(window.location, 'reload', { configurable: true, value: function(){" +
        "      if (busy() || document.visibilityState !== 'visible') { pending = true; return; }" +
        "      return real.apply(window.location, arguments);" +
        "    }});" +
        "    document.addEventListener('focusout', function(){ if (!pending) return; setTimeout(function(){ if (busy()) return; pending = false; try { real.apply(window.location, []); } catch (e) {} }, 900); }, true);" +
        "    document.addEventListener('visibilitychange', function(){ if (!pending || document.visibilityState !== 'visible' || busy()) return; pending = false; try { real.apply(window.location, []); } catch (e) {} });" +
        "  } catch (e) {}" +
        "})();" +
        "})();"

        /** The version line, injected before anything else so the page can read it on first paint. */
        private val VERSION_SCRIPT: String
            get() = "window." + VERSION_GLOBAL + "=" +
                org.json.JSONObject.quote(BuildConfig.VERSION_NAME) + ";" +
                "window." + VERSION_GLOBAL + "_CODE=" + BuildConfig.VERSION_CODE + ";" +
                "try { window.dispatchEvent(new Event('ramadanapp-version')); } catch (e) {}"
    }

    private lateinit var webView: WebView
    private lateinit var progress: ProgressBar

    /**
     * The file the page is waiting for, from a file input.
     *
     * The site's backup is a file the person downloads and later restores from. Without this, the
     * restore button opens the system picker and nothing happens - a control that does nothing is
     * the one thing this build is not allowed to ship.
     */
    private var filePathCallback: ValueCallback<Array<Uri>>? = null

    /** A download waiting on the storage permission on Android 9 and older. */
    private var pendingDownload: Triple<String, String?, String>? = null

    /**
     * Whether the offline copy is intact, asked of the page after every load.
     *
     * The wrapper used to delete the worker and its caches on every new APK, which left the phone
     * with nothing to open offline until the page had stored itself again. That is gone; this is how
     * the log says whether there is an offline copy, instead of assuming there is one.
     */
    private fun reportOfflineCache(view: WebView) {
        view.evaluateJavascript(OFFLINE_CACHE_SCRIPT, null)
    }

    /** The widget's tap: scroll the prayer times into view once the page has drawn. */
    private var openTimesOnLoad = false

    /** The page asked for the position before Android had been asked for the permission. */
    /**
     * TEST ONLY, from `--ez fakeGeo true`: hand the page a position from Alexandria.
     *
     * The emulator image the device runs use has no fix at all - `dumpsys location` answers
     * `last location=null` with every provider, and a test provider cannot be added on it - so the
     * phone under the WebView has nothing to give. This does not stand in for that: it replaces the
     * page's own geolocation call so the page's half can be checked on its own (does a coordinate
     * become the right city and the right timetable?). The permission half is read from the log of a
     * normal open, where the page's request reaches Android and the person's answer travels back.
     * Never on unless the flag is passed, and it says so in the log every time it installs.
     */
    private var testFakeGeo: Boolean = false

    private var pendingGeolocation: GeolocationPermissions.Callback? = null

    /** Every screen the page has shown, newest last: back walks this, because the WebView cannot. */
    private val screenStack = java.util.ArrayDeque<String>()
    private var pendingGeolocationOrigin: String? = null

    /**
     * One automatic retry of the very first load.
     *
     * The emulator run of 17 December showed the offline screen while Android was still installing
     * its WebView provider (`cr_AWNetworkFetcherTask` downloading the WebView APK at the same
     * second), so the first navigation failed for a reason that was gone a moment later. A phone
     * that has just been set up can do the same thing. One retry costs nothing and keeps a
     * transient failure from becoming the screen a person sees.
     */
    private var retriedFirstLoad = false

    /**
     * Whether the site itself has ever finished loading in this launch.
     *
     * It is the watchdog's question, not the page's: on 19 Dec the app sat on Chromium's own
     * "Webpage not available" screen with the phone offline and never called the error callback, so
     * a page that depends on that callback to show its Arabic message cannot be trusted to appear.
     */
    private var pageLoadedOnce = false

    /** The build of the site that came inside this APK, or null when there is no copy in it. */
    private val localSiteBuild: String? by lazy {
        runCatching { assets.open("site/BUILD").bufferedReader().use { it.readLine().trim() } }
            .getOrNull()?.takeIf { it.isNotBlank() }
    }

    /** Runs one repair round three seconds after a network appears, and every six hours after that. */
    private val repairHandler = android.os.Handler(android.os.Looper.getMainLooper())

    /** True while a round is running, so two networks appearing at once do not start two rounds. */
    private var repairRunning = false

    /** How many things this round put right, for the one line it ends with. */
    private var repairFixed = 0

    /** How many things the round found missing and asked the page for. */
    private var repairMissing = 0

    /** The things the page has not reported on yet in this round, by the name it uses. */
    private val repairAwait = mutableSetOf<String>()

    /** When the last round started, so two network events a second apart cannot queue two rounds. */
    private var repairLastAt = 0L

    /** Whether the copy inside the APK has already been shown in this launch. */
    private var localSiteShown = false

    /** How many times the Quran bundle has been asked about in this launch. */
    private var mushafTextPolls = 0

    /** Whether any load of the site was started, which is what the watchdog's log line reports. */
    private var pageStartedSeen = false

    /** The last text the times card showed, so a log line means the card changed. */
    private var lastCardText: String? = null

    /** The last schedule the page sent, which carries the on/off choices for the adhan. */
    private var adhanSchedule: org.json.JSONObject? = null

    /** The last thing that went wrong with the adhan, for the page's diagnostics line. */
    private var adhanLastWarning: String? = null

    private val timesPoll = android.os.Handler(android.os.Looper.getMainLooper())



    /**
     * The one permission the app can ask for without a screen of its own: notifications, on the first
     * launch. The other three are system settings screens, and the page opens them from the card that
     * explains them, in the order a person can follow.
     */
    private fun askForNotificationsOnce() {
        val prefs = getSharedPreferences("wrapper", MODE_PRIVATE)
        if (prefs.getBoolean("askedNotifications", false)) return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        prefs.edit().putBoolean("askedNotifications", true).apply()
        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), NOTIFICATION_REQUEST)
            Log.i("RamadanPlusApp", "permissions: asked for notifications on the first launch")
        }
    }

    /** What the phone actually allows right now, for the page to say plainly what is missing. */
    fun permissionStateJson(): String {
        val notifications = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        val exact = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            true
        } else {
            getSystemService(android.app.AlarmManager::class.java)?.canScheduleExactAlarms() ?: false
        }
        val battery = runCatching {
            val power = getSystemService(android.os.PowerManager::class.java)
            power?.isIgnoringBatteryOptimizations(packageName) ?: false
        }.getOrDefault(false)
        return org.json.JSONObject()
            .put("notifications", notifications)
            .put("exactAlarm", exact)
            .put("battery", battery)
            .put("sound", true)
            .toString()
    }

    override fun onResume() {
        super.onResume()
        // Reading is for the moment the reminder arrives; the person opening the app ends it.
        if (DhikrVoice.enabled(this)) DhikrVoice.stop(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        // This activity is singleTask, so every later `am start` arrives here rather than at
        // onCreate - the shell hooks have to be read on both paths or they silently do nothing.
        withoutShellHooks(intent)
        if (intent.getBooleanExtra("widgetPreview", false)) {
            startActivity(Intent(this, WidgetPreviewActivity::class.java).putExtra("widgetTheme", intent.getStringExtra("widgetTheme")))
            return
        }
        runTheShellJs(intent)
        intent.getStringExtra("seedPlaceAt")?.takeIf { it.isNotBlank() }?.let { placeAt ->
            val parts = placeAt.split(",")
            val latitude = parts.getOrNull(0)?.trim()?.toDoubleOrNull()
            val longitude = parts.getOrNull(1)?.trim()?.toDoubleOrNull()
            if (latitude != null && longitude != null) {
                AdhanEngine.savePlace(
                    this,
                    AdhanEngine.Place(
                        latitude = latitude,
                        longitude = longitude,
                        fajrAngle = 19.5,
                        ishaAngle = 17.5,
                        hanafi = false,
                        adhanOn = true,
                        prayers = AdhanScheduler.PRAYERS.toSet(),
                        cityName = parts.getOrNull(2)?.trim() ?: "مكان الاختبار",
                        timeZoneId = parts.getOrNull(3)?.trim() ?: java.util.TimeZone.getDefault().id,
                    ),
                )
                Log.i("RamadanPlusAdhan", "hook: place at " + latitude + "," + longitude + " saved")
            }
        }
        if (intent.getBooleanExtra("rearmNow", false)) {
            Log.i("RamadanPlusAdhan", "hook: re-armed " + AdhanEngine.rearm(this) + " alarms")
        }
        if (intent.getBooleanExtra("dumpTimes", false)) {
            val day = AdhanEngine.widgetToday(this)
            Log.i(
                "RamadanPlusAdhan",
                "times: " + (day?.prayers?.joinToString(" ") { it.name + "@" + it.at } ?: "no city chosen"),
            )
        }
        intent.getStringExtra("openPermission")?.takeIf { it.isNotBlank() }?.let { kind ->
            Log.i("RamadanPlusApp", "hook: permission " + kind + " opened=" + openOnePermission(kind))
        }
        val repeatIn = intent.getIntExtra("repeatInSeconds", 0)
        if (repeatIn > 0) {
            val words = intent.getStringExtra("repeatText") ?: "صلي على محمد"
            val placed = DhikrVoice.scheduleRepeatIn(this, repeatIn, words)
            Log.i("RamadanPlusDhikr", "hook: test repeat in " + repeatIn + "s placed=" + placed)
        }
        val dhikrIn = intent.getIntExtra("dhikrInSeconds", 0)
        if (dhikrIn > 0) {
            val words = intent.getStringExtra("dhikrText") ?: "سبحان الله وبحمده"
            val placed = DhikrVoice.scheduleIn(this, dhikrIn, words)
            Log.i("RamadanPlusDhikr", "hook: test read in " + dhikrIn + "s placed=" + placed)
        }
        //   --ez updateNow true   asks the page's service worker to check for a new build
        //   --ez reloadPage true  reloads the page the way the page's own update banner does
        if (intent.getBooleanExtra("updateNow", false)) {
            askServiceWorkerToUpdate()
        }
        if (intent.getBooleanExtra("reloadPage", false)) {
            webView.reload()
            Log.i("RamadanPlusApp", "hook: the page was reloaded")
        }
        //   --es remindersJson {"iqama":{...},"soonOn":true}   the settings screen's numbers
        //   --ei iqamaInSeconds 25 --es prayer Maghrib       one iqama, a few seconds out
        //   --ei soonInSeconds 25 --es prayer Maghrib        one warning, a few seconds out
        intent.getStringExtra("remindersJson")?.takeIf { it.isNotBlank() }?.let { payload ->
            val saved = Reminders.set(this, payload)
            Log.i("RamadanPlusReminders", "hook: reminders saved=" + saved + " now=" + Reminders.json(this))
        }
        val hookPrayer = intent.getStringExtra("prayer")?.takeIf { it.isNotBlank() } ?: "Maghrib"
        val iqamaIn = intent.getIntExtra("iqamaInSeconds", 0)
        if (iqamaIn > 0) {
            val placed = Reminders.scheduleIqamaIn(this, iqamaIn, hookPrayer)
            Log.i("RamadanPlusReminders", "hook: test iqama in " + iqamaIn + "s for " + hookPrayer + " placed=" + placed)
        }
        val soonIn = intent.getIntExtra("soonInSeconds", 0)
        if (soonIn > 0) {
            val placed = Reminders.scheduleSoonIn(this, soonIn, hookPrayer)
            Log.i("RamadanPlusReminders", "hook: test warning in " + soonIn + "s for " + hookPrayer + " placed=" + placed)
        }
        runTheShellJs(intent)
        if (intent.getBooleanExtra("clearPlace", false)) AdhanEngine.forgetPlace(this)
        if (intent.getBooleanExtra("seedPlace", false)) seedCairo()
        intent.getStringExtra("adhanVoice")?.takeIf { it.isNotBlank() }?.let { name ->
            Thread {
                val kept = AdhanVoice.set(this, name)
                Log.i("RamadanPlusAdhan", "hook: adhan voice " + name + " kept=" + kept + " channel=" + AdhanVoice.channelId(this))
            }.start()
        }
        intent.getStringExtra("speakText")?.takeIf { it.isNotBlank() }?.let { say ->
            val started = Speech.speak(this, say) { id ->
                Log.i("RamadanPlusSpeech", "hook: voice finished id=" + id)
                speechFinished(id)
            }
            Log.i("RamadanPlusSpeech", "hook: speak started=" + started + " available=" + Speech.available(this))
        }
    }

    /** The same Cairo place the adhan test seeds, for the widget's filled state. */
    private fun seedCairo() {
        AdhanEngine.savePlace(
            this,
            AdhanEngine.Place(
                latitude = 30.0444,
                longitude = 31.2357,
                fajrAngle = 19.5,
                ishaAngle = 17.5,
                hanafi = false,
                adhanOn = true,
                prayers = AdhanScheduler.PRAYERS.toSet(),
                cityName = "القاهرة",
                timeZoneId = "Africa/Cairo",
            ),
        )
        Log.i("RamadanPlusApp", "hook: a Cairo place was seeded for the widget")
    }

    @SuppressLint("SetJavaScriptEnabled")
    /**
     * The shell hooks, and only in a debug build.
     *
     * This activity is exported because it is the app's launcher, and it read extras that exist for
     * the emulator: run JavaScript in the page, plant a place, fire an adhan in N seconds, open the
     * chat. Any app on the phone could send those to a launcher activity, and `runJs` in the page is
     * the whole app. A release build now drops them before anything reads the intent; a debug build
     * keeps them, which is the build every device run installs.
     */
    private val shellHooks = BuildConfig.DEBUG

    private val shellOnlyExtras = arrayOf(
        "runJs", "runJsB64", "fakeGeo", "testChannels", "seedPlaceAt", "seedPlace", "clearPlace",
        "widgetPreview", "chatWith", "sayB64", "adhanInSeconds", "dumpTimes", "rearmNow",
        "adhanVoice", "speakText", "dhikrInSeconds", "repeatInSeconds", "wirdInSeconds",
        "iqamaInSeconds", "soonInSeconds", "remindersJson", "openPermission", "askExactAlarm",
        "updateNow", "reloadPage",
    )

    /** Removes the emulator's extras from a release build's intent, and says so once. */
    private fun withoutShellHooks(intent: Intent?): Intent? {
        if (shellHooks || intent == null) return intent
        var stripped = 0
        for (key in shellOnlyExtras) {
            if (intent.hasExtra(key)) {
                intent.removeExtra(key)
                stripped++
            }
        }
        if (stripped > 0) {
            Log.i("RamadanPlusApp", "release build: ignored " + stripped + " shell-only extras")
        }
        return intent
    }

    /**
     * The published app carries one signing certificate, and this is its SHA-256.
     *
     * The APK is the whole app: the page, the adhan and the person's choices live inside it. A build
     * signed with another key is not this app wearing a different hat, it is a different app with the
     * same name - and it can be installed over this one only after this one is removed. So the check
     * at startup is cheap and it refuses to run the page rather than trusting the package name.
     */
    private val releaseCertificate = "677c9814b990cb51641c3bb28c6bb5ee2a6dbddbbd566a6e2d0600943b518dfd"

    private fun signedByTheReleaseKey(): Boolean {
        // The emulator installs a debug build on purpose, and it is signed with the debug key.
        if (BuildConfig.DEBUG) return true
        return try {
            val info = packageManager.getPackageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            val signer = info.signingInfo?.apkContentsSigners?.firstOrNull() ?: return false
            val digest = java.security.MessageDigest.getInstance("SHA-256").digest(signer.toByteArray())
            digest.joinToString("") { "%02x".format(it) } == releaseCertificate
        } catch (failure: Exception) {
            Log.w("RamadanPlusApp", "the signing certificate could not be read: " + failure.message)
            false
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        withoutShellHooks(intent)
        if (!signedByTheReleaseKey()) {
            // Not this app. Say so on a plain screen and load nothing: no page, no page storage, no
            // bridge, and no alarm can be set by whatever this build is.
            Log.w("RamadanPlusApp", "refusing to run: the signing certificate is not the published one")
            setContentView(
                android.widget.TextView(this).apply {
                    text = "النسخة دي مش موقعة بالمفتاح الرسمي لرمضان بلس، فمش هتشتغل."
                    textSize = 18f
                    gravity = Gravity.CENTER
                    setPadding(48, 96, 48, 48)
                },
            )
            return
        }

        // Read before the page is built, because a cold start never reaches `runTheShellJs`: that one
        // is called from onNewIntent, so a first `am start --ez ...` was ignored. The device run of
        // 21 Dec proved it - the flag was in the APK, `am start` carried it, and the page still asked
        // Android for the position because the wrapper had already decided it had no fake to install.
        testFakeGeo = intent?.getBooleanExtra("fakeGeo", false) == true
        if (testFakeGeo) Log.i("RamadanPlusApp", "geolocation: TEST ONLY, a fake position from Alexandria is on")

        val root = FrameLayout(this)
        askForNotificationsOnce()
        // Every open: a channel created by an older build keeps its old sound for ever, and that is
        // how a phone ends up ringing silently while the app believes it posted a sound.
        Channels.repairAll(this)
        // The morning and evening recordings, fetched once while the phone is online so the session
        // itself runs with no network. Off the main thread, and a failure only means a later try.
        DhikrPrefetch.startIfDue(this)
        webView = WebView(this)
        // A new APK does NOT mean the offline copy is thrown away. It used to: the wrapper cleared the
        // HTTP cache and, on the page's first finish, unregistered the service worker and deleted
        // every cache - so for as long as it took the page to store itself again, the phone had no
        // app to open with no network. The device run of 19 Dec caught exactly that: the network was
        // cut while `caches` was `[]`. The page's worker has `skipWaiting` and `clients.claim` and the
        // site carries its own build number, so it can replace itself; the wrapper stays out of it.
        val seen = getSharedPreferences("wrapper", MODE_PRIVATE)
        if (seen.getInt("buildCode", -1) != BuildConfig.VERSION_CODE) {
            seen.edit().putInt("buildCode", BuildConfig.VERSION_CODE).apply()
            Log.i("RamadanPlusApp", "offline: keeping the worker and its caches across the update to build " + BuildConfig.VERSION_CODE)
        }
        root.addView(
            webView,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            ),
        )

        progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            visibility = ProgressBar.GONE
        }
        root.addView(
            progress,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (4 * resources.displayMetrics.density).toInt(),
                Gravity.TOP,
            ),
        )
        setContentView(root)

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            // The page plays the adhan and the Quran recitations. A gesture requirement would stop
            // the first ayah until the person taps the screen, which is not how the site behaves in
            // a browser.
            mediaPlaybackRequiresUserGesture = false
            useWideViewPort = true
            loadWithOverviewMode = true
            cacheMode = android.webkit.WebSettings.LOAD_DEFAULT
            // The page asks for the position once, on the first open, to confirm the city. Without
            // this the request never reaches the chrome client at all.
            setGeolocationEnabled(true)
            // One marker in the user agent, so the page can tell it is inside the app if it ever
            // needs to. Nothing else about the agent is changed: a site that sniffs for Chrome
            // should still see Chrome.
            userAgentString = userAgentString + " RamadanPlusApp/1.0"
        }

        webView.addJavascriptInterface(AdhanBridge(this), "RPNative")

        // A backup download is a real file the person keeps. Handing it to Android's download
        // manager is what makes «نزّل نسخة احتياطية» mean something inside the app.
        webView.setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
            // Only https, and only from the app's own site: the page can be talked into asking for a
            // download by anything it renders, and a download manager takes a URL and a file name
            // from whoever asked. A link to anywhere else is refused and logged.
            if (!allowedDownload(url)) {
                Log.w("RamadanPlusApp", "download refused: " + url)
                return@setDownloadListener
            }
            val name = android.webkit.URLUtil.guessFileName(url, contentDisposition, mimeType)
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
                checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                // The public Downloads folder needs the permission before Android 10. Asked here
                // rather than at launch, because a permission asked for before the person has done
                // anything is a permission they refuse.
                pendingDownload = Triple(url, userAgent, name)
                requestPermissions(
                    arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE),
                    DOWNLOAD_PERMISSION_REQUEST,
                )
                return@setDownloadListener
            }
            enqueueDownload(url, userAgent, name)
        }

        webView.webViewClient = object : WebViewClient() {
            /**
             * One line in logcat when a page finishes, with the title the page itself reports.
             *
             * The check that runs on the emulator cannot ask the WebView anything, and reading the
             * screen through uiautomator does not work on this page: it keeps a countdown running,
             * so the accessibility service never sees an idle window and the dump comes back empty.
             * A log line the app writes itself is a positive signal that the page loaded, rather
             * than a guess from the absence of an error.
             */
            override fun onPageFinished(view: WebView, url: String) {
                if (url.startsWith("http")) pageLoadedOnce = true
                // Which of the page's own modules actually arrived inside the wrapper: a page whose
                // scripts failed to load looks alive and every screen it opens is empty.
                view.evaluateJavascript(
                    "(function(){try{var names=performance.getEntriesByType('resource').map(function(e){return e.name;});" +
                        "var want=['khatma.js','adhan-voice.js','assistant-voice.js','wird-reminder.js'];" +
                        "var got=want.filter(function(w){return names.some(function(n){return n.indexOf(w)>=0;});});" +
                        "return got.length+'/'+want.length+':'+got.join(',');}catch(e){return 'unknown';}})()",
                ) { value -> Log.i("RamadanPlusApp", "page modules=" + value.replace("\"", "")) }
                // The page prints its build next to «بناء»; innerText misses it when the node is
                // hidden or split, so the whole document is searched.
                view.evaluateJavascript(
                    "(function(){try{if(window.caches){caches.keys().then(function(ks){" +
                        "try{window.RPNative.notePage(JSON.stringify({caches:ks}));}catch(e){}" +
                        "});}return 'asked';}catch(e){return '';}})()",
                    null,
                )
                // Only the site's own origin has the worker's caches; the app's offline page is a
                // file:// document with its own empty storage, and counting there says nothing.
                if (url.startsWith("http")) reportOfflineCache(view)
                if (url.startsWith("http")) injectPlayerSkin(view)
                if (url.startsWith("http")) {
                    view.evaluateJavascript(PRAYER_ICON_SCRIPT) { value ->
                        Log.i("RamadanPlusApp", "prayer icons=" + (value ?: "").replace("\"", ""))
                    }
                    // The router hook goes in after the page's own scripts have defined showScreen, and
                    // it reports the screen the app opens on as well as every change after it.
                    view.evaluateJavascript(SCREEN_HOOK_SCRIPT) { value ->
                        Log.i("RamadanPlusApp", "screen hook=" + (value ?: "").replace("\"", ""))
                    }
                }
                view.evaluateJavascript(
                    "(function(){try{var h=document.documentElement.innerHTML;" +
                        "var m=h.match(/بناء[^0-9]{0,60}([0-9]{6,})/);" +
                        "if(m) return m[1];" +
                        "var c=window.CONFIG&&(window.CONFIG.build||window.CONFIG.BUILD);" +
                        "return c?String(c):'';}catch(e){return '';}})()",
                ) { value ->
                    Log.i("RamadanPlusApp", "page build=" + value.replace("\"", ""))
                }
                if (openTimesOnLoad) {
                    // The times live on the home screen; the card is what the widget is showing.
                    view.evaluateJavascript(
                        "try{var el=document.getElementById('times-summary-card')||" +
                            "document.getElementById('times-settings-card');" +
                            "if(el){el.scrollIntoView({block:'center'});}}" +
                            "catch(e){}",
                        null,
                    )
                }
                view.evaluateJavascript("document.title") { title ->
                    Log.i("RamadanPlusApp", "page-finished url=" + url + " title=" + title)
                if (url.startsWith("http")) Log.i("RamadanPlusApp", "load: finished " + url)
                // Every finished load of the site is a chance to make sure the Quran text is on the
                // phone: one online open is all a person should need.
                if (url.startsWith("http")) askForTheMushafText()
                // And a repair round, because a phone that is already online when the app opens never
                // fires the network callback: the first launch of 19 Dec asked for the Quran text and
                // left the 604-page pack at zero, and the site answered the reader with "دى مش نسخة
                // المصحف" while the text on the screen was perfectly readable. One round per open,
                // and it does nothing when nothing is missing.
                if (url.startsWith("http") && hasNetwork()) scheduleRepair("the app opened with a network")
                // The alarm question waits for the first-run to be over: it is asked once the page says
                // `rp-onboarded` is set, never over the name step, and once per install.
                if (url.startsWith("http")) askForExactAlarmsWhenTheFirstRunIsOver()
                }
                // A reload has thrown away the shim with the old document, so it goes back in before
                // the page can conclude it is running in a browser.
                if (url.startsWith("http")) view.evaluateJavascript(bridgeShim(), null)
            }

            /**
             * The bridge is injected before the page's own scripts run, because `app-bridge.js`
             * boots the moment it sees `window.RamadanApp` and asks it for the schedule. Injecting
             * on load-finished would be a page that has already decided it is in a browser.
             */
            /**
             * شاشة «صوت فقط»: ملف واحد في assets، بيتحقن بعد ما الصفحة تخلص.
             *
             * الشكل نفسه بيلبس <audio id="surah-audio"> بتاع الموقع ويقوده — مفيش صوت تاني
             * ومفيش نسخة موازية من قائمة السور. لو الملف مش موجود أو وقع، الصفحة تكمل عادي
             * وبنكتب السطر ده في اللوج، عشان «الشكل مش ظاهر» يبان في اللوج مش يتخمّن.
             */
            private fun injectPlayerSkin(view: WebView) {
                val js = try {
                    assets.open("player-skin.js").bufferedReader().use { it.readText() }
                } catch (e: Exception) {
                    Log.w("RamadanPlusApp", "player skin missing: " + e.message)
                    return
                }
                view.evaluateJavascript(js) { value ->
                    Log.i("RamadanPlusApp", "player skin=" + (value ?: "").replace("\"", ""))
                }
            }

            override fun onPageStarted(view: WebView, url: String, favicon: android.graphics.Bitmap?) {
                super.onPageStarted(view, url, favicon)
                Log.i("RamadanPlusApp", "page started url=" + url)
                if (url.startsWith("http")) pageStartedSeen = true
                if (url.startsWith("http")) view.evaluateJavascript(bridgeShim(), null)
                if (url.startsWith("http") && testFakeGeo) view.evaluateJavascript(fakeGeoShim(), null)
            }

            /**
             * Answers the copy's own requests from `assets/site/`.
             *
             * Every file the site's precache list names is in there, so a page opened from the copy
             * finds its scripts, styles, font and text without a single network call.
             */
            override fun shouldInterceptRequest(
                view: WebView,
                request: WebResourceRequest,
            ): WebResourceResponse? {
                val url = request.url?.toString() ?: return null
                val path = when {
                    url.startsWith(LOCAL_SITE_PREFIX) -> url.removePrefix(LOCAL_SITE_PREFIX)
                    // The site's own address, answered from the copy while there is no network. The
                    // address is the point: a cache belongs to an origin, so serving the copy from
                    // appassets.androidplatform.net put the phone in a second, empty storage while
                    // 604 mushaf pages sat in the first one. The run of 19 Dec measured exactly that
                    // - online: origin ...workers.dev, 604 pages, shell 85, sounds 33; offline after a
                    // restart: origin appassets, rp-mushaf-pages-v1 with 0 entries, match=MISS - and
                    // the reading screen told the person the page was not stored on the phone.
                    url.startsWith("https://" + SITE_HOST) && !hasNetwork() ->
                        url.removePrefix("https://" + SITE_HOST)
                    else -> return null
                }.substringBefore('?').substringBefore('#').trimStart('/').ifBlank { "index.html" }
                return runCatching {
                    WebResourceResponse(
                        mimeOf(path),
                        null,
                        200,
                        "OK",
                        mapOf("Cache-Control" to "no-store"),
                        assets.open("site/" + path),
                    )
                }.getOrNull()
            }

            override fun shouldOverrideUrlLoading(
                view: WebView,
                request: WebResourceRequest,
            ): Boolean {
                val url = request.url
                // The copy inside the APK is part of the app, not something to hand to a browser.
                if (url.host == LOCAL_SITE_HOST) return false
                // The app's own offline page talks back through this scheme: «جرّب تاني» asks for the
                // site again, and «افتح الإعدادات» opens the phone's network settings. Both are the
                // person's own two ways out of "no network", and neither leaves the app by accident.
                if (url.scheme == "ramadanplus") {
                    when (url.host) {
                        "retry" -> {
                            if (!hasNetwork() && localSiteBuild != null) {
                                // «جرّب تاني» with the phone still offline: the site's address again,
                                // which the copy answers - the whole app rather than a sentence, and
                                // under the origin that already holds the stored pages.
                                Log.i("RamadanPlusApp", "load: no network, asking the site's address again")
                                view.loadUrl(START_URL)
                            } else {
                                Log.i("RamadanPlusApp", "load: attempting " + START_URL + " again from the app's own page")
                                view.loadUrl(START_URL)
                            }
                        }
                        "settings" -> {
                            val opened = runCatching {
                                startActivity(Intent(android.provider.Settings.ACTION_WIRELESS_SETTINGS))
                            }.isSuccess || runCatching {
                                startActivity(Intent(android.provider.Settings.ACTION_SETTINGS))
                            }.isSuccess
                            Log.i("RamadanPlusApp", "offline page: network settings opened=" + opened)
                        }
                    }
                    return true
                }
                // The site's own pages stay inside the app. Anything else belongs to the app that
                // owns it: a WhatsApp link, a mail address, a recitation host.
                if (url.host == Uri.parse(START_URL).host) return false
                return openOutside(url)
            }

            override fun onReceivedError(
                view: WebView,
                request: WebResourceRequest,
                error: android.webkit.WebResourceError,
            ) {
                // Only the page itself. A failed image is not a failed page, and replacing the
                // screen because one ayah audio file did not load would be worse than the silence.
                if (!request.isForMainFrame) return
                // The code and the description are logged because "the app showed Chrome's error page
                // instead of its own" is a claim about a path, and the path has to be visible: the
                // device run of 19 Dec showed the browser's page and the log said nothing at all.
                Log.w(
                    "RamadanPlusApp",
                    "page error: " + error.errorCode + " " + error.description +
                        " for " + request.url + " (main frame)",
                )
                if (!retriedFirstLoad) {
                    retriedFirstLoad = true
                    Log.i("RamadanPlusApp", "page error: trying the address once more")
                    view.postDelayed({ view.loadUrl(START_URL) }, 1500)
                    return
                }
                Log.i("RamadanPlusApp", "page error: showing the app's own offline page")
                view.loadUrl(OFFLINE_PAGE)
            }

            @Deprecated("the WebResourceRequest overload above is the one Android 6 and later calls")
            override fun onReceivedError(
                view: WebView,
                errorCode: Int,
                description: String?,
                failingUrl: String?,
            ) {
                Log.w(
                    "RamadanPlusApp",
                    "page error (old callback): " + errorCode + " " + description + " for " + failingUrl,
                )
            }

            override fun onReceivedHttpError(
                view: WebView,
                request: WebResourceRequest,
                errorResponse: WebResourceResponse,
            ) {
                // A 5xx on the document is the server being down, which reads to a person exactly
                // like no network. A 4xx is a real answer and is left alone.
                if (!request.isForMainFrame) return
                if (errorResponse.statusCode >= 500) {
                    if (!retriedFirstLoad) {
                        retriedFirstLoad = true
                        view.postDelayed({ view.loadUrl(START_URL) }, 1500)
                    } else {
                        view.loadUrl(OFFLINE_PAGE)
                    }
                }
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, newProgress: Int) {
                progress.progress = newProgress
                progress.visibility = if (newProgress in 1..99) ProgressBar.VISIBLE else ProgressBar.GONE
            }

            /**
             * The page asked where it is. Android has to be asked first, and the answer has to be
             * carried back to the page's own callback - a WebView that swallows this leaves the
             * prayer times stuck on the default city with nothing on screen saying why.
             */
            override fun onShowFileChooser(
                view: WebView,
                callback: ValueCallback<Array<Uri>>,
                params: FileChooserParams,
            ): Boolean {
                filePathCallback?.onReceiveValue(null)
                filePathCallback = callback
                return try {
                    startActivityForResult(
                        Intent(Intent.ACTION_GET_CONTENT).apply {
                            addCategory(Intent.CATEGORY_OPENABLE)
                            type = "*/*"
                        },
                        FILE_PICKER_REQUEST,
                    )
                    true
                } catch (missing: Exception) {
                    filePathCallback = null
                    false
                }
            }

            override fun onGeolocationPermissionsShowPrompt(
                origin: String,
                callback: GeolocationPermissions.Callback,
            ) {
                // The app never asks for the position by itself: this is the page asking, which means
                // the page has already run far enough to want it. The line is here so the order
                // against the page's own drawing can be read from the log instead of guessed.
                Log.i("RamadanPlusApp", "geolocation: the page asked for the position from " + origin)
                // Only the app's own page gets the position. Any other origin that ends up in this
                // WebView - a link the page opened, a frame from somewhere else - is refused, and
                // the refusal is written down rather than left to look like a failure.
                if (!isOurOrigin(origin)) {
                    Log.i("RamadanPlusApp", "geolocation: refused, not our origin: " + origin)
                    callback.invoke(origin, false, false)
                    return
                }
                if (hasLocationPermission()) {
                    callback.invoke(origin, true, false)
                    return
                }
                // A person who said no once is not asked again on every open: the page is told no,
                // and the app keeps working on the city it already has.
                if (getSharedPreferences("wrapper", MODE_PRIVATE).getBoolean("locationRefused", false)) {
                    Log.i("RamadanPlusApp", "geolocation: already refused once, answering no without asking again")
                    callback.invoke(origin, false, false)
                    return
                }
                pendingGeolocation = callback
                pendingGeolocationOrigin = origin
                requestPermissions(
                    arrayOf(
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                        Manifest.permission.ACCESS_FINE_LOCATION,
                    ),
                    LOCATION_REQUEST,
                )
            }
        }

        // A test hook, and only a test hook: `am start --ei adhanInSeconds 120` schedules one adhan
        // two minutes out, so the emulator can prove it with the screen off instead of waiting for a
        // real prayer time. It is not reachable from the page and it schedules nothing else.
        val inSeconds = intent?.getIntExtra("adhanInSeconds", 0) ?: 0
        if (inSeconds > 0) {
            // The emulator has no city chosen yet, so the test seeds one and says so in the log. The
            // product never reaches this line: it needs `am start --ei adhanInSeconds`, which only a
            // shell can send.
            if (AdhanEngine.place(this) == null) {
                AdhanEngine.savePlace(
                    this,
                    AdhanEngine.Place(
                        latitude = 30.0444,
                        longitude = 31.2357,
                        fajrAngle = 19.5,
                        ishaAngle = 17.5,
                        hanafi = false,
                        adhanOn = true,
                        prayers = AdhanScheduler.PRAYERS.toSet(),
                        cityName = "القاهرة",
                        timeZoneId = "Africa/Cairo",
                    ),
                )
                Log.i("RamadanPlusApp", "adhan: test seeded a Cairo place, nothing had been chosen yet")
                AdhanEngine.rearm(this)
            }
            // The prayer's name is part of the test because the ring is per prayer now: a channel,
            // a recording and a silent case that all depend on which prayer it is. A name that is
            // not one of the five keeps the old "Test", so nothing that used this hook changes.
            val named = intent?.getStringExtra("prayer")?.takeIf { it in AdhanScheduler.PRAYERS } ?: "Test"
            AdhanScheduler.scheduleIn(this, inSeconds, named)
            Log.i("RamadanPlusApp", "adhan: test alarm scheduled in " + inSeconds + "s for " + named)
        }

        // Shell-only hooks, the same kind as the adhan one above: the emulator proves the three
        // native pieces the page will call, without the page having to be changed first.
        //   --ei wirdInSeconds 60 --ei wirdPages 20   rings the wird reminder once
        //   --es adhanVoice adhan_default.mp3         keeps that recording and rings on it
        //   --es speakText "..."                      says it and logs when the voice is done
        val wirdIn = intent?.getIntExtra("wirdInSeconds", 0) ?: 0
        if (wirdIn > 0) {
            val pages = intent?.getIntExtra("wirdPages", 0) ?: 0
            val placed = WirdReminder.scheduleIn(this, wirdIn, pages)
            Log.i("RamadanPlusWird", "hook: test reminder in " + wirdIn + "s (" + pages + " pages) placed=" + placed)
        }
        //   --ei dhikrInSeconds 30 --es dhikrText "..."  reads that dhikr once, app closed
        val dhikrIn = intent?.getIntExtra("dhikrInSeconds", 0) ?: 0
        if (dhikrIn > 0) {
            val words = intent?.getStringExtra("dhikrText") ?: "سبحان الله وبحمده"
            val placed = DhikrVoice.scheduleIn(this, dhikrIn, words)
            Log.i("RamadanPlusDhikr", "hook: test read in " + dhikrIn + "s placed=" + placed)
        }
        //   --ei repeatInSeconds 20   reads the repeating dhikr once, app closed
        val repeatIn = intent?.getIntExtra("repeatInSeconds", 0) ?: 0
        if (repeatIn > 0) {
            val words = intent?.getStringExtra("repeatText") ?: "صلي على محمد"
            val placed = DhikrVoice.scheduleRepeatIn(this, repeatIn, words)
            Log.i("RamadanPlusDhikr", "hook: test repeat in " + repeatIn + "s placed=" + placed)
        }
        //   --ez updateNow true / --ez reloadPage true   the update path, from a shell
        if (intent?.getBooleanExtra("updateNow", false) == true) {
            askServiceWorkerToUpdate()
        }
        if (intent?.getBooleanExtra("reloadPage", false) == true) {
            webView.reload()
            Log.i("RamadanPlusApp", "hook: the page was reloaded")
        }
        //   --es remindersJson {...}   the iqama gaps and the warning, as the settings screen sets them
        //   --ei iqamaInSeconds 25 --es prayer Maghrib   one iqama a few seconds out
        //   --ei soonInSeconds 25 --es prayer Maghrib    one warning a few seconds out
        intent?.getStringExtra("remindersJson")?.takeIf { it.isNotBlank() }?.let { payload ->
            val saved = Reminders.set(this, payload)
            Log.i("RamadanPlusReminders", "hook: reminders saved=" + saved + " now=" + Reminders.json(this))
        }
        val hookPrayer = intent?.getStringExtra("prayer")?.takeIf { it.isNotBlank() } ?: "Maghrib"
        val iqamaIn = intent?.getIntExtra("iqamaInSeconds", 0) ?: 0
        if (iqamaIn > 0) {
            val placed = Reminders.scheduleIqamaIn(this, iqamaIn, hookPrayer)
            Log.i("RamadanPlusReminders", "hook: test iqama in " + iqamaIn + "s for " + hookPrayer + " placed=" + placed)
        }
        val soonIn = intent?.getIntExtra("soonInSeconds", 0) ?: 0
        if (soonIn > 0) {
            val placed = Reminders.scheduleSoonIn(this, soonIn, hookPrayer)
            Log.i("RamadanPlusReminders", "hook: test warning in " + soonIn + "s for " + hookPrayer + " placed=" + placed)
        }
        //   --es seedPlaceAt "lat,lon,tz"   a place chosen so the next prayer is minutes away
        val placeAt = intent?.getStringExtra("seedPlaceAt")
        if (!placeAt.isNullOrBlank()) {
            val parts = placeAt.split(",")
            if (parts.size >= 2) {
                val latitude = parts[0].trim().toDoubleOrNull()
                val longitude = parts[1].trim().toDoubleOrNull()
                if (latitude != null && longitude != null) {
                    AdhanEngine.savePlace(
                        this,
                        AdhanEngine.Place(
                            latitude = latitude,
                            longitude = longitude,
                            fajrAngle = 19.5,
                            ishaAngle = 17.5,
                            hanafi = false,
                            adhanOn = true,
                            prayers = AdhanScheduler.PRAYERS.toSet(),
                            cityName = parts.getOrNull(2)?.trim() ?: "مكان الاختبار",
                            timeZoneId = parts.getOrNull(3)?.trim() ?: java.util.TimeZone.getDefault().id,
                        ),
                    )
                    Log.i("RamadanPlusAdhan", "hook: place at " + latitude + "," + longitude + " saved")
                }
            }
        }
        //   --es openPermission notifications   opens that one system screen
        intent?.getStringExtra("openPermission")?.takeIf { it.isNotBlank() }?.let { kind ->
            val opened = openOnePermission(kind)
            Log.i("RamadanPlusApp", "hook: permission " + kind + " opened=" + opened)
        }
        // The settings path on a cold start: `--ez askExactAlarm true` arrives at onCreate, and the run
        // of 20 Dec showed no dialog and no log line at all from this side.
        if (intent?.getBooleanExtra("askExactAlarm", false) == true) maybeAskForExactAlarms(force = true)
        //   --ez rearmNow true    re-arms the whole window now, and says how many alarms it placed
        if (intent?.getBooleanExtra("rearmNow", false) == true) {
            val placed = AdhanEngine.rearm(this)
            Log.i("RamadanPlusAdhan", "hook: re-armed " + placed + " alarms at " + System.currentTimeMillis())
        }
        //   --ez dumpTimes true   prints today's five times and their instants
        if (intent?.getBooleanExtra("dumpTimes", false) == true) {
            val day = AdhanEngine.widgetToday(this)
            if (day == null) {
                Log.i("RamadanPlusAdhan", "times: no city chosen")
            } else {
                Log.i(
                    "RamadanPlusAdhan",
                    "times: " + day.prayers.joinToString(" ") { it.name + "@" + it.at },
                )
            }
        }
        val voiceName = intent?.getStringExtra("adhanVoice")
        if (!voiceName.isNullOrBlank()) {
            Thread {
                val kept = AdhanVoice.set(this, voiceName)
                Log.i(
                    "RamadanPlusAdhan",
                    "hook: adhan voice " + voiceName + " kept=" + kept +
                        " now=" + AdhanVoice.json(this) + " channel=" + AdhanVoice.channelId(this),
                )
            }.start()
        }
        // Shell-only, for the emulator: the two widget states, and the city they depend on.
        if (intent?.getBooleanExtra("clearPlace", false) == true) {
            AdhanEngine.forgetPlace(this)
            Log.i("RamadanPlusApp", "hook: the place was cleared")
        }
        if (intent?.getBooleanExtra("seedPlace", false) == true) {
            AdhanEngine.savePlace(
                this,
                AdhanEngine.Place(
                    latitude = 30.0444,
                    longitude = 31.2357,
                    fajrAngle = 19.5,
                    ishaAngle = 17.5,
                    hanafi = false,
                    adhanOn = true,
                    prayers = AdhanScheduler.PRAYERS.toSet(),
                    cityName = "القاهرة",
                    timeZoneId = "Africa/Cairo",
                ),
            )
            Log.i("RamadanPlusApp", "hook: a Cairo place was seeded for the widget")
        }

        // A shell-only screen that shows the widget's two sizes: the launcher cannot be driven from
        // adb, so the emulator photographs the same RemoteViews the widget host gets.
        if (intent?.getBooleanExtra("widgetPreview", false) == true) {
            startActivity(
                Intent(this, WidgetPreviewActivity::class.java)
                    .putExtra("widgetTheme", intent.getStringExtra("widgetTheme")),
            )
            finish()
            return
        }

        // The home-screen widget's tap lands here; the page is told once it has drawn. The flag is
        // set before the WebView client is built, so onPageFinished already knows.
        openTimesOnLoad = intent?.getBooleanExtra(EXTRA_OPEN_TIMES, false) ?: false
        val say = intent?.getStringExtra("speakText")
        if (!say.isNullOrBlank()) {
            val started = Speech.speak(this, say) { id ->
                Log.i("RamadanPlusSpeech", "hook: voice finished id=" + id)
                speechFinished(id)
            }
            Log.i("RamadanPlusSpeech", "hook: speak started=" + started + " available=" + Speech.available(this))
        }

        if (savedInstanceState != null) {
            webView.restoreState(savedInstanceState)
        } else {
            // One line before the attempt, because "the page never loaded" and "the app never asked"
            // are different bugs, and the device run of 19 Dec could not tell them apart. The network
            // is reported and NOT acted on: the cached shell is served by the page's own worker, so
            // the load is attempted whatever the phone thinks of its connection.
            val online = hasNetwork()
            if (!online && localSiteBuild != null) {
                // No network: the site's own address, answered by the copy inside the APK through
                // shouldInterceptRequest. Opening the copy at its own address instead would start a
                // second origin with its own empty storage, which is what made a phone that had
                // already stored 604 mushaf pages say the page was not on it.
                Log.i(
                    "RamadanPlusApp",
                    "load: the site's address, answered by the app's own copy (build " +
                        localSiteBuild + ", network: no)",
                )
                webView.loadUrl(START_URL)
                watchTheFirstLoad(false)
            } else {
                Log.i("RamadanPlusApp", "load: attempting " + START_URL + " (network: " + (if (online) "yes" else "no") + ")")
                webView.loadUrl(START_URL)
                watchTheFirstLoad(online)
            }
        }

        askForThePermissionsTheAdhanNeeds()
        watchTheNetwork()
        scheduleRepair("the app opened")
        timesPoll.postDelayed({ checkThePageTimesOnce() }, 8_000L)
    }



    /**
     * The page's schedule, as `app-bridge.js` sends it.
     *
     * It carries the place, the convention's number, the madhab, and whether the person wants the
     * adhan and for which prayers. The times are not in it, because the app computes them: the page
     * knows today and tomorrow, and an adhan that stops when the app is not opened is not an adhan.
     *
     * The two angles are read from the page's own table (`methodParams`) rather than copied into the
     * app, so the app and the screen are working from one table and only the arithmetic is here.
     *
     * Returning `true` means accepted. Whether anything is really registered is what
     * [adhanStatusJson] reports, and the page's own card shows that number.
     */
    /**
     * Asks the page's service worker to look for a new build.
     *
     * The app does not ship a copy of the site: it opens the live address and the page's own service
     * worker keeps the shell for offline use. That means the question "does an update reach the app"
     * is really "does the worker pick up a new build", and this is the call that asks it. The answer
     * comes back through the page's own note, so the log shows what the worker said.
     */
    private fun askServiceWorkerToUpdate() {
        if (!::webView.isInitialized) {
            Log.i("RamadanPlusApp", "hook: the page is not up yet, nothing to ask")
            return
        }
        webView.evaluateJavascript(
            "(function(){try{" +
                "if(!navigator.serviceWorker){RPNative.notePage(JSON.stringify({swUpdate:'no service worker'}));return;}" +
                "navigator.serviceWorker.getRegistrations().then(function(rs){" +
                "return Promise.all(rs.map(function(r){return r.update();}));" +
                "}).then(function(){RPNative.notePage(JSON.stringify({swUpdate:'asked'}));" +
                "}).catch(function(e){RPNative.notePage(JSON.stringify({swUpdate:'failed: '+e}));});" +
                "}catch(e){}})();",
            null,
        )
        Log.i("RamadanPlusApp", "hook: asked the page's service worker to update")
    }


    /**
     * What each prayer should ring with, asked of the page itself.
     *
     * `state.adhanSoundByPrayer` is the page's own map: "" for the one voice, "off" for silent, "file"
     * for a recording from the person's phone, or a name from the site's list. The bridge sends the
     * schedule and the on/off set, but not this, so the wrapper asks for it on every push.
     */
    private fun pullPerPrayerSounds() {
        if (!this::webView.isInitialized) return
        val script = "(function(){try{var m=(window.state&&state.adhanSoundByPrayer)||{};" +
            "var o={};['Fajr','Dhuhr','Asr','Maghrib','Isha'].forEach(function(k){o[k]=String(m[k]||'');});" +
            "return JSON.stringify(o);}catch(e){return '{}';}})()"
        webView.evaluateJavascript(script) { raw ->
            val text = runCatching { org.json.JSONTokener(raw ?: "null").nextValue() as? String }.getOrNull()
            if (text.isNullOrBlank()) {
                Log.i("RamadanPlusApp", "per prayer sounds: the page answered nothing")
                return@evaluateJavascript
            }
            AdhanVoice.setPerPrayer(this, text)
            val map = runCatching { org.json.JSONObject(text) }.getOrNull() ?: return@evaluateJavascript
            Log.i(
                "RamadanPlusApp",
                "per prayer sounds from the page: " + text +
                    " -> " + AdhanScheduler.PRAYERS.joinToString(" ") { it + "=" + AdhanVoice.choiceFor(this, it) },
            )
            for (prayer in AdhanScheduler.PRAYERS) {
                if (map.optString(prayer, "") == "file") OwnAdhan.sync(webView, prayer)
            }
        }
    }

    fun onSchedulePayload(json: String?): String {
        // The page may hand over the object or a JSON string holding it; both are the same schedule.
        val parsed = JsonPayload.objectOf(json)
        if (parsed == null) {
            Log.w(
                "RamadanPlusApp",
                "adhan: the page sent a schedule that is not JSON: " + (json ?: "").take(160),
            )
            return "false"
        }
        val place = parsed.optJSONObject("place")
        val latitude = place?.optDouble("lat", Double.NaN) ?: Double.NaN
        val longitude = place?.optDouble("lng", Double.NaN) ?: Double.NaN
        if (latitude.isNaN() || longitude.isNaN()) {
            adhanLastWarning = "الصفحة لسه مختارتش المدينة"
            Log.i("RamadanPlusApp", "adhan: the schedule has no place yet")
            return "true"
        }
        val hanafi = parsed.optInt("school", 0) == 1
        val timeZoneId = place?.optString("tz", null)?.takeIf { it.isNotBlank() }
        val adhanOn = parsed.optBoolean("adhan", true)
        val perPrayer = parsed.optJSONObject("adhanPerPrayer")
        val prayers = AdhanScheduler.PRAYERS
            .filter { perPrayer == null || perPrayer.optBoolean(it, true) }
            .toSet()
        val cityName = place.optString("name", null)?.takeIf { it.isNotBlank() }
        Log.i(
            "RamadanPlusApp",
            "adhan: the schedule has a place lat=" + latitude + " lng=" + longitude +
                " tz=" + timeZoneId + " hanafi=" + hanafi + " adhan=" + adhanOn +
                " prayers=" + prayers.joinToString(",") + " city=" + cityName,
        )
        // The per-prayer recordings ride beside this payload rather than inside it: the page's bridge
        // sends the schedule, and the choices are read from the page directly. Asking on every push is
        // what makes a change arrive without restarting the app.
        runOnUiThread { pullPerPrayerSounds() }
        // The angles are the page's, read from the page's own table for the convention it picked.
        // This runs on the UI thread because a WebView may only be driven from the thread that built
        // it, and this method arrives on the JavaScript bridge's thread. The device run of 19 Dec is
        // why it is spelled out: the schedule parsed and then nothing else was ever logged.
        runOnUiThread {
            val asked = runCatching {
                webView.evaluateJavascript(ANGLES_SCRIPT) { anglesJson ->
                    val angles = runCatching {
                        val raw = org.json.JSONTokener(anglesJson ?: "null").nextValue() as? String
                        org.json.JSONObject(raw ?: "null")
                    }.getOrNull()
                    if (angles == null) {
                        adhanLastWarning = "مش قادر أقرا طريقة الحساب من الصفحة — استخدمت المصرية"
                    }
                    armAdhan(latitude, longitude, angles, hanafi, adhanOn, prayers, cityName, timeZoneId)
                }
            }
            if (asked.isFailure) {
                Log.w(
                    "RamadanPlusApp",
                    "adhan: could not ask the page for its angles, using the Egyptian ones: " +
                        asked.exceptionOrNull()?.message,
                )
                armAdhan(latitude, longitude, null, hanafi, adhanOn, prayers, cityName, timeZoneId)
            }
        }
        return "true"
    }

    /**
     * Saves the page's place, arms the week, and tells the page to go quiet once the phone is armed.
     *
     * `angles` is what the page's own table said; null means the table could not be read and the
     * Egyptian convention's numbers are used, which is a worse answer than the page's and still
     * better than an adhan that never rings.
     */
    private fun armAdhan(
        latitude: Double,
        longitude: Double,
        angles: org.json.JSONObject?,
        hanafi: Boolean,
        adhanOn: Boolean,
        prayers: Set<String>,
        cityName: String?,
        timeZoneId: String?,
    ) {
        val fajrAngle = angles?.optDouble("fajr", 19.5) ?: 19.5
        val ishaAngle = angles?.optDouble("isha", 17.5) ?: 17.5
        AdhanEngine.savePlace(
            this,
            AdhanEngine.Place(
                latitude = latitude,
                longitude = longitude,
                fajrAngle = fajrAngle,
                ishaAngle = ishaAngle,
                hanafi = hanafi,
                adhanOn = adhanOn,
                prayers = prayers,
                cityName = cityName,
                timeZoneId = timeZoneId,
            ),
        )
        val scheduled = AdhanEngine.rearm(this)
        Log.i(
            "RamadanPlusApp",
            "adhan: angles fajr=" + fajrAngle + " isha=" + ishaAngle + " hanafi=" + hanafi +
                " scheduled=" + scheduled + " today=" + AdhanEngine.todayAsJson(this),
        )
        if (scheduled > 0) {
            // The page goes quiet here, on purpose: two adhans, one of them late, is worse than
            // one. Until this line runs, the page keeps its own adhan.
            webView.evaluateJavascript(
                "if (window.RamadanApp) window.RamadanApp.handlesAdhan = true;",
                null,
            )
        } else {
            adhanLastWarning = "مفيش وقت جاي في الأسبوع الجاي يتسجل"
        }
    }

    /** The state the page's own permissions card and diagnostics line are built from. */
    fun adhanStatusJson(): String {
        val notifications = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            getSystemService(android.app.AlarmManager::class.java)?.canScheduleExactAlarms() ?: true
        val battery = Build.VERSION.SDK_INT < Build.VERSION_CODES.M ||
            (getSystemService(android.os.PowerManager::class.java)?.isIgnoringBatteryOptimizations(packageName) ?: false)
        return runCatching {
            org.json.JSONObject().apply {
                put("notifications", notifications)
                put("exact", exact)
                put("battery", battery)
                put("location", hasLocationPermission())
                put("scheduled", AdhanEngine.scheduledCount(this@MainActivity))
                put("pageState", AdhanEngine.place(this@MainActivity) != null)
                adhanLastWarning?.let { put("lastWarning", it) }
            }.toString()
        }.getOrDefault("{}")
    }

    /**
     * The times card's own text, quoted into the log.
     *
     * The page draws its card from its own object; the app puts its numbers in that object and asks
     * the page to draw again. Whether the screen followed is a fact about the page, and the only way
     * to have it is to read the screen's text back.
     */
    private fun readBackTheTimesCard() {
        if (!this::webView.isInitialized) return
        webView.evaluateJavascript(
            "(function(){try{" +
                "var el=document.getElementById('times-summary-card')||document.getElementById('times-settings-card');" +
                "if(!el) return 'no-card';" +
                "return (el.innerText||'').replace(/\\s+/g,' ').slice(0,200);" +
                "}catch(e){return 'card-failed: '+e;}})()",
        ) { value ->
            val text = value?.removeSurrounding("\"") ?: ""
            if (text != lastCardText) {
                lastCardText = text
                Log.i("RamadanPlusApp", "times-card: " + text)
            }
        }
    }

    /**
     * `--es runJs "<javascript>"`: runs it in the page and logs the answer.
     *
     * A test hook, and only a test hook: it is how a device run takes one stored file away and checks
     * that the repair round notices and puts it back. It is read on both entry points, because this
     * activity is singleTask and a second `am start` arrives at onNewIntent.
     */
    private fun runTheShellJs(intent: Intent?) {
        // `--ez askExactAlarm true` is the settings path, and it is read here because this function is
        // already called from every entry point that reads hooks. The first version put it in
        // onNewIntent's block only, and the device run of 20 Dec showed the settings path answering
        // "already asked once" - the extra was never read on a cold start.
        if (intent?.getBooleanExtra("askExactAlarm", false) == true) maybeAskForExactAlarms(force = true)
        // Sticky for the life of the process: the hooks below arrive as extra `am start`s that do
        // not carry the flag, and a page reload after one of them must still get the fake position.
        if (intent?.getBooleanExtra("fakeGeo", false) == true) {
            testFakeGeo = true
            Log.i("RamadanPlusApp", "geolocation: TEST ONLY, a fake position from Alexandria is on")
        }
        if (intent?.getBooleanExtra("testChannels", false) == true) {
            Channels.repairAll(this)
            Log.i("RamadanPlusChannels", "report: " + Channels.report(this))
        }
        val script = readTheShellJs(intent) ?: return
        if (!this::webView.isInitialized) return
        // The page's own address and the wrapper's build, because a cache is per-origin and "the page
        // is at appassets" and "the page is at the site" answer different questions about the same
        // screen.
        Log.i(
            "RamadanPlusApp",
            "hook: runJs at " + (webView.url ?: "none"),
        )
        // The page's script may answer with a promise, which evaluateJavascript reports as "{}" and
        // nothing else - and a script that never arrived reports nothing at all. So: wrap it, keep
        // whatever it settles on, and read that back a few seconds later.
        webView.evaluateJavascript(
            "(function(){try{var r=(" + script + ");" +
                "if(r&&typeof r.then==='function'){r.then(function(v){window.__rpJsAnswer=String(v);}," +
                "function(e){window.__rpJsAnswer='rejected:'+e;});return 'promise';}" +
                "window.__rpJsAnswer=String(r);return 'value:'+String(r);}catch(e){return 'threw:'+e;}})()"
        ) { value ->
            Log.i("RamadanPlusApp", "hook: runJs answer=" + (value ?: ""))
            repairHandler.postDelayed({
                if (!this::webView.isInitialized) return@postDelayed
                webView.evaluateJavascript("String(window.__rpJsAnswer||'')") { settled ->
                    val answer = (settled ?: "").removeSurrounding("\"")
                    Log.i("RamadanPlusApp", "hook: runJs result=" + answer)
                }
            }, 4_000L)
        }
    }

    /**
     * The script for the test hook, from `--es runJsB64` (base64) or `--es runJs` (plain).
     *
     * Base64 exists because adb hands an extra to the device's own shell first: a script full of
     * brackets, semicolons and quotes arrives mangled or empty, and an empty extra used to look
     * exactly like a hook that ran and answered nothing.
     */
    private fun readTheShellJs(intent: Intent?): String? {
        intent?.getStringExtra("runJsB64")?.takeIf { it.isNotBlank() }?.let { encoded ->
            runCatching {
                return String(android.util.Base64.decode(encoded, android.util.Base64.NO_WRAP), Charsets.UTF_8)
            }.onFailure { Log.i("RamadanPlusApp", "hook: runJsB64 did not decode - " + it) }
        }
        return intent?.getStringExtra("runJs")?.takeIf { it.isNotBlank() }
    }

    /**
     * Queues a repair round: three seconds after the network appears, so the app is not fighting the
     * page for the first seconds of a connection the person is trying to use.
     */
    private fun scheduleRepair(reason: String) {
        if (!hasNetwork()) return
        repairHandler.postDelayed({ runRepairRound(reason) }, 3_000L)
    }

    /**
     * One quiet pass: the update, the shell's files, the Quran text, the offline pack, the place.
     *
     * Nothing is shown to the person. Each step is the page's own, asked for through what it exposes;
     * the log says what was missing and whether it was fixed, and a round that finds nothing says so.
     */
    private fun runRepairRound(reason: String) {
        if (repairRunning || !this::webView.isInitialized || !hasNetwork()) return
        val now = System.currentTimeMillis()
        if (now - repairLastAt < 10_000L) return
        repairLastAt = now
        repairRunning = true
        repairFixed = 0
        repairMissing = 0
        repairAwait.clear()
        repairAwait.add("mushaf text")
        repairAwait.add("offline pack")
        Log.i("RamadanPlusApp", "repair: check start (" + reason + ")")
        askServiceWorkerToUpdate()
        reportOfflineCache(webView)
        // The round ends when the page has reported on both things it checks, not when the script
        // returns - the first version said "nothing missing" in the same millisecond it had asked.
        webView.evaluateJavascript(REPAIR_SCRIPT) { value ->
            val answer = value?.removeSurrounding("\"") ?: ""
            Log.i("RamadanPlusApp", "repair: page answered " + answer)
            if (AdhanEngine.place(this) == null) {
                // The wrapper cannot choose a city for a person, so this is missing, not fixed: the
                // page has to ask, and the round says so rather than counting it as its own work.
                Log.i("RamadanPlusApp", "repair: missing the place - the page has to ask for a city")
                repairMissing++
            }
            // A page that has no such modules at all never reports, so the round cannot wait forever.
            repairHandler.postDelayed({
                if (repairAwait.isNotEmpty()) {
                    finishRepair("the page did not answer about " + repairAwait.joinToString(", "))
                }
            }, 20_000L)
        }
        repairHandler.postDelayed({ scheduleRepair("six hours") }, 6L * 60L * 60L * 1000L)
    }

    /** Called from the bridge when the page reports one of the things the round checks. */
    fun repairStepAnswered(what: String, ready: Boolean) {
        runOnUiThread {
            if (!ready) repairMissing++
            repairAwait.remove(what)
            repairAnswered()
        }
    }

    /** Ends the round with one line: what was missing, and whether it was put right. */
    private fun finishRepair(note: String? = null) {
        if (!repairRunning) return
        repairRunning = false
        // "nothing missing" has to mean that. A round that asked the page for the offline pack and
        // left it at 229/604 is not a round that found nothing.
        // And the count of what is on the phone now, so the log has an answer after the round as
        // well as the one it had before it: the first line is written before anything is downloaded
        // and would otherwise be the only word on the subject.
        if (this::webView.isInitialized) reportOfflineCache(webView)
        val outcome = when {
            repairFixed > 0 -> "fixed " + repairFixed + (if (repairMissing > 0) ", still missing " + repairMissing else "")
            repairMissing > 0 -> "still missing " + repairMissing + ", asked for them"
            repairAwait.isNotEmpty() -> "unanswered: " + repairAwait.joinToString(", ")
            else -> "nothing missing"
        }
        Log.i("RamadanPlusApp", "repair: done (" + outcome + (if (note != null) ", " + note else "") + ")")
    }

    /** One of the page's answers arrived; the round ends when they all have. */
    private fun repairAnswered() {
        if (repairAwait.isEmpty()) finishRepair()
    }

    /** Every network that appears is a chance to finish whatever is missing. */
    private fun watchTheNetwork() {
        runCatching {
            val manager = getSystemService(android.net.ConnectivityManager::class.java) ?: return
            manager.registerDefaultNetworkCallback(
                object : android.net.ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: android.net.Network) {
                        Log.i("RamadanPlusApp", "network: available, a repair round is queued")
                        scheduleRepair("network available")
                    }
                },
            )
        }
    }

    /**
     * Asks the page for the Quran text it keeps for offline reading, and says what it answered.
     *
     * Asked only while the phone has a network: with none, the page shows its own line about needing
     * one, and asking would just add noise to the log.
     */
    private fun askForTheMushafText() {
        if (!hasNetwork()) {
            Log.i("RamadanPlusApp", "offline: mushaf bundle not asked (no network)")
            return
        }
        webView.evaluateJavascript(MUSHAF_TEXT_ASK_SCRIPT) { value ->
            val answer = value?.removeSurrounding("\"") ?: ""
            when {
                answer == "asked-module" -> {
                    Log.i("RamadanPlusApp", "offline: mushaf bundle module asked for")
                    pollTheMushafText()
                }
                answer == "waiting-module" -> pollTheMushafText()
                answer == "ok" -> pollTheMushafText()
                else -> Log.w("RamadanPlusApp", "offline: mushaf bundle ask failed: " + answer)
            }
        }
    }

    /** Follows the bundle until it is ready, so the log carries the number and not just the request. */
    private fun pollTheMushafText() {
        if (mushafTextPolls >= 24 || !this::webView.isInitialized) return
        mushafTextPolls++
        webView.postDelayed({
            if (!hasNetwork() || isFinishing || isDestroyed) return@postDelayed
            // Asking again is what reports again: the page answers through the bridge, and the
            // bridge writes the line.
            webView.evaluateJavascript(MUSHAF_TEXT_ASK_SCRIPT) { _ -> pollTheMushafText() }
        }, 10_000L)
    }

    /** Today's computed times, for the bridge's `getSchedule`. */
    fun adhanTodayJson(): String = AdhanEngine.todayAsJson(this)

    /**
     * The page's times, once per launch, said out loud.
     *
     * Not a patch and not a loop: the page puts the device's times in place itself, and this only
     * records what it ended up carrying - the source, the Asr clock, the Asr instant, and whether
     * every instant is a real number. The instants matter as much as the clock: a screen that reads
     * 14:45 while `at` is NaN shows the right minute and arms nothing.
     */
    private fun checkThePageTimesOnce() {
        if (!this::webView.isInitialized) return
        if (AdhanEngine.place(this) == null) return
        webView.evaluateJavascript(PAGE_TIMES_READ) { result ->
            val raw = runCatching {
                org.json.JSONTokener(result ?: "null").nextValue() as? String
            }.getOrNull() ?: return@evaluateJavascript
            Log.i("RamadanPlusApp", "times-page: " + raw)
            readBackTheTimesCard()
        }
    }

    /**
     * What the page's «افتح أذونات رمضان بلس» button does: the two permissions the adhan needs, in
     * the order that matters, and the app's own settings screen when both are already granted.
     */
    /** The spoken reply finished: resolve the page's promise by the id it was given. */
    fun speechFinished(id: Int) {
        if (id <= 0) return
        runOnUiThread {
            runCatching {
                webView.evaluateJavascript("window.__ramadanSpeakDone && window.__ramadanSpeakDone(" + id + ");", null)
            }
        }
    }

    fun openAdhanPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), NOTIFICATION_REQUEST)
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val alarms = getSystemService(android.app.AlarmManager::class.java)
            if (alarms != null && !alarms.canScheduleExactAlarms()) {
                runCatching {
                    startActivity(
                        Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                            .setData(Uri.parse("package:" + packageName)),
                    )
                }
                return
            }
        }
        runCatching {
            startActivity(
                Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                    .setData(Uri.parse("package:" + packageName)),
            )
        }
    }

    /**
     * One permission's own system screen, for the page to open when the person turns that feature on.
     *
     * Notifications are a runtime permission, so that one is requested in place; the rest are system
     * settings screens, and each is opened only when its feature is asked for.
     */
    fun openOnePermission(kind: String): Boolean = when (kind) {
        "notifications" -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), NOTIFICATION_REQUEST)
                true
            } else {
                false
            }
        }

        "exactAlarm" -> runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                startActivity(
                    Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                        .setData(Uri.parse("package:" + packageName)),
                )
                true
            } else {
                true
            }
        }.getOrDefault(false)

        "battery" -> runCatching {
            startActivity(
                Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                    .setData(Uri.parse("package:" + packageName)),
            )
            true
        }.getOrDefault(false)

        "sound" -> runCatching {
            startActivity(
                Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                    .setData(Uri.parse("package:" + packageName)),
            )
            true
        }.getOrDefault(false)

        else -> false
    }

    /** The page's «جرّب تذكير حقيقي بعد دقيقة»: one real alarm a minute out, sound and all. */
    fun runTestReminder() {
        AdhanScheduler.scheduleIn(this, 60, "Test")
        android.widget.Toast.makeText(this, "التنبيه اتسجل بعد دقيقة — اقفل الشاشة واستنى", android.widget.Toast.LENGTH_LONG).show()
    }

    /** The page's «جرّب صوت الأذان»: the recording now, on the same channel an alarm uses. */
    fun runTestAdhan() {
        AdhanScheduler.ensureChannel(this)
        sendBroadcast(Intent(this, AdhanReceiver::class.java).putExtra(AdhanScheduler.EXTRA_PRAYER, "Test"))
    }

    /**
     * The safety net under the first load: if nothing has drawn after a while, the app shows its own
     * page rather than whatever the WebView left on screen.
     *
     * With no network the wait is short, because there is nothing to wait for. With a network the
     * wait is longer than any page should need, so a slow connection is not mistaken for a failure.
     */
    private fun watchTheFirstLoad(online: Boolean) {
        // The wait is longer than it looks like it needs to be, on purpose: the page's own worker
        // answers a navigation with a retry screen and takes several seconds to draw it, and the
        // device run of 19 Dec caught a six-second watchdog replacing that screen before it appeared.
        // The watchdog is for a WebView that says nothing at all, not for a page that is working.
        // With no network the wait is short, because there is nothing to wait for: the page's worker
        // either answers at once or the WebView has dropped the call. Asking a second time was tried
        // on 19 Dec and changed nothing - the call is accepted and never started - so the app goes to
        // its own page instead of making the person stare at a blank screen.
        val delay = if (online) 35_000L else 10_000L
        webView.postDelayed({
            if (pageLoadedOnce || isFinishing || isDestroyed) return@postDelayed
            if (localSiteBuild != null && !localSiteShown) {
                localSiteShown = true
                Log.i(
                    "RamadanPlusApp",
                    "load: failed after " + delay + "ms (a load had started: " + pageStartedSeen +
                        "), asking the site's address again so the app's own copy answers it",
                )
                runCatching { webView.stopLoading() }
                webView.loadUrl(START_URL)
                return@postDelayed
            }
            Log.i(
                "RamadanPlusApp",
                "load: failed after " + delay + "ms (a load had started: " + pageStartedSeen +
                    "), showing the app's own page",
            )
            // The navigation that never started can still fail later and paint the browser's own
            // error page over the app's, which is what the run of 19 Dec photographed. Stopping the
            // load first means nothing is left to replace it.
            runCatching { webView.stopLoading() }
            webView.loadUrl(OFFLINE_PAGE)
        }, delay)
    }

    /** The type of one of the copy's own files, from its name. */
    private fun mimeOf(path: String): String = when (path.substringAfterLast('.', "").lowercase()) {
        "html" -> "text/html"
        "js" -> "application/javascript"
        "css" -> "text/css"
        "json", "webmanifest" -> "application/json"
        "png" -> "image/png"
        "svg" -> "image/svg+xml"
        "mp3" -> "audio/mpeg"
        "ttf" -> "font/ttf"
        "txt", "tsv" -> "text/plain; charset=utf-8"
        else -> "application/octet-stream"
    }

    /** Whether the phone has a network that claims to reach the internet. */
    private fun hasNetwork(): Boolean {
        val manager = getSystemService(android.net.ConnectivityManager::class.java) ?: return true
        val network = manager.activeNetwork ?: return false
        val capabilities = manager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun askForThePermissionsTheAdhanNeeds() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), NOTIFICATION_REQUEST)
        }
        // The exact-alarm dialog is NOT shown here. It used to be, on every launch, and the device run
        // of 20 Dec photographed it covering the name field of the site's first-run sheet: two dialogs
        // stacked, the person's first screen showing a permission question instead of their own name.
        // It now waits for the first-run to finish and is asked once (see maybeAskForExactAlarms).
    }

    /**
     * The exact-alarm question, asked once and only after the first-run is over.
     *
     * Three rules, from Ahmed on 20 Dec: it never covers the name step; it is asked once per install,
     * so «مش دلوقتي» is not repeated at every open; and it stays reachable - [force] is what the
     * settings screen and the page's own «الأذان والصلاحيات» use to bring it back.
     */
    fun maybeAskForExactAlarms(force: Boolean = false) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val alarms = getSystemService(android.app.AlarmManager::class.java) ?: return
        if (alarms.canScheduleExactAlarms()) {
            Log.i("RamadanPlusApp", "exact alarms: allowed, nothing to ask")
            return
        }
        val asked = getSharedPreferences("ramadan_plus", MODE_PRIVATE)
            .getBoolean("exact_alarm_asked", false)
        if (asked && !force) {
            Log.i("RamadanPlusApp", "exact alarms: not allowed, already asked once - not asking again")
            return
        }
        if (!isFinishing && !isDestroyed) {
            getSharedPreferences("ramadan_plus", MODE_PRIVATE).edit()
                .putBoolean("exact_alarm_asked", true).apply()
            Log.i("RamadanPlusApp", "exact alarms: asking (" + (if (force) "from the settings path" else "the first time") + ")")
            android.app.AlertDialog.Builder(this)
                .setTitle("الأذان محتاج إذن المنبهات الدقيقة")
                .setMessage(
                    "علشان الأذان يجي في وقته بالظبط، لازم تسمح لرمضان بلس بالمنبهات الدقيقة. " +
                        "من غير الإذن ده، أندرويد ممكن يأخّر الأذان دقايق أو يمنعه.",
                )
                .setPositiveButton("افتح الإعدادات") { _, _ ->
                    runCatching {
                        startActivity(
                            Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                                .setData(Uri.parse("package:" + packageName)),
                        )
                    }
                }
                .setNegativeButton("مش دلوقتي", null)
                .show()
        }
    }

    /**
     * Whether the page's first-run is over.
     *
     * The site keeps `rp-onboarded` in its own storage once the person has finished or skipped the
     * name/city/notifications steps. The app reads that flag rather than guessing: the alarm question
     * belongs after it, and before it the screen belongs to the person's name.
     */
    private fun askForExactAlarmsWhenTheFirstRunIsOver(attempt: Int = 0) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        if (!this::webView.isInitialized) return
        // All three of the page's first-run flags, not one. The device run of 20 Dec showed the sheet
        // for the name coming back after «تخطي» (a second name prompt, its own key), with the alarm
        // dialog landing on top of it: `rp-onboarded` alone is not "the first run is over".
        webView.evaluateJavascript(
            "(function(){try{var on=localStorage.getItem('rp-onboarded');" +
                "var sheet=document.querySelector('.city-ask-overlay');" +
                "return (on&&on!=='null'?'onboarded':'no')+'|'+(sheet?'sheet-open':'sheet-closed');}catch(e){return 'no|error';}})()",
        ) { value ->
            val answer = (value ?: "").removeSurrounding("\"").trim()
            val onboarded = answer.startsWith("onboarded")
            val sheetOpen = answer.contains("sheet-open")
            if (onboarded && !sheetOpen) {
                Log.i("RamadanPlusApp", "first run: over (" + answer + "), the alarm question may be asked")
                maybeAskForExactAlarms()
            } else if (attempt < 12) {
                // The first-run can take a while: the sheet asks for a name, a city and notifications.
                // Six tries at ten seconds is a minute, which is longer than the sheet takes when a
                // person is actually filling it in.
                repairHandler.postDelayed({ askForExactAlarmsWhenTheFirstRunIsOver(attempt + 1) }, 10_000L)
            } else {
                Log.i("RamadanPlusApp", "first run: still not done after two minutes (" + answer + "), not asking about exact alarms")
            }
        }
    }

    /**
     * The page's own address, and the copy inside the APK, and nothing else.
     *
     * The offline copy answers from the site's own address (shouldInterceptRequest), so the live
     * origin covers both. The file:// form is here because a WebView that fell back to the bundled
     * file would otherwise be refused its own position.
     */
    /**
     * TEST ONLY: a position from Alexandria for the page's own `navigator.geolocation`.
     *
     * Installed at page start, before the site's scripts run, because `app.js` asks for the position
     * while it builds the timetable on the first open (`getPosition` at app.js:1025). It answers the
     * same way the platform does - the success callback with `coords.latitude/longitude` - so the
     * page cannot tell it apart from a real fix, and the only thing left to look at is what the page
     * does with a coordinate: 31.2001, 29.9187 is Alexandria, and the timetable there is
     * Fajr 05:21 · Dhuhr 11:58 · Isha 18:26.
     */
    private fun fakeGeoShim(): String = """
        (function(){
          try{
            var pos={coords:{latitude:31.2001,longitude:29.9187,accuracy:5,altitude:null,
              altitudeAccuracy:null,heading:null,speed:null},timestamp:Date.now()};
            function answer(ok,err,opt){setTimeout(function(){try{ok&&ok(pos);}catch(e){}},250);return 1;}
            var fake={getCurrentPosition:answer,watchPosition:answer,clearWatch:function(){}};
            var done=false;
            try{Object.defineProperty(navigator,'geolocation',{value:fake,configurable:true});done=true;}catch(e){}
            if(!done){try{Object.defineProperty(Navigator.prototype,'geolocation',
              {get:function(){return fake;},configurable:true});done=true;}catch(e){}}
            console.log('[RPTest] fake geolocation installed='+done+' at 31.2001,29.9187');
          }catch(e){console.log('[RPTest] fake geolocation failed: '+e);}
        })()
    """.trimIndent()

    private fun isOurOrigin(origin: String): Boolean {
        if (origin.isEmpty()) return false
        val siteHost = Uri.parse(START_URL).host ?: return false
        if (origin.contains(siteHost)) return true
        return origin.startsWith("file://") || origin.startsWith(LOCAL_SITE_PREFIX)
    }

    private fun hasLocationPermission(): Boolean {
        val coarse = checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        val fine = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        return coarse || fine
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray,
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        val granted = grantResults.isNotEmpty() &&
            grantResults.any { it == PackageManager.PERMISSION_GRANTED }
        if (requestCode == DOWNLOAD_PERMISSION_REQUEST) {
            val waiting = pendingDownload
            pendingDownload = null
            if (granted && waiting != null) enqueueDownload(waiting.first, waiting.second, waiting.third)
            return
        }
        if (requestCode != LOCATION_REQUEST) return
        // Retained either way: a refusal is an answer the page has to hear, or it waits forever.
        if (!granted) {
            getSharedPreferences("wrapper", MODE_PRIVATE).edit().putBoolean("locationRefused", true).apply()
        }
        Log.i("RamadanPlusApp", "geolocation: the person answered granted=" + granted)
        pendingGeolocation?.invoke(pendingGeolocationOrigin, granted, false)
        pendingGeolocation = null
        pendingGeolocationOrigin = null
    }

    /**
     * The downloads the app will start: https, and the site the app is a wrapper for.
     *
     * The Quran pages and the recitations live on that host, and nowhere else is asked for by the
     * page. A link the page renders that points elsewhere is a link, not a download.
     */
    private fun allowedDownload(url: String?): Boolean {
        val parsed = runCatching { java.net.URI(url ?: "") }.getOrNull() ?: return false
        if (!"https".equals(parsed.scheme, ignoreCase = true)) return false
        val host = parsed.host?.lowercase() ?: return false
        return host == "ramadan-plus.hmoo-al-king.workers.dev" ||
            host.endsWith(".hmoo-al-king.workers.dev")
    }

    private fun enqueueDownload(url: String, userAgent: String?, name: String) {
        val request = DownloadManager.Request(Uri.parse(url)).apply {
            setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name)
            if (userAgent != null) addRequestHeader("User-Agent", userAgent)
        }
        runCatching { (getSystemService(DOWNLOAD_SERVICE) as DownloadManager).enqueue(request) }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode == FILE_PICKER_REQUEST) {
            // Always answered, with null when the person backed out: a callback left unanswered
            // stops the page's file input from ever working again in that session.
            filePathCallback?.onReceiveValue(
                if (resultCode == RESULT_OK && data?.data != null) arrayOf(data.data!!) else null,
            )
            filePathCallback = null
            return
        }
        super.onActivityResult(requestCode, resultCode, data)
    }

    private fun openOutside(url: Uri): Boolean {
        return try {
            startActivity(Intent(Intent.ACTION_VIEW, url))
            true
        } catch (missing: Exception) {
            // No app on this phone can open it. Staying on the page is better than a crash.
            false
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (keyCode == KeyEvent.KEYCODE_BACK && handleBack()) return true
        return super.onKeyDown(keyCode, event)
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (!handleBack()) super.onBackPressed()
    }

    /**
     * Back, in the order that matches what the page can actually do.
     *
     * The page keeps its own history - `showScreen` pushes a state and its `popstate` handler restores
     * both the screen and the Quran view inside it - so the page's own back is the only thing that can
     * leave a surah and land on the surah list. The WebView's history does not follow that pushState
     * (the device run measured canGoBack() false while the page sat three entries deep), so the page is
     * asked first, and the wrapper's own screen stack is the fallback for a page with no history left.
     */
    private fun handleBack(): Boolean {
        val web = webView.canGoBack()
        Log.i("RamadanPlusApp", "back: canGoBack=" + web + " stack=" + screenStack.joinToString(">"))
        if (web) {
            webView.goBack()
            return true
        }
        // The deepest thing first: a surah open inside the Quran screen is a view, not a screen, and
        // the device run showed the page's own history.back() leaving it open. The page has its own
        // back button for exactly this, so it is clicked rather than the state being rewritten from
        // outside - the page then closes whatever else it keeps open with the mushaf.
        webView.evaluateJavascript(MUSHAF_BACK_SCRIPT) { value ->
            val closed = (value ?: "").replace("\"", "")
            Log.i("RamadanPlusApp", "back: mushaf answered " + closed)
            if (closed.contains("closed")) return@evaluateJavascript
            webView.evaluateJavascript(PAGE_BACK_SCRIPT) { answer ->
                val page = (answer ?: "").replace("\"", "")
                Log.i("RamadanPlusApp", "back: the page answered " + page)
                if (!page.contains("page")) {
                    val previous = previousScreen()
                    if (previous != null) {
                        webView.evaluateJavascript(
                            "try{showScreen(" + org.json.JSONObject.quote(previous) + ");}catch(e){}",
                            null,
                        )
                        Log.i("RamadanPlusApp", "back: asked the page for " + previous)
                    } else {
                        finish()
                    }
                }
            }
        }
        return true
    }

    /** The screen the page was on before this one, or null when there is nowhere left to go. */
    private fun previousScreen(): String? {
        synchronized(screenStack) {
            if (screenStack.size < 2) return null
            screenStack.removeLast()
            return screenStack.lastOrNull()
        }
    }

    /** Called from the page on every screen change: the wrapper keeps the stack the WebView does not. */
    fun noteScreen(name: String) {
        synchronized(screenStack) {
            if (screenStack.lastOrNull() == name) return
            screenStack.addLast(name)
            while (screenStack.size > 20) screenStack.removeFirst()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        webView.saveState(outState)
    }

    override fun onDestroy() {
        timesPoll.removeCallbacksAndMessages(null)
        webView.destroy()
        super.onDestroy()
    }
}
