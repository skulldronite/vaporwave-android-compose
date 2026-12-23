package com.vui.vaporwave.ui.app

/** Past this much open the sheet settles open, otherwise closed. */
internal const val SETTLE_OPEN_THRESHOLD = 0.4f

/** A fling faster than this (px/s, negative = upward) decides the direction whatever the position. */
internal const val SETTLE_FLING_SPEED = 800f

/** Where the sheet settles (1 = open, 0 = closed) when released at [progress] with [velocityPxPerSec]. */
internal fun sheetSettleTarget(
    progress: Float,
    velocityPxPerSec: Float,
): Float =
    when {
        velocityPxPerSec < -SETTLE_FLING_SPEED -> 1f
        velocityPxPerSec > SETTLE_FLING_SPEED -> 0f
        progress > SETTLE_OPEN_THRESHOLD -> 1f
        else -> 0f
    }
