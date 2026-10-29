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
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import kotlinx.coroutines.launch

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
    onToggleShuffle: () -> Unit
) {
    val accent = colors.accent
    val onAccent = colors.onAccent
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Shuffle Button -- mirror-flips across its vertical axis and back on every tap,
        // which for this symmetric two-arrow glyph reads as the arrows crossing over to
        // the opposite side and returning.
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
            val shuffleTint by animateColorAsState(
                targetValue = if (isShuffle) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                label = "shuffle_tint"
            )
            val shuffleFlip = remember { Animatable(0f) }
            val scope = rememberCoroutineScope()
            BouncyIconButton(onClick = {
                scope.launch {
                    shuffleFlip.animateTo(1f, tween(200))
                    shuffleFlip.animateTo(0f, tween(200))
                }
                onToggleShuffle()
            }) {
                Icon(
                    imageVector = Icons.Default.Shuffle,
                    contentDescription = "Shuffle",
                    tint = shuffleTint,
                    modifier = Modifier.graphicsLayer { scaleX = 1f - 2f * shuffleFlip.value }
                )
            }
        }

        // Skip Previous -- bumps a little bigger then settles back, on every tap.
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
            val previousBump = remember { Animatable(1f) }
            var previousBumpTrigger by remember { mutableIntStateOf(0) }
            val scope = rememberCoroutineScope()
            LaunchedEffect(previousBumpTrigger) {
                if (previousBumpTrigger > 0) {
                    previousBump.animateTo(1.25f, tween(120))
                    previousBump.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
                }
            }
            BouncyIconButton(onClick = {
                previousBumpTrigger++
                onSkipPrevious()
            }) {
                Icon(
                    imageVector = Icons.Default.SkipPrevious,
                    contentDescription = "Previous",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .size(if (isLandscape) 30.dp else 36.dp)
                        .graphicsLayer {
                            scaleX = previousBump.value
                            scaleY = previousBump.value
                        }
                )
            }
        }

        // Rewind 5s
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
            SeekArrowButton(
                forward = false,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                onClick = { onSeekBy(-5000L) }
            )
        }

        // Play / Pause FAB -- fixed size, no weight, so it always sits exactly between
        // the two sets of three equal-width cells on either side of it. Bounces on press
        // like every other transport button, and morphs its own glyph between the two
        // bars and the triangle rather than crossfading between two separate icons.
        val fabInteractionSource = remember { MutableInteractionSource() }
        val isFabPressed by fabInteractionSource.collectIsPressedAsState()
        val fabScale by animateFloatAsState(
            targetValue = if (isFabPressed) 0.88f else 1f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessHigh),
            label = "fab_press_scale"
        )
        FilledIconButton(
            onClick = onPlayPause,
            interactionSource = fabInteractionSource,
            modifier = Modifier
                .size(if (isLandscape) 56.dp else 68.dp)
                .graphicsLayer {
                    scaleX = fabScale
                    scaleY = fabScale
                },
            shape = CircleShape,
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = accent,
                contentColor = onAccent
            )
        ) {
            MorphingPlayPauseIcon(
                isPlaying = isPlaying,
                tint = onAccent,
                modifier = Modifier.size(if (isLandscape) 26.dp else 30.dp)
            )
        }

        // Forward 5s
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
            SeekArrowButton(
                forward = true,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                onClick = { onSeekBy(5000L) }
            )
        }

        // Skip Next -- same bump as Previous.
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
            val nextBump = remember { Animatable(1f) }
            var nextBumpTrigger by remember { mutableIntStateOf(0) }
            LaunchedEffect(nextBumpTrigger) {
                if (nextBumpTrigger > 0) {
                    nextBump.animateTo(1.25f, tween(120))
                    nextBump.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
                }
            }
            BouncyIconButton(onClick = {
                nextBumpTrigger++
                onSkipNext()
            }) {
                Icon(
                    imageVector = Icons.Default.SkipNext,
                    contentDescription = "Next",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .size(if (isLandscape) 30.dp else 36.dp)
                        .graphicsLayer {
                            scaleX = nextBump.value
                            scaleY = nextBump.value
                        }
                )
            }
        }

        // Repeat Mode -- OFF shows just "1", REPEAT_ONE morphs a ring of arrows in around
        // it, REPEAT_ALL fades the "1" back out leaving just the ring, and back to OFF
        // fades the ring back out -- see [RepeatModeIcon].
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
            val repeatTint by animateColorAsState(
                targetValue = if (repeatMode != Player.REPEAT_MODE_OFF) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                label = "repeat_tint"
            )
            BouncyIconButton(onClick = onToggleRepeat) {
                RepeatModeIcon(repeatMode = repeatMode, tint = repeatTint)
            }
        }
    }
}
