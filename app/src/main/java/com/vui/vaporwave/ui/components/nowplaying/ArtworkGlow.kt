package com.vui.vaporwave.ui.components.nowplaying

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp

/**
 * The coloured halo behind the now-playing artwork. [pulse] (0..1) is read in the draw / layer
 * phase, never during composition, so the breathing animation doesn't recompose the artwork.
 *
 * Android's drop shadow is lit from a fixed point at the top centre of the *screen*, so its
 * coloured "spot" part is thrown away from that point. In portrait the art sits right under it and
 * it falls evenly left/right/bottom; in landscape the art is off to the left, so the glow only
 * showed on the left and bottom. [drawsOwnGlow] (landscape, or a light surface, which needs a far
 * stronger glow than a shadow can give) draws the same look itself instead, centred on the art:
 * soft rounded rings growing outward, each a little fainter than the last.
 */
internal fun Modifier.artworkGlow(
    drawsOwnGlow: Boolean,
    isLightSurface: Boolean,
    ambientColor: Color,
    spotColor: Color,
    pulse: () -> Float
): Modifier = if (drawsOwnGlow) {
    drawBehind {
        val currentPulse = pulse()
        // Portrait's shadow at its peak: a faint, wide, smoothly fading haze that is
        // mostly the cool "spot" colour (a touch of the warm ambient one far out), with no
        // distinct bright edge. It swells while playing and settles back against the art.
        val spread = (if (isLightSurface) 4.dp + 20.dp * currentPulse else 3.dp + 17.dp * currentPulse).toPx()
        val corner = 24.dp.toPx()
        val rings = 24
        val step = spread / rings
        for (i in 0 until rings) {
            val t = (i + 0.5f) / rings
            val g = spread * t
            // Smooth falloff, strongest against the art, gone at the outer edge.
            val fade = (1f - t)
            // A light background needs a far stronger, broader glow to show up.
            val alpha = if (isLightSurface) 0.42f * fade * fade else 0.22f * fade * fade * fade
            drawRoundRect(
                color = lerp(spotColor, ambientColor, t * 0.3f).copy(alpha = alpha),
                topLeft = Offset(-g, -g * 0.25f),
                size = Size(size.width + 2f * g, size.height + g * 1.5f),
                cornerRadius = CornerRadius(corner + g),
                style = Stroke(width = step * 1.15f)
            )
        }
    }
} else {
    // Coloured ambient/spot shadows need a multi-pass fragment shader; keeping elevation modest
    // avoids GPU pipeline stalls during sheet drag gestures. This is what Modifier.shadow does,
    // written as a layer so the elevation can follow [pulse] without recomposing.
    graphicsLayer {
        shadowElevation = (10.dp + 18.dp * pulse()).toPx()
        shape = RoundedCornerShape(24.dp)
        clip = true
        ambientShadowColor = ambientColor
        spotShadowColor = spotColor
    }
}
