package com.vui.vaporwave.ui.components.nowplaying

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember

private const val PULSE_SETTLE_MS = 200
private const val PULSE_BREATH_MS = 1400

@Composable
internal fun rememberArtworkGlowPulse(isPlaying: Boolean): State<Float> {
    val glowPulse = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(isPlaying) {
        if (isPlaying) {
            // Settles to the bottom of the breath first, so resuming does not make the glow jump.
            animate(initialValue = glowPulse.floatValue, targetValue = 0f, animationSpec = tween(PULSE_SETTLE_MS)) {
                value,
                _,
                ->
                glowPulse.floatValue =
                    value
            }
            animate(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec =
                    infiniteRepeatable(
                        animation = tween(PULSE_BREATH_MS, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse,
                    ),
            ) { value, _ -> glowPulse.floatValue = value }
        }
    }
    return glowPulse
}
