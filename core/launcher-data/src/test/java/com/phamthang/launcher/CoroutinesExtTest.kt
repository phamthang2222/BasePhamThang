package com.phamthang.launcher

import com.phamthang.launcher.common.suspendRunCatching
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException

class CoroutinesExtTest {

    @Test
    fun suspendRunCatching_returnsSuccessForNormalValue() = runTest {
        val result = suspendRunCatching { 42 }
        assertTrue(result.isSuccess)
        assertEquals(42, result.getOrNull())
    }

    @Test
    fun suspendRunCatching_wrapsExceptionInFailure() = runTest {
        val error = IOException("boom")
        val result = suspendRunCatching<Int> { throw error }
        assertTrue(result.isFailure)
        assertSame(error, result.exceptionOrNull())
    }

    @Test
    fun suspendRunCatching_rethrowsCancellationException() = runTest {
        val cancellation = CancellationException("cancelled")
        try {
            suspendRunCatching<Unit> { throw cancellation }
            fail("Expected CancellationException to be rethrown")
        } catch (e: CancellationException) {
            assertSame(cancellation, e)
        }
    }
}
