package com.nedhuo.customtv.domain.model

import org.junit.Assert.*
import org.junit.Test

/**
 * Unit tests for Result class
 */
class ResultTest {

    @Test
    fun `Success isSuccess returns true`() {
        val result: Result<String> = Result.success("data")
        assertTrue(result.isSuccess)
        assertFalse(result.isError)
        assertFalse(result.isLoading)
    }

    @Test
    fun `Error isError returns true`() {
        val result: Result<String> = Result.error(Exception("error"))
        assertFalse(result.isSuccess)
        assertTrue(result.isError)
        assertFalse(result.isLoading)
    }

    @Test
    fun `Loading isLoading returns true`() {
        val result: Result<String> = Result.loading()
        assertFalse(result.isSuccess)
        assertFalse(result.isError)
        assertTrue(result.isLoading)
    }

    @Test
    fun `getOrNull returns data for Success`() {
        val result: Result<String> = Result.success("test data")
        assertEquals("test data", result.getOrNull())
    }

    @Test
    fun `getOrNull returns null for Error`() {
        val result: Result<String> = Result.error(Exception("error"))
        assertNull(result.getOrNull())
    }

    @Test
    fun `getOrNull returns null for Loading`() {
        val result: Result<String> = Result.loading()
        assertNull(result.getOrNull())
    }

    @Test
    fun `exceptionOrNull returns exception for Error`() {
        val exception = Exception("test error")
        val result: Result<String> = Result.error(exception)
        assertEquals(exception, result.exceptionOrNull())
    }

    @Test
    fun `exceptionOrNull returns null for Success`() {
        val result: Result<String> = Result.success("data")
        assertNull(result.exceptionOrNull())
    }

    @Test
    fun `map transforms Success data`() {
        val result: Result<Int> = Result.success(5)
        val mapped = result.map { it * 2 }
        assertEquals(10, mapped.getOrNull())
    }

    @Test
    fun `map preserves Error`() {
        val exception = Exception("error")
        val result: Result<Int> = Result.error(exception)
        val mapped = result.map { it * 2 }
        assertTrue(mapped.isError)
        assertEquals(exception, mapped.exceptionOrNull())
    }

    @Test
    fun `onSuccess executes for Success`() {
        var executed = false
        val result: Result<String> = Result.success("data")
        result.onSuccess { executed = true }
        assertTrue(executed)
    }

    @Test
    fun `onSuccess does not execute for Error`() {
        var executed = false
        val result: Result<String> = Result.error(Exception())
        result.onSuccess { executed = true }
        assertFalse(executed)
    }

    @Test
    fun `onError executes for Error`() {
        var executed = false
        val result: Result<String> = Result.error(Exception("error"))
        result.onError { executed = true }
        assertTrue(executed)
    }

    @Test
    fun `onError does not execute for Success`() {
        var executed = false
        val result: Result<String> = Result.success("data")
        result.onError { executed = true }
        assertFalse(executed)
    }
}

/**
 * Unit tests for UiState class
 */
class UiStateTest {

    @Test
    fun `Idle isIdle returns true`() {
        val state: UiState<String> = UiState.Idle
        assertTrue(state.isIdle)
        assertFalse(state.isLoading)
        assertFalse(state.isSuccess)
        assertFalse(state.isError)
    }

    @Test
    fun `Loading isLoading returns true`() {
        val state: UiState<String> = UiState.Loading
        assertFalse(state.isIdle)
        assertTrue(state.isLoading)
        assertFalse(state.isSuccess)
        assertFalse(state.isError)
    }

    @Test
    fun `Success isSuccess returns true`() {
        val state: UiState<String> = UiState.Success("data")
        assertFalse(state.isIdle)
        assertFalse(state.isLoading)
        assertTrue(state.isSuccess)
        assertFalse(state.isError)
    }

    @Test
    fun `Error isError returns true`() {
        val state: UiState<String> = UiState.Error("error message")
        assertFalse(state.isIdle)
        assertFalse(state.isLoading)
        assertFalse(state.isSuccess)
        assertTrue(state.isError)
    }

    @Test
    fun `Success getOrNull returns data`() {
        val state: UiState<String> = UiState.Success("test data")
        assertEquals("test data", state.getOrNull())
    }

    @Test
    fun `Error getOrNull returns null`() {
        val state: UiState<String> = UiState.Error("error")
        assertNull(state.getOrNull())
    }
}
