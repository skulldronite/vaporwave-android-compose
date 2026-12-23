package com.vui.vaporwave.ui.components.nowplaying

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.vui.vaporwave.model.formatDuration
import com.vui.vaporwave.ui.components.ControlledSlider
import kotlinx.coroutines.delay
import kotlin.math.abs

// How long a position just sought to is held while the player catches up, and how close the
// player has to be to it before the held value is let go.
internal const val SEEK_HOLD_MS = 800L
private const val CAUGHT_UP_MS = 700L

/**
 * The position to show: the one just sought to ([soughtMs]) until the player reports a position
 * near it, so the thumb does not jump back to where playback was for the few ticks the player takes.
 */
internal fun heldSeekPosition(
    soughtMs: Long?,
    playerMs: Long,
): Long =
    if (soughtMs != null &&
        abs(playerMs - soughtMs) > CAUGHT_UP_MS
    ) {
        soughtMs
    } else {
        playerMs
    }

/**
 * The seek bar and its two timestamps. Isolated from [NowPlayingSheet] so that the playback
 * position -- which updates four times a second -- invalidates only this small subtree.
 */
@Composable
internal fun ColumnScope.SeekSection(
    positionProvider: () -> Long,
    durationMs: Long,
    onSeekTo: (Long) -> Unit,
    accent: Color,
) {
    var isUserDragging by remember { mutableStateOf(false) }
    var dragPosition by remember { mutableFloatStateOf(0f) }
    var sought by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(sought) {
        if (sought != null) {
            delay(SEEK_HOLD_MS)
            sought = null
        }
    }

    val totalDuration = durationMs.coerceAtLeast(1L).toFloat()
    // The snapshot read happens here, inside the small composable, not in the sheet's body.
    val position = heldSeekPosition(sought, positionProvider())
    val shown = if (isUserDragging) dragPosition.toLong() else position

    ControlledSlider(
        value = shown.toFloat().coerceIn(0f, totalDuration),
        onValueChange = {
            isUserDragging = true
            dragPosition = it
        },
        onValueChangeFinished = {
            isUserDragging = false
            val target = dragPosition.toLong()
            sought = target
            onSeekTo(target)
        },
        valueRange = 0f..totalDuration,
        colors =
            SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            ),
        modifier =
            Modifier
                .fillMaxWidth()
                .semantics { stateDescription = "${formatDuration(shown)} of ${formatDuration(durationMs)}" },
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = formatDuration(shown),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = formatDuration(durationMs),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
