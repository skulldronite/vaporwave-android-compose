package com.vui.vaporwave.service.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class QueueModelTest {
    private fun queue() = QueueModel<String>(Random(7)).apply { set(listOf("A", "B", "C", "D"), 1) }

    @Test fun duplicateSongsHaveDistinctStableIdentities() {
        val queue = QueueModel<String>()
        queue.set(listOf("same", "same"))
        assertNotEquals(queue.entries[0].uid, queue.entries[1].uid)
        val uid = queue.entries[0].uid
        queue.move(0, 1, 1)
        assertEquals(uid, queue.entries[1].uid)
        assertEquals(1, queue.currentIndex)
    }

    @Test fun insertionAndRemovalBeforeCurrentPreserveSong() {
        val queue = queue()
        queue.add(0, listOf("X", "Y"))
        assertEquals(3, queue.currentIndex)
        queue.remove(0, 2)
        assertEquals(1, queue.currentIndex)
        assertEquals("B", queue.items[queue.currentIndex])
    }

    @Test fun removingCurrentSelectsNextInShuffledOrder() {
        val queue = queue()
        queue.setShuffle(true)
        queue.setPlayOrder(listOf(1, 3, 0, 2))
        queue.remove(1, 2)
        assertEquals("D", queue.items[queue.currentIndex])
        assertEquals(listOf(2, 0, 1), queue.playOrder)
    }

    @Test fun queuedSongsPlayInAddedOrder() {
        for (shuffle in listOf(false, true)) {
            val queue = queue()
            queue.setShuffle(shuffle)
            queue.queueAdd("queued1") { it.startsWith("queued") }
            queue.queueAdd("queued2") { it.startsWith("queued") }
            val order = queue.playOrder.map { queue.items[it] }
            val current = order.indexOf("B")
            assertEquals(listOf("B", "queued1", "queued2"), order.subList(current, current + 3))
        }
    }

    @Test fun aNewQueueUnderShuffleStartsItsOrderAtTheChosenSong() {
        val queue = queue()
        queue.setShuffle(true)
        repeat(20) { round ->
            queue.set(listOf("A", "B", "C", "D"), round % 4)
            assertEquals(round % 4, queue.playOrder.first())
            assertEquals(listOf(0, 1, 2, 3), queue.playOrder.sorted())
        }
    }

    @Test fun repeatOneAppliesOnlyToAutomaticAdvance() {
        val queue = queue()
        queue.repeat = 1
        assertEquals(1, queue.nextIndex(automatic = true))
        assertEquals(2, queue.nextIndex())
        queue.select(3)
        queue.repeat = 0
        assertEquals(-1, queue.nextIndex())
        queue.repeat = 2
        assertEquals(0, queue.nextIndex())
    }

    @Test fun shuffledMovePreservesNaturalListAndCurrentSong() {
        val queue = queue()
        queue.setShuffle(true)
        queue.setPlayOrder(listOf(1, 3, 0, 2))
        assertTrue(queue.movePlayOrder(1, 3))
        assertEquals(listOf(1, 0, 2, 3), queue.playOrder)
        assertEquals(listOf("A", "B", "C", "D"), queue.items)
        assertEquals(1, queue.currentIndex)
        assertFalse(queue.movePlayOrder(-1, 0))
    }

    @Test fun clearThenAddHasValidCurrentAndOrder() {
        val queue = queue()
        queue.setShuffle(true)
        queue.remove(0, 4)
        assertEquals(-1, queue.currentIndex)
        assertTrue(queue.playOrder.isEmpty())
        queue.queueAdd("new") { false }
        assertEquals(0, queue.currentIndex)
        assertEquals(listOf(0), queue.playOrder)
    }

    @Test fun editSequenceAlwaysKeepsPermutationAndSelectedIdentity() {
        val queue = queue()
        queue.setShuffle(true)
        val selected = queue.entries[queue.currentIndex].uid
        repeat(100) { iteration ->
            queue.add(iteration % (queue.entries.size + 1), listOf("$iteration"))
            queue.move(0, 1, queue.entries.lastIndex)
            assertEquals(queue.entries.indices.toList(), queue.playOrder.sorted())
            assertEquals(selected, queue.entries[queue.currentIndex].uid)
        }
    }
}
