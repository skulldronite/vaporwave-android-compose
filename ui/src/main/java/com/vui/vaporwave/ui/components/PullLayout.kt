package com.vui.vaporwave.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.offset

// The one-handed pull changes on every touch-move and spring-back frame. These size things from it
// in the layout phase, so a frame re-measures them instead of recomposing whatever reads the pull.

/** Fills the width and is [height] tall, with the height worked out from the pull at layout time. */
fun Modifier.pullHeight(
    pull: () -> Float,
    height: (Float) -> Dp,
): Modifier =
    layout { _, constraints ->
        val px = height(pull()).roundToPx().coerceAtLeast(0)
        layout(constraints.maxWidth, constraints.constrainHeight(px)) {}
    }

/** Vertical padding that follows the pull, worked out at layout time. */
fun Modifier.pullVerticalPadding(
    pull: () -> Float,
    top: (Float) -> Dp,
    bottom: (Float) -> Dp,
): Modifier =
    layout { measurable, constraints ->
        val progress = pull()
        val topPx = top(progress).roundToPx().coerceAtLeast(0)
        val bottomPx = bottom(progress).roundToPx().coerceAtLeast(0)
        val placeable = measurable.measure(constraints.offset(vertical = -(topPx + bottomPx)))
        layout(placeable.width, placeable.height + topPx + bottomPx) { placeable.place(0, topPx) }
    }
