package com.ramadanplus.data.api

import com.ramadanplus.core.selfheal.IncidentReport
import com.ramadanplus.data.DataResult

/**
 * The self-heal layer's one endpoint: an incident the layer could not repair on the phone.
 *
 * The body carries the fingerprint, the exception's own words (truncated to 300 characters by
 * `Escalations`), the top app frame, the app version and the device model. It carries no token, no
 * account id, no message body and no location, because none of those exist in the report it is given.
 *
 * A report for an incident the phone has since marked fixed reopens it on the server. That is
 * intended: the server is the record of what has been seen in the field, and the phone's later local
 * state is not evidence that the bug is gone everywhere.
 */
interface SelfHealApi {

    /** `POST /self-heal/incidents`. Needs a session; 401 when there is none. */
    suspend fun reportIncident(report: IncidentReport): DataResult<Unit>
}
