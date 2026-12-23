package com.vui.vaporwave.theme

import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec
import com.materialkolor.material3.dynamicColorScheme

private const val NEUTRAL_SATURATION_FACTOR = 0.3f

private val OledCardGray = Color(0xFF121212)
private val OledSeekbarGray = Color(0xFF1E1E1E)

val VaporwaveDarkColorScheme =
    darkColorScheme(
        primary = VaporPink,
        onPrimary = Color(0xFF380036),
        primaryContainer = VaporPinkDark,
        onPrimaryContainer = VaporPinkLight,
        secondary = VaporCyan,
        onSecondary = Color(0xFF003646),
        secondaryContainer = VaporCyanDark,
        onSecondaryContainer = VaporCyanLight,
        tertiary = VaporMint,
        onTertiary = Color(0xFF003821),
        tertiaryContainer = VaporMintDark,
        onTertiaryContainer = VaporMintLight,
        background = VaporVoid,
        onBackground = VaporOnSurface,
        surface = VaporSurface,
        onSurface = VaporOnSurface,
        surfaceVariant = VaporSurfaceVariant,
        onSurfaceVariant = VaporOnSurfaceVariant,
        surfaceContainerLowest = VaporVoid,
        surfaceContainerLow = lerp(VaporSurface, VaporSurfaceContainer, 0.5f),
        surfaceContainer = VaporSurfaceContainer,
        surfaceContainerHigh = VaporSurfaceContainerHigh,
        surfaceContainerHighest = VaporSurfaceContainerHighest,
        surfaceDim = VaporVoid,
        surfaceBright = VaporSurfaceContainerHighest,
        inverseSurface = VaporOnSurface,
        inverseOnSurface = VaporVoid,
        inversePrimary = PastelPink,
        outline = VaporOutline,
        outlineVariant = VaporOutlineVariant,
    )

val VaporwaveLightColorScheme =
    lightColorScheme(
        primary = PastelPink,
        onPrimary = Color.White,
        primaryContainer = PastelPinkContainer,
        onPrimaryContainer = Color(0xFF3B002D),
        secondary = PastelCyan,
        onSecondary = Color.White,
        secondaryContainer = PastelCyanContainer,
        onSecondaryContainer = Color(0xFF001F29),
        tertiary = Color(0xFF006C4C),
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFF88F8C8),
        onTertiaryContainer = Color(0xFF002114),
        background = LightSurface,
        onBackground = Color(0xFF1F1A24),
        surface = LightSurface,
        onSurface = Color(0xFF1F1A24),
        surfaceVariant = Color(0xFFEADBEC),
        onSurfaceVariant = Color(0xFF4C444F),
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = Color(0xFFF8F1FA),
        surfaceContainer = LightSurfaceContainer,
        surfaceContainerHigh = Color(0xFFEEE7F1),
        surfaceContainerHighest = Color(0xFFE8E1EB),
        surfaceDim = Color(0xFFDFD8E2),
        surfaceBright = LightSurface,
        inverseSurface = Color(0xFF342F39),
        inverseOnSurface = Color(0xFFF8EEFB),
        inversePrimary = VaporPink,
        outline = Color(0xFF7E7381),
        outlineVariant = Color(0xFFD0C3D2),
    )

// Material Kolor 6 defaults to the 2025 colour spec; pinned to 2021 so custom theme colours look
// exactly as they did on Kolor 4/5.
private val SPEC = ColorSpec.SpecVersion.SPEC_2021

// Building a custom scheme runs two palette generations and 17 colour edits; the last few are kept
// so flipping between light and dark does not redo them.
private const val CUSTOM_SCHEME_CACHE_SIZE = 4
private val customSchemeCache =
    object : LinkedHashMap<Pair<Int, Boolean>, ColorScheme>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Pair<Int, Boolean>, ColorScheme>) =
            size > CUSTOM_SCHEME_CACHE_SIZE
    }

/**
 * A full Material 3 scheme generated from one colour. The accent colours (primary, secondary,
 * tertiary and their containers) come from the standard Material You style. The neutrals --
 * background, cards, surfaces, text and outlines -- come from the same seed's "neutral" style
 * instead: they share the exact same tones, so contrast is unchanged, but they carry almost no
 * colour. With the standard style a strong colour (green especially) visibly tinted every surface,
 * so white backgrounds weren't white any more.
 */
private fun customColorScheme(
    seed: Color,
    dark: Boolean,
): ColorScheme =
    customSchemeCache.getOrPut(seed.toArgb() to dark) {
        buildCustomColorScheme(seed, dark)
    }

