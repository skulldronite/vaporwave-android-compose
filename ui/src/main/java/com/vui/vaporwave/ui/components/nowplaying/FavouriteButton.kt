package com.vui.vaporwave.ui.components.nowplaying

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.theme.VaporPink
import kotlinx.coroutines.launch

private const val HEART_START_SCALE = 0.5f
private const val HEART_START_ROTATION = -20f
private const val HEART_RING_DURATION_MS = 450

@Composable
internal fun FavouriteButton(
    isFavourite: Boolean,
    onToggleFavourite: () -> Unit,
) {
    // A small celebration when a tap favourites the track: a bounce, a little wiggle and a
    // ring pulsing outward and fading. Opening the sheet on a favourite, or skipping onto
    // one, just shows the icon, and an unfavourite is a plain icon swap.
    val heartScale = remember { Animatable(1f) }
    val heartRotation = remember { Animatable(0f) }
    val heartRingProgress = remember { Animatable(0f) }
    var tapCount by remember { mutableIntStateOf(0) }
    var celebrateOnTap by remember { mutableStateOf(false) }
    LaunchedEffect(tapCount) {
        heartScale.snapTo(if (celebrateOnTap) HEART_START_SCALE else 1f)
        heartRotation.snapTo(if (celebrateOnTap) HEART_START_ROTATION else 0f)
        heartRingProgress.snapTo(0f)
        if (celebrateOnTap) {
            launch {
                heartScale.animateTo(
                    1f,
                    spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
                )
            }
            launch {
                heartRotation.animateTo(
                    0f,
                    spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
                )
            }
            launch {
                heartRingProgress.animateTo(1f, tween(HEART_RING_DURATION_MS, easing = FastOutSlowInEasing))
            }
        }
    }
    Box(contentAlignment = Alignment.Center) {
        // The ring progress is read while drawing, so the animation never recomposes these controls.
        FavouriteRing { heartRingProgress.value }

        IconButton(
            onClick = {
                celebrateOnTap = !isFavourite
                tapCount++
                onToggleFavourite()
            },
        ) {
            Icon(
                imageVector = if (isFavourite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                contentDescription = if (isFavourite) "Remove from Favourites" else "Add to Favourites",
                tint = if (isFavourite) VaporPink else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier =
                    Modifier
                        .size(28.dp)
                        .graphicsLayer {
                            scaleX = heartScale.value
                            scaleY = heartScale.value
                            rotationZ = heartRotation.value
                        },
            )
        }
    }
}

@Composable
private fun FavouriteRing(progressProvider: () -> Float) {
    Canvas(modifier = Modifier.size(48.dp)) {
        val progress = progressProvider()
        if (progress > 0f && progress < 1f) {
            drawCircle(
                color = VaporPink.copy(alpha = (1f - progress) * 0.6f),
                radius = size.minDimension / 2f * (0.35f + progress * 0.65f),
                style = Stroke(width = size.minDimension * 0.05f),
            )
        }
    }
}
