package com.ramadanplus.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DataResultTest {

    @Test
    fun `map keeps a failure as it was`() {
        val failure = DataResult.Failure(DataError.NotFound("gone"))
        val mapped = failure.map { value: String -> value.length }
        assertTrue(mapped is DataResult.Failure)
        assertEquals("not_found", (mapped as DataResult.Failure).error.code)
        assertNull(failure.valueOrNull())
    }

    @Test
    fun `map transforms a success`() {
        val mapped = DataResult.Success(21).map { it * 2 }
        assertEquals(42, mapped.valueOrNull())
    }

    @Test
    fun `onFailure sees the error and returns the same result`() {
        var seen: DataError? = null
        val result = DataResult.Failure(DataError.Conflict("taken")).onFailure { seen = it }
        assertEquals("conflict", seen?.code)
        assertTrue(result.isFailure)
    }

    @Test
    fun `getOrElse falls back only on failure`() {
        assertEquals(7, DataResult.Success(7).getOrElse { -1 })
        assertEquals(-1, DataResult.Failure(DataError.Transport("offline")).getOrElse { -1 })
    }

    @Test
    fun `a failure never carries a value`() {
        val failure: DataResult<String> = DataError.Malformed("bad json").asFailure()
        assertNull(failure.valueOrNull())
        assertEquals("malformed", failure.errorOrNull()?.code)
    }
}
