package com.ramadanplus.data.fake

import com.ramadanplus.core.selfheal.IncidentReport
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.SelfHealApi

/**
 * The incident endpoint, in memory.
 *
 * It records what was sent so a test can assert the body, and it can be told to refuse, because the
 * behaviour that matters most here is what the app does when the server will not take a report.
 */
internal class InMemorySelfHealApi(private val backend: InMemoryBackend) : SelfHealApi {

    /** Set to false to make the next reports fail, the way a phone with no connection would. */
    var accept: Boolean = true

    override suspend fun reportIncident(report: IncidentReport): DataResult<Unit> =
        synchronized(backend.lock) {
            backend.meOrNull() ?: return@synchronized unauthorized()
            if (!accept) return@synchronized DataResult.Failure(
                com.ramadanplus.data.DataError.Transport("offline"),
            )
            backend.reportedIncidents += report
            DataResult.Success(Unit)
        }
}
