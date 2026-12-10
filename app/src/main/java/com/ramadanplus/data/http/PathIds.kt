package com.ramadanplus.data.http

import com.ramadanplus.data.DataError

/**
 * Ids are opaque strings (ULID-style) and go straight into a path. A blank id or one carrying a
 * path separator is a caller bug, and it is reported as `validation_failed` before a request is
 * built rather than sent to the server as a malformed URL.
 */
internal fun badPathId(value: String, what: String): DataError? = when {
    value.isBlank() -> DataError.Validation("$what is required")
    value.contains('/') || value.contains('?') || value.contains('#') ->
        DataError.Validation("$what is not a valid id")
    else -> null
}
