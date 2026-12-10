package com.ramadanplus.data

/** Fails the test with the error code when a call that should have worked did not. */
internal fun <T> DataResult<T>.value(): T = when (this) {
    is DataResult.Success -> value
    is DataResult.Failure -> throw AssertionError("expected success, got ${error.code}: ${error.message}")
}

/** The error code of a call that should have failed. */
internal fun DataResult<*>.errorCode(): String = when (this) {
    is DataResult.Failure -> error.code
    is DataResult.Success -> throw AssertionError("expected a failure, got success")
}

internal fun DataResult<*>.error(): DataError = when (this) {
    is DataResult.Failure -> error
    is DataResult.Success -> throw AssertionError("expected a failure, got success")
}
