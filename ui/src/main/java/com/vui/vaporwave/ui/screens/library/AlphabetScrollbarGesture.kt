package com.vui.vaporwave.ui.screens.library

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerInputScope

internal suspend fun PointerInputScope.trackAlphabetGesture(
    letters: List<String>,
    onTouch: (Float, String) -> Unit,
    onEnd: () -> Unit,
) {
    if (letters.isEmpty()) return
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val height = size.height.toFloat().coerceAtLeast(1f)

        fun touch(y: Float) {
            val index = (y / height * letters.size).toInt().coerceIn(0, letters.lastIndex)
            onTouch(y, letters[index])
        }
        try {
            down.consume()
            touch(down.position.y)
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id }?.takeIf { it.pressed } ?: break
                change.consume()
                touch(change.position.y)
            }
        } finally {
            onEnd()
        }
    }
}
