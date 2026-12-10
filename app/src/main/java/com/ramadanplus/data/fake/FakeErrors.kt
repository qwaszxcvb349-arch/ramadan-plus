package com.ramadanplus.data.fake

import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult

internal fun unauthorized(): DataResult<Nothing> =
    DataResult.Failure(DataError.Unauthorized("no session in the in-memory backend"))

internal fun notFound(what: String): DataResult<Nothing> =
    DataResult.Failure(DataError.NotFound("$what does not exist, or you may not see it"))

internal fun forbidden(what: String): DataResult<Nothing> =
    DataResult.Failure(DataError.Forbidden(what))

internal fun validation(reason: String): DataResult<Nothing> =
    DataResult.Failure(DataError.Validation(reason))

internal fun conflict(reason: String): DataResult<Nothing> =
    DataResult.Failure(DataError.Conflict(reason))
