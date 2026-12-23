package com.vui.vaporwave.ui.screens.library

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState

/**
 * How far a detail page's header (list item 0) has scrolled away: 0 while it is fully showing, 1
 * once it is gone. Derived from the list's own scroll position, so it is right for scrollbar jumps
 * and short lists too. [headerHeightPx] is read lazily so it can come from a measured state.
 */
@Composable
internal fun rememberHeroCollapseFraction(
    listState: LazyListState,
    headerHeightPx: () -> Int,
): State<Float> {
    val currentHeaderHeight by rememberUpdatedState(headerHeightPx)
    return remember(listState) {
        derivedStateOf {
            val height = currentHeaderHeight()
            when {
                height <= 0 -> 0f
                listState.firstVisibleItemIndex > 0 -> 1f
                else -> (listState.firstVisibleItemScrollOffset / height.toFloat()).coerceIn(0f, 1f)
            }
        }
    }
}
