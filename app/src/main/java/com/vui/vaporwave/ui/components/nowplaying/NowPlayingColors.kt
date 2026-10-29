package com.vui.vaporwave.ui.components.nowplaying

import androidx.compose.animation.animateColorAsState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.theme.VaporCyan
import com.vui.vaporwave.theme.VaporPink
import com.vui.vaporwave.ui.rememberArtworkAccent

/** Colours the sheet derives from the artwork and the active theme. */
@Immutable
internal class NowPlayingColors(
    val accent: Color,
    val onAccent: Color,
    val isLightSurface: Boolean,
    val glowAmbient: Color,
    val glowSpot: Color
)

@Composable
internal fun rememberNowPlayingColors(track: AudioTrack, useArtworkColors: Boolean, useThemeGlow: Boolean): NowPlayingColors {
    // The artwork's own colour drives the glow, play button and active toggles -- unless the
    // setting is off, or Neon / Material You is overriding the palette (the caller folds that
    // into [useArtworkColors]), in which case it's the theme's primary as before.
    // Always extracted: the glow takes the artwork's colour whatever the settings or theme say. Only
    // the other elements (play button, toggles, seek bar) depend on [useArtworkColors].
    val artworkAccent = rememberArtworkAccent(track.artworkUri, true)
    val accent by animateColorAsState(
        targetValue = if (useArtworkColors) artworkAccent ?: MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary,
        label = "np_accent"
    )
    val onAccent = if (accent.luminance() > 0.5f) Color.Black else Color.White
    val usingArtworkAccent = useArtworkColors && artworkAccent != null
    // The glow's colour: always the artwork's; failing that the theme's own (Neon's pink, Material You's or
    // the custom colour's primary), else the default pink and cyan. The theme's secondary isn't used: in a
    // generated palette it's a muted grey, which turned the strongest part of the glow colourless.
    val themePrimary = MaterialTheme.colorScheme.primary
    val isLightSurface = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    // The artwork's own colour; only artwork with no usable colour (greyscale, or none) falls back.
    val glowBase: Color? = when {
        artworkAccent != null -> artworkAccent
        useThemeGlow -> themePrimary
        else -> null
    }

    // On a light background a glow has to be much more saturated to be seen at all, so in light mode
    // the colour is pushed to a vivid, mid-bright version of itself.
    fun vivid(color: Color): Color {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(color.toArgb(), hsv)
        hsv[1] = hsv[1].coerceAtLeast(0.62f)
        hsv[2] = hsv[2].coerceIn(0.6f, 0.92f)
        return Color(android.graphics.Color.HSVToColor(hsv))
    }
    val glowAmbientColor = (glowBase ?: VaporPink).let { if (isLightSurface) vivid(it) else it }
    val glowSpotColor = (glowBase?.let { lerp(it, Color.White, 0.35f) } ?: VaporCyan)
        .let { if (isLightSurface) vivid(glowBase ?: VaporCyan) else it }
    return NowPlayingColors(accent, onAccent, isLightSurface, glowAmbientColor, glowSpotColor)
}
