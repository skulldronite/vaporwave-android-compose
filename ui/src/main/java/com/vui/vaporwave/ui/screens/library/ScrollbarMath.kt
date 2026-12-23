package com.vui.vaporwave.ui.screens.library

import kotlin.math.roundToInt

/**
 * How far along the scroll range a touch at [y] means, when the thumb (of [thumbFraction] of the
 * track) is centred on the finger: the thumb travels only the track height minus its own, so
 * mapping the finger over the full height would leave the thumb drifting away from it.
 */
internal fun scrollbarFraction(
    y: Float,
    trackHeightPx: Float,
    thumbFraction: Float,
): Float {
    val thumbHeight = trackHeightPx * thumbFraction
    val travel = trackHeightPx - thumbHeight
    return if (travel <= 0f) 0f else ((y - thumbHeight / 2f) / travel).coerceIn(0f, 1f)
}

/**
 * The track index to show for [fraction] of the way along a list whose first visible index can reach [maxFirstIndex].
 */
internal fun scrollbarTargetIndex(
    fraction: Float,
    maxFirstIndex: Int,
    itemCount: Int,
): Int =
    (fraction * maxFirstIndex).roundToInt().coerceIn(
        0,
        (
            itemCount -
                1
        ).coerceAtLeast(0),
    )
