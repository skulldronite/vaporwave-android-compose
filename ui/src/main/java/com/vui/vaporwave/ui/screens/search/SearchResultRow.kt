package com.vui.vaporwave.ui.screens.search

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.ui.components.TrackItem
import kotlinx.coroutines.delay

private const val MAX_STAGGER_INDEX = 4
private const val ROW_STAGGER_MS = 6L
private const val ROW_APPEAR_MS = 120

@Composable
internal fun SearchResultRow(
    index: Int,
    track: AudioTrack,
    rowEntrances: RowEntranceTracker,
    isPlayingThisTrack: Boolean,
    isHighlighted: Boolean,
    onClick: () -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Rows genuinely new to the composition (a track that wasn't already
    // showing, and hasn't already played its entrance elsewhere in this
    // search session) animate in; rows that were already visible, or are
    // scrolling back into view after having played once already, appear
    // immediately at full opacity instead of replaying. Staggered by list
    // position for a ripple-down-the-list reveal instead of every row
    // popping in at once -- capped low and quick so scrolling to reveal
    // further rows doesn't feel like it's lagging behind the scroll.
    val alreadyAnimated = remember(track.id) { rowEntrances.hasPlayed(track.id) }
    val appear = remember { Animatable(if (alreadyAnimated) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!alreadyAnimated) {
            // Marked immediately, not after the animation completes --
            // scrolling this row out of view mid-animation cancels this
            // effect before it would otherwise get marked, which would
            // make it replay from scratch instead of just appearing.
            rowEntrances.markPlayed(track.id)
            delay(minOf(index, MAX_STAGGER_INDEX) * ROW_STAGGER_MS)
            appear.animateTo(1f, tween(ROW_APPEAR_MS, easing = FastOutSlowInEasing))
        }
    }
    TrackItem(
        track = track,
        isPlayingThisTrack = isPlayingThisTrack,
        isHighlighted = isHighlighted,
        onAdd = onAdd,
        onClick = onClick,
        modifier =
            modifier
                .graphicsLayer {
                    alpha = appear.value
                    val fromScale = 0.92f
                    scaleX = fromScale + (1f - fromScale) * appear.value
                    scaleY = fromScale + (1f - fromScale) * appear.value
                    translationY = (1f - appear.value) * 18.dp.toPx()
                },
    )
}
