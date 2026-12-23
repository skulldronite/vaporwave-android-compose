package com.vui.vaporwave.ui.screens.library

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

private const val HEADER_FADE_DURATION_MS = 250

// Float slide distances can stop a fraction of a pixel short of the header's height.
private const val SLIDE_ROUNDING_PX = 0.5f

/**
 * Pressing the A-Z strip jumps the list, which would normally scroll the header away under the
 * finger. Instead the header is pinned exactly where it was (as a copy drawn over the list, which
 * starts beneath it) and stays put while scrubbing and after letting go; it slides away with the
 * user's next scroll, as if it had been scrolling off all along.
 *
 * [headerTopGapPx] is the list's top content padding: the real header item sits that far below the
 * list's top edge, so the pinned copy does too -- otherwise it appeared to jump up when pinned.
 */
@Stable
internal class PinnedHeaderState(
    private val listState: LazyListState,
    val headerTopGapPx: Float,
    private val headerHeightPx: () -> Int,
) {
    var pinnedOffsetPx by mutableStateOf<Int?>(null)
        internal set
    var isAlphabetTouched by mutableStateOf(false)
        internal set

    /** How much of the pinned header has been scrolled away since letting go (px). */
    var pinnedCollapsePx by mutableFloatStateOf(0f)
        internal set
    internal var pinnedListLeftTop by mutableStateOf(false)

    /** Height (px) of the pinned copy that is still showing; 0 when nothing is pinned. */
    val pinnedVisiblePx: Int
        get() =
            pinnedOffsetPx
                ?.let { (headerTopGapPx + headerHeightPx() - it - pinnedCollapsePx).roundToInt().coerceAtLeast(0) } ?: 0

    /** Called as the A-Z strip is touched / released; pins the header if it is still at the top. */
    fun onAlphabetActiveChange(touched: Boolean) {
        isAlphabetTouched = touched
        if (touched && pinnedOffsetPx == null && listState.firstVisibleItemIndex == 0) {
            pinnedOffsetPx = listState.firstVisibleItemScrollOffset
            pinnedCollapsePx = 0f
            pinnedListLeftTop = false
        }
    }

    /**
     * Once the list is back at the very top the real header item is on screen again, so the
     * pinned copy has to go -- both showing at once is what drew the header twice. Run from a
     * LaunchedEffect.
     */
    suspend fun trackListPosition() {
        snapshotFlow { listState.firstVisibleItemIndex }.collect { index ->
            if (pinnedOffsetPx == null) {
                pinnedListLeftTop = false
            } else if (index > 0) {
                pinnedListLeftTop = true
            } else if (pinnedListLeftTop) {
                // Back at the top, where the real header starts to scroll into view beneath the
                // pinned copy. The two are identical, so just swap them: drop the pin (and the
                // list's top gap that went with it) and put the list at the scroll position that
                // leaves the real header, and every row, exactly where they are on screen right
                // now. From there it scrolls normally -- no animation, no jump.
                val pinned = pinnedOffsetPx ?: 0
                val gap = (headerTopGapPx + headerHeightPx() - pinned - pinnedCollapsePx).roundToInt()
                val equivalentOffset = listState.firstVisibleItemScrollOffset - gap
                if (equivalentOffset >= 0) {
                    unpin()
                    listState.requestScrollToItem(0, equivalentOffset)
                } else {
                    // Flung all the way to the top in one go, so the real header is already fully in
                    // view beneath the copy and can't be lined up -- fade the copy out instead.
                    val target = headerTopGapPx + headerHeightPx() - pinned
                    animate(pinnedCollapsePx, target, animationSpec = tween(HEADER_FADE_DURATION_MS)) { value, _ ->
                        pinnedCollapsePx = value
                    }
                    unpin()
                }
            }
        }
    }

    /**
     * Scrolling the list after the pin makes the header slide up by exactly as far as the finger
     * moves -- before any row does -- like a collapsing toolbar, rather than the header dropping
     * away all at once. Once it's fully gone the pin ends and the list scrolls normally.
     * Scrolling back up leaves the header as it is.
     */
    val nestedScrollConnection: NestedScrollConnection =
        object : NestedScrollConnection {
            override fun onPreScroll(
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                val pinned = pinnedOffsetPx?.takeUnless { isAlphabetTouched }
                return when {
                    pinned == null -> Offset.Zero
                    available.y > 0f -> swapIfRealHeaderReached(pinned, available.y)
                    available.y < 0f -> slideAway(pinned, -available.y)
                    else -> Offset.Zero
                }
            }
        }

    // Scrolling up (a hard fling in particular) can carry the list straight past the point where the real header
    // starts to appear, leaving both headers on screen with no way to line them up. So when this movement would
    // cross that point, do the swap right here instead: move only as far as the threshold, swap the pinned copy for
    // the real header at that exact spot, and apply what is left of the movement to the now-normal list. The
    // threshold is when the first row's top reaches the list's content start (header just below it).
    private fun swapIfRealHeaderReached(
        pinned: Int,
        deltaY: Float,
    ): Offset {
        val firstRow = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == 1 }
        val toThreshold = firstRow?.let { -it.offset.toFloat() }
        return if (toThreshold == null || toThreshold < 0f || deltaY <= toThreshold) {
            Offset.Zero
        } else {
            val leftover = deltaY - toThreshold
            // Scroll position that leaves the real header exactly where the pinned copy is.
            val offsetAtSwap = pinned + pinnedCollapsePx
            unpin()
            listState.requestScrollToItem(0, (offsetAtSwap - leftover).coerceAtLeast(0f).roundToInt())
            Offset(0f, deltaY)
        }
    }

    private fun slideAway(
        pinned: Int,
        distance: Float,
    ): Offset {
        val total = headerTopGapPx + headerHeightPx() - pinned
        val slide = minOf(distance, (total - pinnedCollapsePx).coerceAtLeast(0f))
        pinnedCollapsePx += slide
        if (pinnedCollapsePx >= total - SLIDE_ROUNDING_PX) {
            pinnedOffsetPx = null
            pinnedCollapsePx = 0f
        }
        return Offset(0f, -slide)
    }

    private fun unpin() {
        pinnedOffsetPx = null
        pinnedCollapsePx = 0f
        pinnedListLeftTop = false
    }
}

