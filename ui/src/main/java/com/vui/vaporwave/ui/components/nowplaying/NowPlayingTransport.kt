package com.vui.vaporwave.ui.components.nowplaying

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import kotlinx.coroutines.launch

private const val SEEK_STEP_MS = 5000L
private const val SHUFFLE_FLIP_DURATION_MS = 200
private const val SKIP_BUMP_SCALE = 1.25f
private const val SKIP_BUMP_DURATION_MS = 120

/**
 * Shuffle, previous, rewind, play / pause, forward, next and repeat. The three buttons on each
 * side of the play/pause FAB sit in their own equal-width cell rather than relying on
 * Arrangement.SpaceEvenly to land on a centered result by coincidence of the icons' own sizes.
 */
@Composable
internal fun NowPlayingTransport(
    isPlaying: Boolean,
    isShuffle: Boolean,
    isLandscape: Boolean,
    repeatMode: Int,
    colors: NowPlayingColors,
    onSeekBy: (Long) -> Unit,
    onPlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onToggleRepeat: () -> Unit,
    onToggleShuffle: () -> Unit,
) {
    val skipIconSize = if (isLandscape) 30.dp else 36.dp
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TransportCell { ShuffleButton(isShuffle, colors.accent, onToggleShuffle) }
        TransportCell { BumpingSkipButton(Icons.Default.SkipPrevious, "Previous", skipIconSize, onSkipPrevious) }
        TransportCell {
            SeekArrowButton(forward = false, tint = MaterialTheme.colorScheme.onSurfaceVariant, onClick = {
                onSeekBy(-SEEK_STEP_MS)
            })
        }
        PlayPauseButton(isPlaying, isLandscape, colors.accent, colors.onAccent, onPlayPause)
        TransportCell {
            SeekArrowButton(forward = true, tint = MaterialTheme.colorScheme.onSurfaceVariant, onClick = {
                onSeekBy(SEEK_STEP_MS)
            })
        }
        TransportCell { BumpingSkipButton(Icons.Default.SkipNext, "Next", skipIconSize, onSkipNext) }
        TransportCell { RepeatButton(repeatMode, colors.accent, onToggleRepeat) }
    }
}

@Composable
private fun RowScope.TransportCell(content: @Composable BoxScope.() -> Unit) {
    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center, content = content)
}

// Mirror-flips across its vertical axis and back on every tap, which for this symmetric two-arrow
// glyph reads as the arrows crossing over to the opposite side and returning.
@Composable
private fun ShuffleButton(
    isShuffle: Boolean,
    accent: Color,
    onToggle: () -> Unit,
) {
    val tint by animateColorAsState(
        targetValue = if (isShuffle) accent else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "shuffle_tint",
    )
    val flip = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    BouncyIconButton(
        onClick = {
            scope.launch {
                flip.animateTo(1f, tween(SHUFFLE_FLIP_DURATION_MS))
                flip.animateTo(0f, tween(SHUFFLE_FLIP_DURATION_MS))
            }
            onToggle()
        },
        modifier = Modifier.semantics { stateDescription = if (isShuffle) "On" else "Off" },
    ) {
        Icon(
            imageVector = Icons.Default.Shuffle,
            contentDescription = "Shuffle",
            tint = tint,
            modifier = Modifier.graphicsLayer { scaleX = 1f - 2f * flip.value },
        )
    }
}

// Bumps a little bigger then settles back, on every tap.
@Composable
private fun BumpingSkipButton(
    icon: ImageVector,
    description: String,
    iconSize: Dp,
    onClick: () -> Unit,
) {
    val bump = remember { Animatable(1f) }
    var taps by remember { mutableIntStateOf(0) }
    LaunchedEffect(taps) {
        if (taps > 0) {
            bump.animateTo(SKIP_BUMP_SCALE, tween(SKIP_BUMP_DURATION_MS))
            bump.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
        }
    }
    BouncyIconButton(onClick = {
        taps++
        onClick()
    }) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier =
                Modifier
                    .size(iconSize)
                    .graphicsLayer {
                        scaleX = bump.value
                        scaleY = bump.value
                    },
        )
    }
}

// Fixed size, no weight, so it always sits exactly between the two sets of three equal cells.
// Bounces on press like every other transport button, and morphs its own glyph between the two
// bars and the triangle rather than crossfading between two separate icons.
@Composable
private fun PlayPauseButton(
    isPlaying: Boolean,
    isLandscape: Boolean,
    accent: Color,
    onAccent: Color,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.88f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessHigh),
        label = "fab_press_scale",
    )
    FilledIconButton(
        onClick = onClick,
        interactionSource = interactionSource,
        modifier =
            Modifier
                .size(if (isLandscape) 56.dp else 68.dp)
                .semantics { contentDescription = if (isPlaying) "Pause" else "Play" }
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                },
        shape = CircleShape,
        colors = IconButtonDefaults.filledIconButtonColors(containerColor = accent, contentColor = onAccent),
    ) {
        MorphingPlayPauseIcon(
            isPlaying = isPlaying,
            tint = onAccent,
            modifier = Modifier.size(if (isLandscape) 26.dp else 30.dp),
        )
    }
}

// OFF shows just "1", REPEAT_ONE morphs a ring of arrows in around it, REPEAT_ALL fades the "1"
// back out leaving just the ring -- see [RepeatModeIcon].
@Composable
private fun RepeatButton(
    repeatMode: Int,
    accent: Color,
    onToggle: () -> Unit,
) {
    val tint by animateColorAsState(
        targetValue = if (repeatMode != Player.REPEAT_MODE_OFF) accent else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "repeat_tint",
    )
    BouncyIconButton(onClick = onToggle) {
        RepeatModeIcon(repeatMode = repeatMode, tint = tint)
    }
}
