package com.vui.vaporwave

import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException

class MediaAccessTest {
    @Test
    fun aSuccessfulPlatformCallReturnsItsValue() {
        assertEquals("artwork", mediaAccess("test") { "artwork" }.getOrThrow())
    }

    @Test
    fun anIoFailureRetainsItsOriginalCause() {
        val error = IOException("provider disconnected")
        assertSame(error, mediaAccess("test") { throw error }.exceptionOrNull())
    }

    @Test
    fun aVendorRuntimeFailureRetainsItsOriginalCause() {
        val error = IllegalStateException("codec unavailable")
        assertSame(error, mediaAccess("test") { throw error }.exceptionOrNull())
    }

    @Test
    fun cancellationIsNeverTurnedIntoAMediaFallback() {
        val error = CancellationException("request replaced")
        val thrown = assertThrows(CancellationException::class.java) { mediaAccess("test") { throw error } }
        assertSame(error, thrown)
    }

    @Test
    fun anAllocationErrorIsNeverHiddenByTheProviderBoundary() {
        val error = OutOfMemoryError("image")
        val thrown = assertThrows(OutOfMemoryError::class.java) { mediaAccess("test") { throw error } }
        assertSame(error, thrown)
    }
}