private fun buildCustomColorScheme(
    seed: Color,
    dark: Boolean,
): ColorScheme {
    val accents =
        dynamicColorScheme(seedColor = seed, isDark = dark, style = PaletteStyle.TonalSpot, specVersion = SPEC)
    val neutrals = dynamicColorScheme(seedColor = seed, isDark = dark, style = PaletteStyle.Neutral, specVersion = SPEC)

    // Taken a step further: what little colour the neutral style still carries is cut by about
    // two thirds, leaving surfaces that read as plain white / grey / black with only a faint hint.
    fun quiet(color: Color): Color {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(color.toArgb(), hsv)
        hsv[1] *= NEUTRAL_SATURATION_FACTOR
        return Color(android.graphics.Color.HSVToColor(hsv))
    }
    return accents.copy(
        background = quiet(neutrals.background),
        onBackground = quiet(neutrals.onBackground),
        surface = quiet(neutrals.surface),
        onSurface = quiet(neutrals.onSurface),
        surfaceVariant = quiet(neutrals.surfaceVariant),
        onSurfaceVariant = quiet(neutrals.onSurfaceVariant),
        inverseSurface = quiet(neutrals.inverseSurface),
        inverseOnSurface = quiet(neutrals.inverseOnSurface),
        outline = quiet(neutrals.outline),
        outlineVariant = quiet(neutrals.outlineVariant),
        surfaceBright = quiet(neutrals.surfaceBright),
        surfaceDim = quiet(neutrals.surfaceDim),
        surfaceContainer = quiet(neutrals.surfaceContainer),
        surfaceContainerLow = quiet(neutrals.surfaceContainerLow),
        surfaceContainerLowest = quiet(neutrals.surfaceContainerLowest),
        surfaceContainerHigh = quiet(neutrals.surfaceContainerHigh),
        surfaceContainerHighest = quiet(neutrals.surfaceContainerHighest),
    )
}

@Composable
fun VaporwaveTheme(
    darkTheme: Boolean = true, // Default to stunning dark aesthetic
    useVaporwaveTheme: Boolean = true, // Neon palette -- takes priority over Material You below
    useDynamicColor: Boolean = false, // Set to true to use Android 12+ wallpaper colors
    useOledBlack: Boolean = false, // Pure black surfaces/background, only meaningful while dark
    customColor: Int? = null, // The user's picked theme colour for the current mode (ARGB), if any
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    // Remembered because dynamicDark/LightColorScheme build a whole ColorScheme from the
    // wallpaper palette on each call; without this it re-runs on every recomposition of the
    // theme, which wraps the entire app.
    val colorScheme =
        remember(darkTheme, useVaporwaveTheme, useDynamicColor, useOledBlack, customColor, context) {
            // Neon and Material You are two different ways of picking a whole palette -- they can't
            // both apply at once, so Neon wins when both are on (Material You has nothing to do in
            // that case; SettingsScreen dims its toggle to make that explicit rather than silent).
            val base =
                when {
                    useVaporwaveTheme -> {
                        if (darkTheme) VaporwaveDarkColorScheme else VaporwaveLightColorScheme
                    }

                    useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
                    }

                    // The user's own colour, run through the same kind of palette generation Material You uses
                    // (Neon and Material You both outrank it; Settings greys its row out while either is on).
                    customColor != null -> {
                        customColorScheme(Color(customColor), darkTheme)
                    }

                    // Neither Neon nor Material You (or Material You unavailable pre-Android 12): a
                    // plain, unbranded Material 3 baseline rather than silently falling back to neon.
                    darkTheme -> {
                        darkColorScheme()
                    }

                    else -> {
                        lightColorScheme()
                    }
                }

            if (useOledBlack && darkTheme) {
                // background/surface go pure black (the actual OLED power-saving win); Card
                // containers (surfaceContainer/Low/High) go dark gray instead, so they're still
                // visible against that black backdrop. surfaceContainerHighest is kept as its own,
                // slightly lighter gray -- it's what the seek bar's unseeked track (and the volume
                // slider) are themed off, and that one was asked to stay at the original shade
                // rather than following the cards' later darkening.
                base.copy(
                    background = Color.Black,
                    surface = Color.Black,
                    surfaceDim = Color.Black,
                    surfaceContainerLowest = Color.Black,
                    surfaceContainer = OledCardGray,
                    surfaceContainerLow = OledCardGray,
                    surfaceContainerHigh = OledCardGray,
                    surfaceContainerHighest = OledSeekbarGray,
                )
            } else {
                base
            }
        }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content,
    )
}
