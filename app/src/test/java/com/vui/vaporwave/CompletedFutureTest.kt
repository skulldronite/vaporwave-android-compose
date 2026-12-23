package com.vui.vaporwave

import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Future

class CompletedFutureTest {
    @Test
    fun anUnfinishedFutureIsNeverRead() {
        val future = CompletableFuture<String>()
        assertNull(future.completedResult())
    }

    @Test
    fun completedValuesAreReturned() {
        assertEquals("ready", CompletableFuture.completedFuture("ready").completedResult()?.getOrThrow())
    }

    @Test
    fun failedFuturesRetainTheirOriginalCause() {
        val error = IllegalStateException("failed")
        val future = CompletableFuture<String>()
        future.completeExceptionally(error)
        assertSame(error, future.completedResult()?.exceptionOrNull())
    }

    @Test
    fun cancellationIsAFailedResult() {
        val future = CompletableFuture<String>()
        future.cancel(false)
        assertTrue(future.completedResult()?.isFailure == true)
    }

    @Test
    fun interruptionPreservesTheFlagAndTheCause() {
        val future = mockk<Future<String>>()
        val error = InterruptedException("interrupted")
        every { future.isDone } returns true
        every { future.get() } throws error
        assertFalse(Thread.currentThread().isInterrupted)
        try {
            assertSame(error, future.completedResult()?.exceptionOrNull())
            assertTrue(Thread.currentThread().isInterrupted)
        } finally {
            Thread.interrupted()
        }
    }
}
