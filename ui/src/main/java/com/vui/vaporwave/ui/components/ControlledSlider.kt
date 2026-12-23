package com.vui.vaporwave.ui.components

import androidx.compose.material3.Slider
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier

/**
 * A slider whose position is owned by the caller: [value] is shown as given, and drags are reported
 * through [onValueChange]. Material 3 only offers this on top of a [SliderState].
 */
@Composable
internal fun ControlledSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    colors: SliderColors,
    modifier: Modifier = Modifier,
    steps: Int = 0,
    enabled: Boolean = true,
) {
    val state = remember(steps, valueRange) { SliderState(value, steps, valueRange) }
    state.value = value

    Slider(
        state = state,
        onValueChange = onValueChange,
        onValueChangeFinished = onValueChangeFinished,
        colors = colors,
        modifier = modifier,
        enabled = enabled,
    )
}
