package com.vui.vaporwave.ui.components.nowplaying

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import java.util.Locale

/**
 * The seek bar and its two timestamps. Isolated from [NowPlayingSheet] so that the playback
 * position -- which updates four times a second -- invalidates only this small subtree.
 */
@Composable
internal fun SeekSection(
    positionProvider: () -> Long,
    durationMs: Long,
    onSeekTo: (Long) -> Unit,
    accent: Color
) {
    var isUserDragging by remember { mutableStateOf(false) }
    var dragPosition by remember { mutableFloatStateOf(0f) }

    val totalDuration = durationMs.coerceAtLeast(1L).toFloat()
    // The snapshot read happens here, inside the small composable, not in the sheet's body.
    val position = positionProvider()
    val sliderValue = if (isUserDragging) dragPosition else position.toFloat()

    Slider(
        value = sliderValue.coerceIn(0f, totalDuration),
        onValueChange = {
            isUserDragging = true
            dragPosition = it
        },
        onValueChangeFinished = {
            isUserDragging = false
            onSeekTo(dragPosition.toLong())
        },
        valueRange = 0f..totalDuration,
        colors = SliderDefaults.colors(
            thumbColor = accent,
            activeTrackColor = accent,
            inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest
        ),
        modifier = Modifier.fillMaxWidth()
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        val displayPosition = if (isUserDragging) dragPosition.toLong() else position
        Text(
            text = formatTime(displayPosition),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = formatTime(durationMs),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun formatTime(millis: Long): String {
    val totalSeconds = (millis / 1000).coerceAtLeast(0)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}
