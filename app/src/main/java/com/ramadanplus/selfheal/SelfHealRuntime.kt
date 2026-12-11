package com.ramadanplus.selfheal

import android.content.Context
import android.os.Build
import android.util.Log
import com.ramadanplus.core.selfheal.CacheSurface
import com.ramadanplus.core.selfheal.CrashReport
import com.ramadanplus.core.selfheal.FileIncidentStore
import com.ramadanplus.core.selfheal.HealMonitor
import com.ramadanplus.core.selfheal.HealPermissions
import com.ramadanplus.core.selfheal.HealScope
import com.ramadanplus.core.selfheal.HealthReport
import com.ramadanplus.core.selfheal.HealthRunner
import com.ramadanplus.core.selfheal.IncidentBacklogCheck
import com.ramadanplus.core.selfheal.MonitorCheck
import com.ramadanplus.core.selfheal.NotificationSurface
import com.ramadanplus.core.selfheal.RamadanSelfHeal
import com.ramadanplus.core.selfheal.SelfHealEngine
import com.ramadanplus.prayer.AdhanNotifier
import java.io.File

/**
 * The self-heal layer as the app runs it.
 *
 * Two things happen here and nothing else: every uncaught exception is recorded before the process
 * dies, and the repairs for anything already recorded run when the app next starts. A crash cannot
 * be repaired inside the handler - the process is already on its way out - so the incident is
 * written to disk synchronously and picked up by the next launch. That is why the store is a file
 * and not a map.
 *
 * The permission granted here is [HealScope.USER], which is what the registered repairs need. It is
 * not [HealScope.ADMIN]: nothing in this layer can reach an action that was not registered in
 * `:core:selfheal`, and a repair whose verification fails is escalated to a developer instead of
 * being retried until it looks fixed.
 */
object SelfHealRuntime {

    private const val TAG = "RamadanSelfHeal"
    private const val MAX_STEPS_PER_START = 6

    @Volatile
    private var installed = false

    @Volatile
    private var cached: SelfHealEngine? = null

    @Volatile
    private var cachedMonitor: HealMonitor? = null

    @Volatile
    private var cachedStore: FileIncidentStore? = null

    /**
     * The one layer this process runs. It is cached on purpose: the monitor is the record of what
     * this process has already failed at and fixed, and a fresh monitor per call would always read
     * as zero errors, which is the most misleading number a health check can show. Exposed so a
     * device test can drive the same layer the app uses.
     */
    fun engineFor(context: Context): SelfHealEngine {
        cached?.let { return it }
        synchronized(this) {
            cached?.let { return it }
            val app = context.applicationContext
            val monitor = HealMonitor()
            val store = FileIncidentStore(File(app.filesDir, "selfheal/incidents.tsv"))
            val engine = RamadanSelfHeal.build(
                notification = AndroidNotifications(app),
                cache = AppCache(app),
                store = store,
                monitor = monitor,
            )
            cachedMonitor = monitor
            cachedStore = store
            cached = engine
            return engine
        }
    }

    /**
     * What the layer knows about its own state, for a screen to show rather than for the layer to
     * act on. `ClockSkewCheck` is not in this list: the app does not yet keep the server's clock
     * reading anywhere this layer can read, and a check that can only ever answer "unknown" is
     * noise. It is in the module, tested, waiting for that source.
     */
    fun healthReport(context: Context): HealthReport {
        engineFor(context)
        val monitor = cachedMonitor ?: return HealthReport(emptyList())
        val store = cachedStore ?: return HealthReport(emptyList())
        return HealthRunner(listOf(MonitorCheck(monitor), IncidentBacklogCheck(store))).run()
    }

    /**
     * The incident store this process writes to, for the reporter that drains what could not be
     * repaired. Same file, same instance: a report about an incident the layer has not written yet
     * would be a report about nothing.
     */
    fun storeFor(context: Context): FileIncidentStore? {
        engineFor(context)
        return cachedStore
    }

    /** Idempotent: the second call does nothing, so a second Activity cannot install a second handler. */
    fun install(context: Context) {
        if (installed) return
        installed = true
        val app = context.applicationContext
        val engine = engineFor(app)
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, failure ->
            try {
                val report = reportOf(app, failure)
                val incident = engine.ingest(report)
                Log.w(TAG, "recorded ${incident.fingerprint.take(8)} ${report.exceptionType}: ${report.topFrame}")
            } catch (broken: Throwable) {
                // Recording must never change what the app does with a crash it cannot record.
                Log.w(TAG, "could not record the crash: ${broken.javaClass.simpleName}: ${broken.message}")
            }
            previous?.uncaughtException(thread, failure)
        }
        runRepairs(engine)
    }

    /** Runs whatever the last process left behind. Safe to call on every start. */
    fun runRepairsNow(context: Context) = runRepairs(engineFor(context))

    private fun runRepairs(engine: SelfHealEngine) {
        try {
            engine.drain(HealPermissions.of(HealScope.USER), maxSteps = MAX_STEPS_PER_START).forEach { tick ->
                Log.i(TAG, "${tick.stage} ${tick.fingerprint.take(8)} -> ${tick.status}: ${tick.detail}")
            }
        } catch (broken: Throwable) {
            Log.w(TAG, "the repair loop stopped: ${broken.javaClass.simpleName}: ${broken.message}")
        }
    }

    /**
     * What the layer is told about a failure. The exception's own type and message only - never a
     * screen's content, a token or a message body - plus the first frame inside this app, because
     * that is what makes two crashes of the same bug share a fingerprint.
     */
    private fun reportOf(context: Context, failure: Throwable): CrashReport {
        val frame = failure.stackTrace.firstOrNull { it.className.startsWith("com.ramadanplus") }
            ?: failure.stackTrace.firstOrNull()
        return CrashReport(
            exceptionType = failure.javaClass.name,
            message = failure.message ?: "",
            topFrame = frame?.let { "${it.className}.${it.methodName}" }.orEmpty(),
            appVersion = appVersion(context),
            at = System.currentTimeMillis(),
            device = "${Build.MANUFACTURER} ${Build.MODEL} / API ${Build.VERSION.SDK_INT}",
        )
    }

    private fun appVersion(context: Context): String = try {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: ""
    } catch (missing: Exception) {
        ""
    }

    private class AndroidNotifications(private val context: Context) : NotificationSurface {

        override fun channelExists(id: String): Boolean = AdhanNotifier.channelExists(context, id)

        /**
         * The app owns exactly two channels, both created by [AdhanNotifier.ensureChannels]. A
         * crash that names any other channel cannot be repaired by creating channels the app does
         * not own, so the verification after this fails and the incident is escalated.
         */
        override fun ensureChannel(id: String) {
            AdhanNotifier.ensureChannels(context)
        }
    }

    /**
     * Clearing the cache is the repair; the verification is that the cache directory still works
     * afterwards, because a cache that cannot be written is a different, worse bug than a corrupt
     * file and must not be reported as fixed.
     */
    private class AppCache(private val context: Context) : CacheSurface {

        override fun readable(): Boolean = runCatching {
            val probe = File(context.cacheDir, ".selfheal-probe")
            probe.writeText("ok")
            val text = probe.readText()
            probe.delete()
            text == "ok"
        }.getOrDefault(false)

        override fun clear() {
            context.cacheDir?.listFiles()?.forEach { it.deleteRecursively() }
        }
    }
}