/**
 * The list's top content padding, which the pinned copy of the header has to reproduce to sit where the real one did.
 */
internal val DETAIL_LIST_TOP_PADDING = 4.dp

/**
 * Leaves [px] of space above the content, read while laying out rather than while composing, so a
 * value that changes on every scroll frame (the pinned header collapsing) re-measures this one
 * layout instead of recomposing everything below it.
 */
internal fun Modifier.topInset(px: () -> Int): Modifier =
    layout { measurable, constraints ->
        val top = px().coerceIn(0, constraints.maxHeight)
        val placeable =
            measurable.measure(
                constraints.copy(
                    minHeight = (constraints.minHeight - top).coerceAtLeast(0),
                    maxHeight =
                        constraints.maxHeight - top,
                ),
            )
        layout(placeable.width, placeable.height + top) { placeable.placeRelative(0, top) }
    }

/** Fixes the height to [px], read while laying out (see [topInset]). */
internal fun Modifier.heightFromState(px: () -> Int): Modifier =
    layout { measurable, constraints ->
        val height = px().coerceIn(0, constraints.maxHeight)
        val placeable = measurable.measure(constraints.copy(minHeight = height, maxHeight = height))
        layout(placeable.width, height) { placeable.placeRelative(0, 0) }
    }

@Composable
internal fun rememberPinnedHeaderState(
    listState: LazyListState,
    headerHeightPx: () -> Int,
): PinnedHeaderState {
    val headerTopGapPx = with(LocalDensity.current) { DETAIL_LIST_TOP_PADDING.toPx() }
    val currentHeight by rememberUpdatedState(headerHeightPx)
    val state =
        remember(listState, headerTopGapPx) {
            PinnedHeaderState(listState, headerTopGapPx) { currentHeight() }
        }
    LaunchedEffect(state) { state.trackListPosition() }
    return state
}
