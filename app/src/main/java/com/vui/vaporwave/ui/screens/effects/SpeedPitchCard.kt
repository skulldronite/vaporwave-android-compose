package com.vui.vaporwave.ui.screens.effects

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.util.Locale

/** Live custom controls: the playback tempo / speed slider and the tone / pitch shifter. */
@Composable
internal fun SpeedPitchCard(
    speed: Float,
    pitch: Float,
    onSpeedChange: (Float) -> Unit,
    onPitchChange: (Float) -> Unit,
    onSetSpeedAndPitch: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            TuningSlider(
                icon = Icons.Default.Speed,
                accent = MaterialTheme.colorScheme.primary,
                title = "Playback Tempo / Speed",
                value = speed,
                valueRange = 0.5f..2.0f,
                steps = 29, // 0.05 increments
                resetDescription = "Reset speed to 1.00x",
                onValueChange = onSpeedChange,
                onValueChangeFinished = { onSetSpeedAndPitch(speed, pitch) },
                onReset = { onSetSpeedAndPitch(1.0f, pitch) }
            )

            Spacer(modifier = Modifier.height(16.dp))

            TuningSlider(
                icon = Icons.Default.GraphicEq,
                accent = MaterialTheme.colorScheme.secondary,
                title = "Tone & Pitch Shifter",
                value = pitch,
                valueRange = 0.5f..1.5f,
                steps = 19,
                resetDescription = "Reset pitch to 1.00x",
                onValueChange = onPitchChange,
                onValueChangeFinished = { onSetSpeedAndPitch(speed, pitch) },
                onReset = { onSetSpeedAndPitch(speed, 1.0f) }
            )
        }
    }
}

/** A titled slider with a live "1.00x" readout and a reset button that appears once it moves. */
@Composable
private fun TuningSlider(
    icon: ImageVector,
    accent: Color,
    title: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    resetDescription: String,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    onReset: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            ResetButton(
                isAtDefault = approxEquals(value, 1.0f),
                contentDescription = resetDescription,
                tint = accent,
                onClick = onReset
            )
            Text(
                text = String.format(Locale.US, "%.2fx", value),
                style = MaterialTheme.typography.labelLarge,
                color = accent,
                fontWeight = FontWeight.Bold
            )
        }
    }

    Slider(
        value = value,
        onValueChange = onValueChange,
        onValueChangeFinished = onValueChangeFinished,
        valueRange = valueRange,
        steps = steps,
        colors = SliderDefaults.colors(
            thumbColor = accent,
            activeTrackColor = accent
        )
    )
}
