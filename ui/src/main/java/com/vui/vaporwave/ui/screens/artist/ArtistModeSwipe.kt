package com.vui.vaporwave.ui.screens.artist

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

@Composable
internal fun Modifier.rememberArtistModeSwipe(onViewModeChange: (ArtistViewMode) -> Unit): Modifier {
    val currentOnViewModeChange by rememberUpdatedState(onViewModeChange)
    var dragAccumulatorPx by remember { mutableFloatStateOf(0f) }
    val swipeThresholdPx = with(LocalDensity.current) { 72.dp.toPx() }

    return this
        .pointerInput(swipeThresholdPx) {
            detectHorizontalDragGestures(
                onDragStart = { dragAccumulatorPx = 0f },
                onDragEnd = {
                    if (dragAccumulatorPx <= -swipeThresholdPx) {
                        currentOnViewModeChange(ArtistViewMode.ALBUMS)
                    } else if (dragAccumulatorPx >= swipeThresholdPx) {
                        currentOnViewModeChange(ArtistViewMode.TRACKS)
                    }
                    dragAccumulatorPx = 0f
                },
                onDragCancel = { dragAccumulatorPx = 0f },
            ) { change, dragAmount ->
                dragAccumulatorPx += dragAmount
                change.consume()
            }
        }
}
