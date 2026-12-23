package com.vui.vaporwave.ui.components

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.mutableStateOf
import com.vui.vaporwave.model.QueueEntry
import com.vui.vaporwave.model.track
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class QueueDragStateTest {
    private fun entry(key: Long) = QueueEntry(key, key.toInt(), track(key), false, false)

    @Test
    fun changingTheQueueDuringADragCancelsTheDrop() =
        runTest {
            val entries = mutableStateOf(listOf(entry(1L), entry(2L)))
            val moves = mutableListOf<Pair<Int, Int>>()
            val onMove = mutableStateOf<(Int, Int) -> Unit>({ from, to -> moves += from to to })
            val state = QueueDragState(mockk<LazyListState>(), backgroundScope, entries, onMove, 1f, 1f, 1f)
            state.onDragStart(1L)
            entries.value = listOf(entry(2L))

            state.onDragEnd()

            assertFalse(state.isDragging)
            assertEquals(entries.value, state.items)
            assertEquals(emptyList<Pair<Int, Int>>(), moves)
        }

    @Test
    fun changingOnlyThePlayingMarkerKeepsTheDrag() =
        runTest {
            val entries = mutableStateOf(listOf(entry(1L), entry(2L)))
            val onMove = mutableStateOf<(Int, Int) -> Unit>({ _, _ -> })
            val state = QueueDragState(mockk<LazyListState>(), backgroundScope, entries, onMove, 1f, 1f, 1f)
            state.onDragStart(1L)
            entries.value = entries.value.map { it.copy(isCurrent = it.key == 2L) }
            state.adoptQueue()
            assertEquals(0, state.draggedPosition)
        }
}
