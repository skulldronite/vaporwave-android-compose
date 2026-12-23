package com.vui.vaporwave.service.engine

import androidx.media3.common.C
import androidx.media3.common.Player

/** Walks a queue in list order, or in the shuffled [order] that lists every index once. */
internal class PlayOrder(
    private val order: List<Int>,
) {
    private val positions =
        IntArray(order.size).also { positions ->
            order.forEachIndexed { position, index -> positions[index] = position }
        }

    fun first(shuffle: Boolean): Int =
        when {
            order.isEmpty() -> C.INDEX_UNSET
            shuffle -> order.first()
            else -> 0
        }

    fun last(shuffle: Boolean): Int =
        when {
            order.isEmpty() -> C.INDEX_UNSET
            shuffle -> order.last()
            else -> order.lastIndex
        }

    fun adjacent(
        index: Int,
        repeat: Int,
        shuffle: Boolean,
        delta: Int,
    ): Int {
        val position = (if (shuffle) positions[index] else index) + delta
        return when {
            repeat == Player.REPEAT_MODE_ONE -> index
            position in order.indices -> if (shuffle) order[position] else position
            repeat != Player.REPEAT_MODE_ALL -> C.INDEX_UNSET
            delta > 0 -> first(shuffle)
            else -> last(shuffle)
        }
    }
}
