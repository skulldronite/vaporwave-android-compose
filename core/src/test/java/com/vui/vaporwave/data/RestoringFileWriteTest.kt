package com.vui.vaporwave.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class RestoringFileWriteTest {
    private val original = byteArrayOf(1, 2, 3)
    private val rewritten = byteArrayOf(4, 5)

    @Test
    fun aSuccessfulReplacementDoesNotRestoreTheOldBytes() {
        val writes = mutableListOf<ByteArray>()
        assertTrue(
            writeRestoringOnFailure(original, rewritten) {
                writes += it
                true
            },
        )
        assertEquals(1, writes.size)
        assertSame(rewritten, writes.single())
    }

    @Test
    fun failureToOpenDoesNotAttemptAnotherWrite() {
        var writes = 0
        assertFalse(
            writeRestoringOnFailure(original, rewritten) {
                writes++
                false
            },
        )
        assertEquals(1, writes)
    }

    @Test
    fun successfulRestorationStillReportsTheOriginalSaveFailure() {
        val failure = IOException("partial write")
        val writes = mutableListOf<ByteArray>()
        val error =
            assertThrows(IOException::class.java) {
                writeRestoringOnFailure(original, rewritten) {
                    writes += it
                    if (writes.size == 1) throw failure
                    true
                }
            }
        assertSame(failure, error)
        assertSame(original, writes.last())
    }

    @Test
    fun aRollbackIoFailureRetainsBothCauses() {
        val restoreFailure = IOException("device unavailable")
        assertRollbackFailure(restoreFailure)
    }

    @Test
    fun revokedPermissionDuringRollbackIsReportedAsAnUnrestoredFile() {
        val restoreFailure = SecurityException("grant revoked")
        assertRollbackFailure(restoreFailure)
    }

    @Test
    fun failureToReopenForRollbackIsExplicit() {
        val failure = IOException("partial write")
        var writes = 0
        val error =
            assertThrows(IOException::class.java) {
                writeRestoringOnFailure(original, rewritten) {
                    if (writes++ == 0) throw failure
                    false
                }
            }
        assertSame(failure, error.cause)
        assertTrue(error.message.orEmpty().contains("could not be restored"))
        assertTrue(error.suppressed.single() is IOException)
    }

    private fun assertRollbackFailure(restoreFailure: Exception) {
        val failure = IOException("partial write")
        var writes = 0
        val error =
            assertThrows(IOException::class.java) {
                writeRestoringOnFailure(original, rewritten) {
                    if (writes++ == 0) throw failure
                    throw restoreFailure
                }
            }
        assertSame(failure, error.cause)
        assertSame(restoreFailure, error.suppressed.single())
        assertTrue(error.message.orEmpty().contains("could not be restored"))
    }
}
