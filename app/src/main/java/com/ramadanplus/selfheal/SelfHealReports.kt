package com.ramadanplus.selfheal

import android.content.Context
import com.ramadanplus.core.selfheal.Escalations
import com.ramadanplus.core.selfheal.IncidentReport
import com.ramadanplus.core.selfheal.IncidentStore
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.SelfHealApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Drains the incidents this phone could not repair to the server, once per start.
 *
 * Three rules, and the third is the one people notice:
 *
 * 1. Only escalated incidents travel. A repaired one is not a developer's problem.
 * 2. A report is remembered as sent only when the server took it, so a phone that was offline at
 *    start tries again next time instead of dropping the report.
 * 3. Nothing here ever reaches the person. No dialog, no snackbar, no error text - a self-healing
 *    layer that interrupts someone to complain about itself is worse than one that stays quiet, and
 *    a phone with no connection is the normal case, not an error worth showing.
 */
object SelfHealReports {

    private const val PREFS = "selfheal_reports"
    private const val KEY_SENT = "sent_fingerprints"

    /** Called once per start, off the main thread. */
    suspend fun drainOnStart(context: Context, api: SelfHealApi) {
        val app = context.applicationContext
        withContext(Dispatchers.IO) {
            runCatching {
                val store = SelfHealRuntime.storeFor(app) ?: return@runCatching
                val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                val alreadySent = prefs.getStringSet(KEY_SENT, emptySet()).orEmpty().toSet()
                val accepted = drain(
                    store = store,
                    alreadySent = alreadySent,
                    send = { report -> api.reportIncident(report) is DataResult.Success },
                )
                if (accepted != alreadySent) {
                    prefs.edit().putStringSet(KEY_SENT, accepted).apply()
                }
            }.onFailure {
                // Silent by design: the person has nothing to do about this and cannot act on it.
            }
        }
    }

    /**
     * The part a test can drive: sends what is pending and returns everything the server has now
     * taken, which is what the caller persists.
     */
    suspend fun drain(
        store: IncidentStore,
        alreadySent: Set<String>,
        send: suspend (IncidentReport) -> Boolean,
    ): Set<String> {
        val pending = Escalations.pending(store, alreadySent)
        if (pending.isEmpty()) return alreadySent
        val accepted = alreadySent.toMutableSet()
        for (report in pending) {
            val taken = runCatching { send(report) }.getOrDefault(false)
            if (!taken) break
            accepted += report.fingerprint
        }
        return accepted
    }
}
