package com.vui.vaporwave.ui.screens.library

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState

private const val MIN_THUMB_FRACTION = 0.1f

internal class PreciseScrollMetrics(
    val maximum: State<Int>,
    val thumb: State<Float>,
    val progress: State<Float>,
)

@Composable
internal fun rememberPreciseScrollMetrics(
    listState: LazyListState,
    itemCount: Int,
    indexOffset: Int,
): PreciseScrollMetrics {
    val currentItemCount = rememberUpdatedState(itemCount)
    val currentIndexOffset = rememberUpdatedState(indexOffset)

    // layoutInfo changes on every frame of a scroll, so reading it directly in the composable
    // body would recompose this scrollbar every frame. derivedStateOf narrows that down to the
    // frames where the values actually change.
    val maxFirstIndex =
        remember {
            derivedStateOf {
                val visibleCount =
                    listState.layoutInfo.visibleItemsInfo.size
                        .coerceAtLeast(1)
                (currentItemCount.value - visibleCount).coerceAtLeast(1)
            }
        }
    val thumbFraction =
        remember {
            derivedStateOf {
                val visibleCount =
                    listState.layoutInfo.visibleItemsInfo.size
                        .coerceAtLeast(1)
                (visibleCount.toFloat() / currentItemCount.value.coerceAtLeast(1)).coerceIn(MIN_THUMB_FRACTION, 1f)
            }
        }
    val progress =
        remember {
            derivedStateOf {
                ((listState.firstVisibleItemIndex - currentIndexOffset.value).toFloat() / maxFirstIndex.value).coerceIn(
                    0f,
                    1f,
                )
            }
        }
    return remember { PreciseScrollMetrics(maxFirstIndex, thumbFraction, progress) }
}
