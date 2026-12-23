package com.vui.vaporwave.service.engine

import com.vui.vaporwave.service.queuedInsertPosition
import com.vui.vaporwave.service.withMoved
import kotlin.random.Random

/** Immutable item lists and stable identities survive edits, including duplicate songs. Main-thread owned. */
internal class QueueModel<T>(
    private val random: Random = Random.Default,
) {
    data class Entry<T>(
        val uid: Long,
        val item: T,
    )

    var entries: List<Entry<T>> = emptyList()
        private set
    val items: List<T> get() = entries.map { it.item }
    var currentIndex = -1
        private set
    var shuffle = false
        private set
    var repeat = 0
    var version = 0L
        private set
    private var nextUid = 0L
    private var shuffled: List<Long> = emptyList()
    private var cachedOrder: List<Int> = emptyList()
    val playOrder: List<Int> get() = cachedOrder

    fun set(
        items: List<T>,
        index: Int = 0,
    ) {
        entries = items.map { Entry(nextUid++, it) }
        currentIndex = if (items.isEmpty()) -1 else index.coerceIn(items.indices)
        shuffled = shuffledFrom(entries, currentIndex, random)
        update()
    }

    fun select(index: Int) {
        require(index in entries.indices)
        currentIndex = index
    }

    fun setShuffle(enabled: Boolean) {
        if (shuffle == enabled) return
        shuffle = enabled
        if (enabled) shuffled = shuffledFrom(entries, currentIndex, random)
        update()
    }

    fun setPlayOrder(order: List<Int>) {
        require(order.sorted() == entries.indices.toList())
        shuffled = order.map { entries[it].uid }
        update()
    }

    fun add(
        index: Int,
        items: List<T>,
    ) {
        require(index in 0..entries.size)
        val current = entries.getOrNull(currentIndex)?.uid
        val added = items.map { Entry(nextUid++, it) }
        entries = entries.toMutableList().apply { addAll(index, added) }
        shuffled = shuffled + added.map { it.uid }
        currentIndex =
            when (current) {
                null -> entries.indices.firstOrNull() ?: -1
                else -> entries.indexOfFirst { it.uid == current }
            }
        update()
    }

    fun remove(
        from: Int,
        to: Int,
    ) {
        require(from in 0..to && to <= entries.size)
        val current = entries.getOrNull(currentIndex)?.uid
        val oldOrder = playOrder.map { entries[it].uid }
        val following = oldOrder.drop(oldOrder.indexOf(current) + 1)
        entries = entries.toMutableList().apply { subList(from, to).clear() }
        val remaining = entries.map { it.uid }.toSet()
        shuffled = shuffled.filter { it in remaining }
        val selected = current?.takeIf { it in remaining } ?: following.firstOrNull { it in remaining }
        currentIndex = entries.indexOfFirst { it.uid == selected }
        if (currentIndex < 0 && entries.isNotEmpty()) currentIndex = from.coerceAtMost(entries.lastIndex)
        update()
    }

    fun move(
        from: Int,
        to: Int,
        newIndex: Int,
    ) {
        require(from in 0..to && to <= entries.size && newIndex in 0..entries.size - (to - from))
        val current = entries.getOrNull(currentIndex)?.uid
        val moving = entries.subList(from, to).toList()
        entries =
            entries.toMutableList().apply {
                subList(from, to).clear()
                addAll(newIndex, moving)
            }
        currentIndex = entries.indexOfFirst { it.uid == current }
        update()
    }

    fun queueAdd(
        item: T,
        isUserQueued: (T) -> Boolean,
    ) {
        val position = queuedInsertPosition(playOrder, currentIndex) { isUserQueued(entries[it].item) }
        if (!shuffle || entries.isEmpty()) {
            add(position.coerceAtMost(entries.size), listOf(item))
        } else {
            val order = playOrder.toMutableList()
            val index = entries.size
            add(index, listOf(item))
            order.add(position, index)
            setPlayOrder(order)
        }
    }

    fun movePlayOrder(
        from: Int,
        to: Int,
    ): Boolean {
        val moved = withMoved(playOrder, from, to) ?: return false
        if (shuffle) setPlayOrder(moved) else move(from, from + 1, to)
        return true
    }

    fun nextIndex(automatic: Boolean = false): Int =
        when {
            entries.isEmpty() -> {
                -1
            }

            automatic && repeat == 1 -> {
                currentIndex
            }

            else -> {
                playOrder.getOrNull(playOrder.indexOf(currentIndex) + 1)
                    ?: if (repeat == 2) playOrder.first() else -1
            }
        }

    private fun update() {
        val indices = entries.withIndex().associate { it.value.uid to it.index }
        cachedOrder = if (shuffle) shuffled.mapNotNull { indices[it] } else entries.indices.toList()
        version++
    }
}

// The current song leads the new order, so that every other one still comes after it.
private fun <T> shuffledFrom(
    entries: List<QueueModel.Entry<T>>,
    currentIndex: Int,
    random: Random,
): List<Long> {
    val current = entries.getOrNull(currentIndex)?.uid
    val others = entries.map { it.uid }.filter { it != current }.shuffled(random)
    return listOfNotNull(current) + others
}
