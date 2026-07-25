package com.blueplanet.app.core

import org.junit.Assert.assertEquals
import org.junit.Test

class ResultTest {

    @Test
    fun `onSuccess runs action with data when Success`() {
        val result: Result<Int> = Result.Success(42)
        var captured = 0

        result.onSuccess { captured = it }

        assertEquals(42, captured)
    }

    @Test
    fun `onSuccess does not run action when Failure`() {
        val result: Result<Int> = Result.Failure(IllegalStateException("boom"))
        var captured = -1

        result.onSuccess { captured = it }

        assertEquals(-1, captured)
    }

    @Test
    fun `onFailure runs action with error when Failure`() {
        val error = IllegalStateException("boom")
        val result: Result<Int> = Result.Failure(error)
        var captured: Throwable? = null

        result.onFailure { captured = it }

        assertEquals(error, captured)
    }
}
