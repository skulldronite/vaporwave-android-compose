package com.vui.vaporwave.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QueueOrderTest {
    private val noneQueued = { _: Int -> false }

    @Test
    fun aSongAddedToTheQueuePlaysRightAfterTheCurrentOne() {
        assertEquals(2, queuedInsertPosition(listOf(0, 1, 2, 3), currentIndex = 1, isUserQueued = noneQueued))
    }

    @Test
    fun songsAddedEarlierStayAheadOfTheNewOne() {
        val queued = setOf(2, 3)

        assertEquals(4, queuedInsertPosition(listOf(0, 1, 2, 3), currentIndex = 1, isUserQueued = { it in queued }))
        assertEquals(3, queuedInsertPosition(listOf(0, 1, 2, 3), currentIndex = 1, isUserQueued = { it == 2 }))
    }

    @Test
    fun theShuffledOrderDecidesWhatFollowsTheCurrentSong() {
        val shuffled = listOf(2, 0, 3, 1)

        assertEquals(2, queuedInsertPosition(shuffled, currentIndex = 0, isUserQueued = noneQueued))
        assertEquals(3, queuedInsertPosition(shuffled, currentIndex = 0, isUserQueued = { it == 3 }))
    }

    @Test
    fun withNoCurrentSongTheNewOneGoesFirstAfterTheStart() {
        assertEquals(1, queuedInsertPosition(listOf(0, 1, 2), currentIndex = 9, isUserQueued = noneQueued))
    }

    @Test
    fun aMoveTakesTheItemOutAndPutsItAtTheNewPosition() {
        assertEquals(listOf(1, 2, 0, 3), withMoved(listOf(0, 1, 2, 3), from = 0, to = 2))
        assertEquals(listOf(3, 0, 1, 2), withMoved(listOf(0, 1, 2, 3), from = 3, to = 0))
    }

    @Test
    fun aMoveToWhereItAlreadyIsOrOutsideTheQueueIsRefused() {
        assertNull(withMoved(listOf(0, 1, 2), from = 1, to = 1))
        assertNull(withMoved(listOf(0, 1, 2), from = -1, to = 1))
        assertNull(withMoved(listOf(0, 1, 2), from = 0, to = 3))
    }
}
