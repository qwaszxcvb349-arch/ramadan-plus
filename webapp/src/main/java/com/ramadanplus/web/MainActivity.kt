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

    /** The page asked for the position before Android had been asked for the permission. */
    private var pendingGeolocation: GeolocationPermissions.Callback? = null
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

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = FrameLayout(this)
        webView = WebView(this)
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
            // One marker in the user agent, so the page can tell it is inside the app if it ever
            // needs to. Nothing else about the agent is changed: a site that sniffs for Chrome
            // should still see Chrome.
            userAgentString = userAgentString + " RamadanPlusApp/1.0"
        }

        // A backup download is a real file the person keeps. Handing it to Android's download
        // manager is what makes «نزّل نسخة احتياطية» mean something inside the app.
        webView.setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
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
                view.evaluateJavascript("document.title") { title ->
                    Log.i("RamadanPlusApp", "page-finished url=" + url + " title=" + title)
                }
                // The page computes the five times for the city it picked; the app does not compute
                // them again. Reading them is what lets an exact alarm carry the adhan when the page
                // is not running.
                view.evaluateJavascript(
                    "(function(){try{return JSON.stringify(window.state && window.state.times || null)}catch(e){return 'null'}})()",
                ) { json ->
                    takeOverAdhan(view, json)
                }
            }

            override fun shouldOverrideUrlLoading(
                view: WebView,
                request: WebResourceRequest,
            ): Boolean {
                val url = request.url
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
                if (!retriedFirstLoad) {
                    retriedFirstLoad = true
                    view.postDelayed({ view.loadUrl(START_URL) }, 1500)
                    return
                }
                view.loadUrl(OFFLINE_PAGE)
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
                if (hasLocationPermission()) {
                    callback.invoke(origin, true, false)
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
            AdhanScheduler.scheduleIn(this, inSeconds, "Test")
            Log.i("RamadanPlusApp", "adhan: test alarm scheduled in " + inSeconds + "s")
        }

        if (savedInstanceState != null) {
            webView.restoreState(savedInstanceState)
        } else {
            webView.loadUrl(START_URL)
        }
    }

    /**
     * Reads the page's own prayer times, schedules an exact alarm for each, and only then tells the
     * page to stop making a sound of its own.
     *
     * The order matters: `handlesAdhan` is set last, so a build that fails to schedule never leaves
     * the person with neither the page's adhan nor the app's.
     */
    private fun takeOverAdhan(view: WebView, timesJson: String?) {
        // evaluateJavascript hands back a JSON string literal, so the inner JSON has to be read out
        // of it properly rather than by trimming quotes.
        val raw = runCatching {
            org.json.JSONTokener(timesJson ?: "null").nextValue() as? String
        }.getOrNull()
        if (raw.isNullOrBlank() || raw == "null") {
            Log.i("RamadanPlusApp", "adhan: the page has no times yet")
            return
        }
        val times = runCatching {
            val json = org.json.JSONObject(raw)
            val map = LinkedHashMap<String, Double>()
            json.keys().forEach { key ->
                val value = json.optDouble(key, Double.NaN)
                if (!value.isNaN()) map[key] = value
            }
            map
        }.getOrNull()
        if (times.isNullOrEmpty()) {
            Log.i("RamadanPlusApp", "adhan: could not read the times from " + raw.take(120))
            return
        }
        AdhanTimesStore.save(this, times)
        val scheduled = AdhanScheduler.scheduleToday(this, times)
        Log.i("RamadanPlusApp", "adhan: scheduled=" + scheduled + " from " + times)
        if (scheduled > 0) {
            // The page stops here, on purpose: two adhans, one late and one exact, is worse than one.
            view.evaluateJavascript(
                "window.RamadanApp = Object.assign(window.RamadanApp || {}, {isApp: true, handlesAdhan: true});",
                null,
            )
        }
        askForThePermissionsTheAdhanNeeds()
    }

    /**
     * The two permissions an adhan needs, asked in Arabic and with the reason said first.
     *
     * Android 12 moved exact alarms behind their own switch, and Android 13 put notifications behind
     * a prompt. Without both, an alarm either arrives late or arrives silently - and a person would
     * find that out at Fajr, which is the worst possible moment to learn it.
     */
    private fun askForThePermissionsTheAdhanNeeds() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), NOTIFICATION_REQUEST)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val alarms = getSystemService(android.app.AlarmManager::class.java)
            if (alarms != null && !alarms.canScheduleExactAlarms()) {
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
        pendingGeolocation?.invoke(pendingGeolocationOrigin, granted, false)
        pendingGeolocation = null
        pendingGeolocationOrigin = null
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
        if (keyCode == KeyEvent.KEYCODE_BACK && webView.canGoBack()) {
            webView.goBack()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        webView.saveState(outState)
    }

    override fun onDestroy() {
        webView.destroy()
        super.onDestroy()
    }
}
