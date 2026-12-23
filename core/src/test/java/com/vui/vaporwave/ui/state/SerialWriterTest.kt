package com.vui.vaporwave.ui.state

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SerialWriterTest {
    @Test
    fun writesFinishInTheOrderTheyWereRequestedEvenWhenAnEarlierOneIsSlower() =
        runTest {
            val writer = SerialWriter(this)
            val finished = mutableListOf<String>()

            writer.write {
                delay(100)
                finished += "slow first"
            }
            writer.write { finished += "quick second" }
            advanceUntilIdle()

            assertEquals(listOf("slow first", "quick second"), finished)
        }

    @Test
    fun aCancelledWriteReleasesTheLockForTheNextWrite() =
        runTest {
            val finished = mutableListOf<String>()
            val writer = SerialWriter(this)
            writer.write { throw CancellationException("cancelled write") }
            writer.write { finished += "next" }
            advanceUntilIdle()
            assertEquals(listOf("next"), finished)
        }

    @Test
    fun aWriteThatFailsDoesNotStopTheOnesAfterIt() =
        runTest {
            val finished = mutableListOf<String>()
            val failures = mutableListOf<Exception>()
            val error = IllegalStateException("disk full")
            val writer = SerialWriter(this, onFailure = { failures += it })

            writer.write { throw error }
            writer.write { finished += "next" }
            advanceUntilIdle()

            assertEquals(listOf("next"), finished)
            assertSame(error, failures.single())
        }
}
