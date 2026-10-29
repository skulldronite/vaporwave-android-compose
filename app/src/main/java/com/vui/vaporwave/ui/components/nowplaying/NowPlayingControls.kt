package com.vui.vaporwave.ui.components.nowplaying

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.theme.VaporPink
import kotlinx.coroutines.launch
import kotlin.math.abs

/** Everything under the title: presets and favourite, the seek bar, and the transport buttons. */
@Composable
internal fun NowPlayingControls(
    isPlaying: Boolean,
    isFavourite: Boolean,
    isShuffle: Boolean,
    isLandscape: Boolean,
    isOneHandedModeEnabled: Boolean,
    repeatMode: Int,
    playbackSpeed: Float,
    durationMs: Long,
    colors: NowPlayingColors,
    positionProvider: () -> Long,
    onToggleOneHandedMode: () -> Unit,
    onToggleFavourite: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onSetSpeedAndPitch: (Float, Float) -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBy: (Long) -> Unit,
    onPlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onToggleRepeat: () -> Unit,
    onToggleShuffle: () -> Unit
) {
    val accent = colors.accent
    Box(modifier = Modifier.fillMaxWidth()) {
        val isSlowed = abs(playbackSpeed - 0.85f) < 0.01f
        val isNightcore = abs(playbackSpeed - 1.25f) < 0.01f

        // Mirrors Add to Playlist's placement on the opposite edge -- both are plain
        // IconButtons flush against the Box's own bounds, so they land the same distance
        // from their respective edges with no extra spacing math needed.
        // One-handed reach isn't offered in landscape, so its toggle is hidden there.
        if (!isLandscape) {
            IconButton(
                onClick = onToggleOneHandedMode,
                modifier = Modifier.align(Alignment.CenterEnd)
            ) {
                OneHandedModeIcon(
                    tint = if (isOneHandedModeEnabled) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.Center),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            PresetIconButton(
                icon = Icons.Default.Bedtime,
                label = "Slowed",
                selected = isSlowed,
                onClick = {
                    if (isSlowed) onSetSpeedAndPitch(1f, 1f) else onSetSpeedAndPitch(0.85f, 0.85f)
                }
            )

            Spacer(modifier = Modifier.width(12.dp))

            // A small celebration when the track is newly favourited -- a bounce, a little
            // wiggle, and a ring pulsing outward and fading -- all only on the way in. An
            // unfavourite is a plain, unanimated icon swap, no effects.
            val heartScale = remember { Animatable(1f) }
            val heartRotation = remember { Animatable(0f) }
            val heartRingProgress = remember { Animatable(0f) }
            LaunchedEffect(isFavourite) {
                if (isFavourite) {
                    heartScale.snapTo(0.5f)
                    heartRotation.snapTo(-20f)
                    heartRingProgress.snapTo(0f)
                    launch { heartScale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)) }
                    launch { heartRotation.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)) }
                    launch { heartRingProgress.animateTo(1f, tween(450, easing = FastOutSlowInEasing)) }
                } else {
                    heartScale.snapTo(1f)
                    heartRotation.snapTo(0f)
                    heartRingProgress.snapTo(0f)
                }
            }
            Box(contentAlignment = Alignment.Center) {
                if (heartRingProgress.value > 0f && heartRingProgress.value < 1f) {
                    Canvas(modifier = Modifier.size(48.dp)) {
                        val ringAlpha = 1f - heartRingProgress.value
                        val ringRadius = size.minDimension / 2f * (0.35f + heartRingProgress.value * 0.65f)
                        drawCircle(
                            color = VaporPink.copy(alpha = ringAlpha * 0.6f),
                            radius = ringRadius,
                            style = Stroke(width = size.minDimension * 0.05f)
                        )
                    }
                }
                IconButton(onClick = onToggleFavourite) {
                    Icon(
                        imageVector = if (isFavourite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = if (isFavourite) "Remove from Favourites" else "Add to Favourites",
                        tint = if (isFavourite) VaporPink else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(28.dp)
                            .graphicsLayer {
                                scaleX = heartScale.value
                                scaleY = heartScale.value
                                rotationZ = heartRotation.value
                            }
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            PresetIconButton(
                icon = Icons.Default.Bolt,
                label = "Nightcore",
                selected = isNightcore,
                onClick = {
                    if (isNightcore) onSetSpeedAndPitch(1f, 1f) else onSetSpeedAndPitch(1.25f, 1.25f)
                }
            )
        }

        IconButton(
            onClick = onAddToPlaylist,
            modifier = Modifier.align(Alignment.CenterStart)
        ) {
            Icon(
                imageVector = Icons.Default.AddCircle,
                contentDescription = "Add to Playlist",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(28.dp)
            )
        }
    }

    Spacer(modifier = Modifier.height(if (isLandscape) 4.dp else 20.dp))

    // Progress Slider & Timestamps. Split into its own composable so the position tick
    // recomposes only this row rather than the entire sheet (artwork, marquees, chips
    // and transport buttons all sit in this same function).
    SeekSection(
        positionProvider = positionProvider,
        durationMs = durationMs,
        onSeekTo = onSeekTo,
        accent = accent
    )

    Spacer(modifier = Modifier.height(if (isLandscape) 4.dp else 16.dp))

    NowPlayingTransport(
        isPlaying = isPlaying,
        isShuffle = isShuffle,
        isLandscape = isLandscape,
        repeatMode = repeatMode,
        colors = colors,
        onSeekBy = onSeekBy,
        onPlayPause = onPlayPause,
        onSkipNext = onSkipNext,
        onSkipPrevious = onSkipPrevious,
        onToggleRepeat = onToggleRepeat,
        onToggleShuffle = onToggleShuffle
    )
}
