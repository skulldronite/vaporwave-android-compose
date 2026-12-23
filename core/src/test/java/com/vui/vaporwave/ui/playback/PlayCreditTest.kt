package com.vui.vaporwave.ui.playback

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PlayCreditTest {
    @Test
    fun thresholdIsTwentySecondsOrHalfOfAShortTrack() {
        assertEquals(20_000L, playCreditThresholdMs(0L))
        assertEquals(20_000L, playCreditThresholdMs(180_000L))
        assertEquals(20_000L, playCreditThresholdMs(40_000L))
        assertEquals(7_500L, playCreditThresholdMs(15_000L))
        assertEquals(1_000L, playCreditThresholdMs(500L))
    }

    @Test
    fun aTrackIsCreditedAfterTwentySecondsOfPlaying() =
        runTest {
            val credited = mutableListOf<Long>()
            val credit =
                PlayCredit(
                    backgroundScope,
                    MutableStateFlow(true),
                    { 180_000L },
                    clockMs = { testScheduler.currentTime },
                ) {
                    credited +=
                        it
                }

            credit.start(7L, restart = true)
            advanceTimeBy(19_500L)
            assertEquals(emptyList<Long>(), credited)
            advanceTimeBy(1_500L)
            assertEquals(listOf(7L), credited)
        }

    @Test
    fun timeSpentPausedDoesNotCount() =
        runTest {
            val playing = MutableStateFlow(false)
            val credited = mutableListOf<Long>()
            val credit =
                PlayCredit(backgroundScope, playing, { 180_000L }, clockMs = { testScheduler.currentTime }) {
                    credited +=
                        it
                }

            credit.start(7L, restart = true)
            advanceTimeBy(60_000L)
            assertEquals(emptyList<Long>(), credited)

            playing.value = true
            advanceTimeBy(21_000L)
            assertEquals(listOf(7L), credited)
        }

    @Test
    fun skippingAwayBeforeTheThresholdCreditsNothing() =
        runTest {
            val credited = mutableListOf<Long>()
            val credit =
                PlayCredit(
                    backgroundScope,
                    MutableStateFlow(true),
                    { 180_000L },
                    clockMs = { testScheduler.currentTime },
                ) {
                    credited +=
                        it
                }

            credit.start(1L, restart = true)
            advanceTimeBy(10_000L)
            credit.start(2L, restart = true)
            advanceTimeBy(10_000L)

            assertEquals(emptyList<Long>(), credited)
        }

    @Test
    fun reconnectingToTheSameTrackDoesNotCountItTwice() =
        runTest {
            val credited = mutableListOf<Long>()
            val credit =
                PlayCredit(
                    backgroundScope,
                    MutableStateFlow(true),
                    { 180_000L },
                    clockMs = { testScheduler.currentTime },
                ) {
                    credited +=
                        it
                }

            credit.start(7L, restart = true)
            advanceTimeBy(25_000L)
            credit.start(7L, restart = false)
            advanceTimeBy(60_000L)

            assertEquals(listOf(7L), credited)
        }

    @Test
    fun repeatingATrackCreditsEachPlay() =
        runTest {
            val credited = mutableListOf<Long>()
            val credit =
                PlayCredit(
                    backgroundScope,
                    MutableStateFlow(true),
                    { 180_000L },
                    clockMs = { testScheduler.currentTime },
                ) {
                    credited +=
                        it
                }

            credit.start(7L, restart = true)
            advanceTimeBy(21_000L)
            credit.start(7L, restart = true)
            advanceTimeBy(21_000L)

            assertEquals(listOf(7L, 7L), credited)
        }

    @Test
    fun stoppingForgetsTheTrackSoStartingItAgainCountsAgain() =
        runTest {
            val credited = mutableListOf<Long>()
            val credit =
                PlayCredit(
                    backgroundScope,
                    MutableStateFlow(true),
                    { 180_000L },
                    clockMs = { testScheduler.currentTime },
                ) {
                    credited +=
                        it
                }

            credit.start(7L, restart = true)
            advanceTimeBy(21_000L)
            credit.stop()
            credit.start(7L, restart = false)
            advanceTimeBy(21_000L)

            assertEquals(listOf(7L, 7L), credited)
        }

    @Test
    fun aShorterLengthLearnedMidTrackLowersTheThreshold() =
        runTest {
            var duration = 0L
            val credited = mutableListOf<Long>()
            val credit =
                PlayCredit(
                    backgroundScope,
                    MutableStateFlow(true),
                    { duration },
                    clockMs = { testScheduler.currentTime },
                ) {
                    credited +=
                        it
                }

            credit.start(7L, restart = true)
            advanceTimeBy(4_500L)
            duration = 10_000L
            advanceTimeBy(1_000L)

            assertEquals(listOf(7L), credited)
        }

    @Test
    fun partialSecondsBeforeAndAfterAPauseCountExactly() =
        runTest {
            val playing = MutableStateFlow(true)
            val credited = mutableListOf<Long>()
            val credit =
                PlayCredit(
                    backgroundScope,
                    playing,
                    { 2_000L },
                    clockMs = { testScheduler.currentTime },
                ) { credited += it }
            credit.start(1L, restart = true)
            runCurrent()
            advanceTimeBy(500L)
            playing.value = false
            runCurrent()
            advanceTimeBy(10_000L)
            playing.value = true
            runCurrent()
            advanceTimeBy(499L)
            assertEquals(emptyList<Long>(), credited)
            advanceTimeBy(1L)
            runCurrent()
            assertEquals(listOf(1L), credited)
        }

    @Test
    fun stoppingBeforeTheThresholdCreditsNothing() =
        runTest {
            val credited = mutableListOf<Long>()
            val credit =
                PlayCredit(
                    backgroundScope,
                    MutableStateFlow(true),
                    { 180_000L },
                    clockMs = { testScheduler.currentTime },
                ) {
                    credited +=
                        it
                }

            credit.start(7L, restart = true)
            advanceTimeBy(10_000L)
            credit.stop()
            advanceTimeBy(60_000L)

            assertEquals(emptyList<Long>(), credited)
        }
}
