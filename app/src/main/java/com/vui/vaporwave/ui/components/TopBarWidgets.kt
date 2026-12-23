package com.vui.vaporwave.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.model.LibraryTab

/**
 * A gently pulsing bidirectional-arrows icon shown next to the section title to hint
 * that the content area can be swiped left/right, until the user discovers it once.
 */
@Composable
internal fun SwipeHintIcon(modifier: Modifier = Modifier) {
    val infiniteTransition = rememberInfiniteTransition(label = "swipeHintIcon")
    val alpha by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec =
            infiniteRepeatable(
                animation = tween(durationMillis = 700, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
        label = "swipeHintAlpha",
    )

    Icon(
        imageVector = Icons.Default.SwapHoriz,
        contentDescription = "Swipe left or right to browse",
        tint = MaterialTheme.colorScheme.primary,
        modifier =
            modifier
                .size(20.dp)
                .graphicsLayer { this.alpha = alpha },
    )
}

/**
 * Dot page indicator for the library sections, mirroring the current swipe position. Screen readers
 * get one description of where the person is, not six unlabeled dots.
 */
@Composable
internal fun LibrarySectionDots(
    currentTab: LibraryTab,
    modifier: Modifier = Modifier,
    pullProgress: () -> Float = { 0f },
) {
    val tabs = LibraryTab.entries
    Row(
        modifier =
            modifier.clearAndSetSemantics {
                contentDescription = "${currentTab.label}, section ${currentTab.ordinal + 1} of ${tabs.size}"
            },
        horizontalArrangement = Arrangement.spacedBy(9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        tabs.forEach { tab ->
            val isSelected = tab == currentTab
            val baseSize = if (isSelected) 5.5.dp else 3.5.dp
            // Held as State and read inside the layout/draw lambdas below rather than unwrapped
            // with `by` here. Read in composition scope, each animation frame recomposed and
            // relaid out all five dots -- and they animate during exactly the tab change the
            // title crossfade runs in. Deferring the reads keeps the layout pixel-identical
            // while dropping the per-frame recomposition entirely.
            val dotSize = animateDpAsState(targetValue = baseSize, label = "dotSize")
            val dotColor =
                animateColorAsState(
                    targetValue =
                        if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        },
                    label = "dotColor",
                )
            Box(
                modifier =
                    Modifier
                        .layout { measurable, _ ->
                            // Dots grow modestly with the pull -- noticeable, but nowhere near as large as the title.
                            val side = (dotSize.value * (1f + pullProgress() * 0.5f)).roundToPx().coerceAtLeast(0)
                            val placeable = measurable.measure(Constraints.fixed(side, side))
                            layout(side, side) { placeable.place(0, 0) }
                        }.drawBehind {
                            drawCircle(color = dotColor.value)
                        },
            )
        }
    }
}
