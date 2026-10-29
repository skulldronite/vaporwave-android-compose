package com.vui.vaporwave.ui.screens.effects

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderColors
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs

internal fun approxEquals(a: Float, b: Float, epsilon: Float = 0.01f) = abs(a - b) < epsilon

/**
 * A small reset (circular arrow) button that fades and scales in once its control has moved off
 * its default, and out again when it is back there. Alpha/scale are animated in place via
 * graphicsLayer (a draw-phase transform) rather than AnimatedVisibility's default expand/shrink --
 * the IconButton always occupies its [buttonSize] of layout space, so the surrounding row's width
 * never changes as the icon fades in/out, which is what was causing the tile to visibly
 * judder-resize on every appear/disappear.
 */
@Composable
internal fun ResetButton(
    isAtDefault: Boolean,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit,
    buttonSize: Dp = 28.dp,
    iconSize: Dp = 16.dp
) {
    val resetAlpha by animateFloatAsState(
        targetValue = if (isAtDefault) 0f else 1f,
        label = "reset_alpha"
    )
    val resetScale by animateFloatAsState(
        targetValue = if (isAtDefault) 0.6f else 1f,
        label = "reset_scale"
    )
    IconButton(
        onClick = onClick,
        enabled = !isAtDefault,
        modifier = Modifier
            .size(buttonSize)
            .graphicsLayer {
                alpha = resetAlpha
                scaleX = resetScale
                scaleY = resetScale
            }
    ) {
        Icon(
            imageVector = Icons.Default.Refresh,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * A vertical slider -- Compose's [Slider] is horizontal-only, so this rotates one 90 degrees via
 * [graphicsLayer] and swaps its measured width/height with a custom [Modifier.layout] so the
 * rotated slider still reports (and is placed at) the correct vertical footprint in its parent,
 * rather than the unrotated horizontal footprint Compose would otherwise measure it at.
 */
@Composable
internal fun VerticalEqSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    enabled: Boolean,
    colors: SliderColors,
    modifier: Modifier = Modifier
) {
    Slider(
        value = value,
        onValueChange = onValueChange,
        onValueChangeFinished = onValueChangeFinished,
        valueRange = valueRange,
        enabled = enabled,
        colors = colors,
        modifier = modifier
            .graphicsLayer {
                rotationZ = 270f
                transformOrigin = TransformOrigin(0f, 0f)
            }
            .layout { measurable, constraints ->
                val placeable = measurable.measure(
                    Constraints(
                        minWidth = constraints.minHeight,
                        maxWidth = constraints.maxHeight,
                        minHeight = constraints.minWidth,
                        maxHeight = constraints.maxWidth
                    )
                )
                layout(placeable.height, placeable.width) {
                    placeable.place(-placeable.width, 0)
                }
            }
    )
}

/**
 * A thin preset pill, exactly [width] wide (matching the "Presets" title) and a fixed short
 * height -- built on a plain [Surface] rather than M3's [Button], since Button enforces a 58dp
 * minimum width via `defaultMinSize` that a narrower explicit width can't override.
 */
@Composable
internal fun CompactPresetButton(
    value: String,
    width: Dp,
    selected: Boolean,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 20.dp,
    fontSize: TextUnit = 10.sp
) {
    Surface(
        onClick = onClick,
        modifier = modifier
            .then(if (width != Dp.Unspecified) Modifier.width(width) else Modifier)
            .height(height),
        shape = RoundedCornerShape(percent = 50),
        color = if (selected) containerColor else MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = if (selected) contentColor else MaterialTheme.colorScheme.onSurface
    ) {
        // fillMaxSize -- without it, this Box only wraps the Text's own size instead of the
        // Surface's full bounds, so contentAlignment = Center had nothing to center within and
        // the text sat wherever the Surface's own default placement put it.
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = value,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                fontSize = fontSize,
                lineHeight = fontSize,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
