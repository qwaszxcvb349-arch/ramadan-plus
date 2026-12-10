package com.ramadanplus.data

/**
 * The result of one call into the data layer.
 *
 * A failure is a value, not an exception: every screen has to decide what to show when the
 * network is down, the token expired or the server refused, and a sealed result puts that
 * decision in the type instead of hiding it in a catch block.
 */
sealed interface DataResult<out T> {
    data class Success<out T>(val value: T) : DataResult<T>
    data class Failure(val error: DataError) : DataResult<Nothing>
}

val DataResult<*>.isSuccess: Boolean get() = this is DataResult.Success

val DataResult<*>.isFailure: Boolean get() = this is DataResult.Failure

fun <T> DataResult<T>.valueOrNull(): T? = when (this) {
    is DataResult.Success -> value
    is DataResult.Failure -> null
}

fun DataResult<*>.errorOrNull(): DataError? = (this as? DataResult.Failure)?.error

fun <T, R> DataResult<T>.map(transform: (T) -> R): DataResult<R> = when (this) {
    is DataResult.Success -> DataResult.Success(transform(value))
    is DataResult.Failure -> this
}

fun <T, R> DataResult<T>.flatMap(transform: (T) -> DataResult<R>): DataResult<R> = when (this) {
    is DataResult.Success -> transform(value)
    is DataResult.Failure -> this
}

fun <T> DataResult<T>.onFailure(action: (DataError) -> Unit): DataResult<T> {
    if (this is DataResult.Failure) action(error)
    return this
}

fun <T> DataResult<T>.getOrElse(fallback: (DataError) -> T): T = when (this) {
    is DataResult.Success -> value
    is DataResult.Failure -> fallback(error)
}

/** Wraps a plain value, for code that has nothing to fail with. */
fun <T> T.asSuccess(): DataResult<T> = DataResult.Success(this)

/** Wraps a failure, for code that has no value to return. */
fun DataError.asFailure(): DataResult<Nothing> = DataResult.Failure(this)
