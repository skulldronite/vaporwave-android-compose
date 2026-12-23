package com.vui.vaporwave.ui.components.nowplaying

import androidx.compose.animation.animateColorAsState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.theme.VaporCyan
import com.vui.vaporwave.theme.VaporPink
import com.vui.vaporwave.ui.rememberArtworkAccent

private const val GLOW_WHITE_BLEND = 0.35f
private const val VIVID_MIN_SATURATION = 0.62f
private const val VIVID_MIN_VALUE = 0.6f
private const val VIVID_MAX_VALUE = 0.92f

/** Colours the sheet derives from the artwork and the active theme. */
@Immutable
internal class NowPlayingColors(
    val accent: Color,
    val onAccent: Color,
    val isLightSurface: Boolean,
    val glowAmbient: Color,
    val glowSpot: Color,
)

@Composable
internal fun rememberNowPlayingColors(
    track: AudioTrack,
    useArtworkColors: Boolean,
    useThemeGlow: Boolean,
): NowPlayingColors {
    // Always extracted: the glow takes the artwork's colour whatever the settings or theme say. The
    // play button, toggles and seek bar only do when [useArtworkColors] is on (the caller folds in
    // Neon / Material You overriding the palette); otherwise they use the theme's primary.
    val artworkAccent = rememberArtworkAccent(track.artworkUri)
    val accent by animateColorAsState(
        targetValue =
            if (useArtworkColors) {
                artworkAccent ?: MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.primary
            },
        label = "np_accent",
    )
    val onAccent = if (accent.luminance() > 0.5f) Color.Black else Color.White
    // The glow's colour: always the artwork's; failing that the theme's own (Neon's pink, Material You's or
    // the custom colour's primary), else the default pink and cyan. The theme's secondary isn't used: in a
    // generated palette it's a muted grey, which turned the strongest part of the glow colourless.
    val themePrimary = MaterialTheme.colorScheme.primary
    val isLightSurface = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    // The artwork's own colour; only artwork with no usable colour (greyscale, or none) falls back.
    val glowBase: Color? =
        when {
            artworkAccent != null -> artworkAccent
            useThemeGlow -> themePrimary
            else -> null
        }

    // On a light background a glow has to be much more saturated to be seen at all, so in light mode
    // the colour is pushed to a vivid, mid-bright version of itself.
    val glowAmbientColor = glowColor(glowBase ?: VaporPink, isLightSurface)
    val glowSpotColor = glowSpotColor(glowBase, isLightSurface)
    return NowPlayingColors(accent, onAccent, isLightSurface, glowAmbientColor, glowSpotColor)
}

fun vivid(color: Color): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(color.toArgb(), hsv)
    hsv[1] = hsv[1].coerceAtLeast(VIVID_MIN_SATURATION)
    hsv[2] = hsv[2].coerceIn(VIVID_MIN_VALUE, VIVID_MAX_VALUE)
    return Color(android.graphics.Color.HSVToColor(hsv))
}

private fun glowColor(
    color: Color,
    isLightSurface: Boolean,
): Color = if (isLightSurface) vivid(color) else color

private fun glowSpotColor(
    base: Color?,
    isLightSurface: Boolean,
): Color =
    if (isLightSurface) {
        vivid(base ?: VaporCyan)
    } else {
        base?.let { lerp(it, Color.White, GLOW_WHITE_BLEND) } ?: VaporCyan
    }
