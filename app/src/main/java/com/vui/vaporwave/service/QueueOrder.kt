package com.vui.vaporwave.service

// The arithmetic of the play order (the order items will play in, as indices into the player's list),
// kept apart from the player so it can be tested.

/**
 * Where "Add to Queue" puts a song: right after the current one, behind any songs already added this
 * way ([isUserQueued]), so they play in the order they were added.
 */
internal fun queuedInsertPosition(
    order: List<Int>,
    currentIndex: Int,
    isUserQueued: (index: Int) -> Boolean,
): Int {
    var position = order.indexOf(currentIndex).coerceAtLeast(0) + 1
    while (position < order.size && isUserQueued(order[position])) position++
    return position
}

/** [order] with the item at [from] moved to [to], or null if either is outside it or they are the same. */
internal fun withMoved(
    order: List<Int>,
    from: Int,
    to: Int,
): List<Int>? {
    if (from !in order.indices || to !in order.indices || from == to) return null
    return order.toMutableList().apply { add(to, removeAt(from)) }
}
