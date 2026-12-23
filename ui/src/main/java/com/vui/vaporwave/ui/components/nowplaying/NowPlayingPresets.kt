package com.vui.vaporwave.ui.components.nowplaying

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.ui.playback.NIGHTCORE_SPEED
import com.vui.vaporwave.ui.playback.SLOWED_SPEED

@Composable
internal fun NowPlayingPresets(
    isLandscape: Boolean,
    isOneHandedModeEnabled: Boolean,
    playbackSpeed: Float,
    isFavourite: Boolean,
    colors: NowPlayingColors,
    onToggleOneHandedMode: () -> Unit,
    onToggleFavourite: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onSetSpeedAndPitch: (Float, Float) -> Unit,
) {
    val accent = colors.accent
    Box(modifier = Modifier.fillMaxWidth()) {
        val isSlowed = isSlowedSpeed(playbackSpeed)
        val isNightcore = isNightcoreSpeed(playbackSpeed)

        // Mirrors Add to Playlist's placement on the opposite edge -- both are plain
        // IconButtons flush against the Box's own bounds, so they land the same distance
        // from their respective edges with no extra spacing math needed.
        // One-handed reach isn't offered in landscape, so its toggle is hidden there.
        if (!isLandscape) {
            IconButton(
                onClick = onToggleOneHandedMode,
                modifier = Modifier.align(Alignment.CenterEnd),
            ) {
                OneHandedModeIcon(
                    tint = if (isOneHandedModeEnabled) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
                )
            }
        }

        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .align(Alignment.Center),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PresetIconButton(
                icon = Icons.Default.Bedtime,
                label = "Slowed",
                selected = isSlowed,
                onClick = {
                    if (isSlowed) onSetSpeedAndPitch(1f, 1f) else onSetSpeedAndPitch(SLOWED_SPEED, SLOWED_SPEED)
                },
            )

            Spacer(modifier = Modifier.width(4.dp))

            FavouriteButton(isFavourite, onToggleFavourite)

            Spacer(modifier = Modifier.width(4.dp))

            NightcorePresetButton(isNightcore, onSetSpeedAndPitch)
        }

        IconButton(
            onClick = onAddToPlaylist,
            modifier = Modifier.align(Alignment.CenterStart),
        ) {
            Icon(
                imageVector = Icons.Default.AddCircle,
                contentDescription = "Add to Playlist",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(28.dp),
            )
        }
    }
}

@Composable
private fun NightcorePresetButton(
    isNightcore: Boolean,
    onSetSpeedAndPitch: (Float, Float) -> Unit,
) {
    PresetIconButton(
        icon = Icons.Default.Bolt,
        label = "Nightcore",
        selected = isNightcore,
        onClick = {
            if (isNightcore) {
                onSetSpeedAndPitch(
                    1f,
                    1f,
                )
            } else {
                onSetSpeedAndPitch(NIGHTCORE_SPEED, NIGHTCORE_SPEED)
            }
        },
    )
}
