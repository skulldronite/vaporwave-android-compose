package com.vui.vaporwave.ui.screens.effects

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.ui.components.ControlledSlider
import com.vui.vaporwave.ui.playback.PITCH_SLIDER_RANGE
import com.vui.vaporwave.ui.playback.SPEED_SLIDER_RANGE
import com.vui.vaporwave.ui.playback.approxEquals
import java.util.Locale

/** Live custom controls: the playback tempo / speed slider and the tone / pitch shifter. */
@Composable
internal fun SpeedPitchCard(
    speed: Float,
    pitch: Float,
    onSetSpeedAndPitch: (Float, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            TuningSlider(
                icon = Icons.Default.Speed,
                accent = MaterialTheme.colorScheme.primary,
                title = "Playback Tempo / Speed",
                value = speed,
                valueRange = SPEED_SLIDER_RANGE,
                steps = 29, // 0.05 increments
                resetDescription = "Reset speed to 1.00x",
                onCommit = { onSetSpeedAndPitch(it, pitch) },
                onReset = { onSetSpeedAndPitch(1.0f, pitch) },
            )

            Spacer(modifier = Modifier.height(16.dp))

            TuningSlider(
                icon = Icons.Default.GraphicEq,
                accent = MaterialTheme.colorScheme.secondary,
                title = "Tone & Pitch Shifter",
                value = pitch,
                valueRange = PITCH_SLIDER_RANGE,
                steps = 19,
                resetDescription = "Reset pitch to 1.00x",
                onCommit = { onSetSpeedAndPitch(speed, it) },
                onReset = { onSetSpeedAndPitch(speed, 1.0f) },
            )
        }
    }
}

/**
 * A titled slider with a live "1.00x" readout and a reset button that appears once it moves.
 *
 * It shows its own drag position while the thumb is held, so dragging recomposes only this slider
 * and the player is told once, when the thumb is let go ([onCommit]). The committed value is read
 * from state at that moment, so the last step of a drag is never lost.
 */
@Composable
private fun ColumnScope.TuningSlider(
    icon: ImageVector,
    accent: Color,
    title: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    resetDescription: String,
    onCommit: (Float) -> Unit,
    onReset: () -> Unit,
) {
    var dragValue by remember { mutableFloatStateOf(value) }
    var isDragging by remember { mutableStateOf(false) }
    val shown = if (isDragging) dragValue else value

    TuningSliderHeader(icon, accent, title, shown, resetDescription, onReset)
    ControlledSlider(
        value = shown,
        onValueChange = {
            dragValue = it
            isDragging = true
        },
        onValueChangeFinished = {
            isDragging = false
            onCommit(dragValue)
        },
        valueRange = valueRange,
        steps = steps,
        // Without a name a screen reader says only "slider"; the title is a separate text node.
        modifier =
            Modifier.semantics {
                contentDescription = title
                stateDescription = formatMultiplier(shown)
            },
        colors =
            SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
            ),
    )
}

@Composable
private fun TuningSliderHeader(
    icon: ImageVector,
    accent: Color,
    title: String,
    shown: Float,
    resetDescription: String,
    onReset: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            ResetButton(
                isAtDefault = shown.approxEquals(1.0f),
                contentDescription = resetDescription,
                tint = accent,
                onClick = onReset,
            )
            Text(
                text = formatMultiplier(shown),
                style = MaterialTheme.typography.labelLarge,
                color = accent,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

private fun formatMultiplier(value: Float) = String.format(Locale.US, "%.2fx", value)
