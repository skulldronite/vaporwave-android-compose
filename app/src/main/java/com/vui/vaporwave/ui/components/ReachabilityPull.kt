package com.vui.vaporwave.ui.components

import androidx.compose.ui.unit.dp

/** How far the one-handed pull opens; the top bar's spacer grows to match. */
internal val REACHABILITY_MAX_PULL = 96.dp

// Released past this fraction of the maximum, a pull snaps open; otherwise it springs back.
private const val SNAP_OPEN_FRACTION = 0.3f

/** Where a released pull of [pullPx] (out of [maxPx]) settles: fully open or closed. */
internal fun reachabilitySettleTarget(
    pullPx: Float,
    maxPx: Float,
): Float =
    if (pullPx >
        maxPx * SNAP_OPEN_FRACTION
    ) {
        maxPx
    } else {
        0f
    }

/**
 * The pull after the finger moved [dragY] (negative = scrolling away from the top) while it is open: it retracts first.
 */
internal fun retractedPull(
    pullPx: Float,
    dragY: Float,
): Float = (pullPx + dragY).coerceAtLeast(0f)

/** The pull after the finger moved [dragY] down past the top of a list that cannot scroll further. */
internal fun extendedPull(
    pullPx: Float,
    dragY: Float,
    maxPx: Float,
): Float = (pullPx + dragY).coerceAtMost(maxPx)
