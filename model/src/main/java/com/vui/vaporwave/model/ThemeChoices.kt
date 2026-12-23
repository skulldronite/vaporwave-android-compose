package com.vui.vaporwave.model

import androidx.compose.runtime.Immutable

/** How Now Playing should be coloured, given the user's theme choices. */
@Immutable
data class NowPlayingStyle(
    /** Tint Now Playing with the playing song's artwork colour. */
    val useArtworkColors: Boolean,
    /** Take the artwork glow's colours from the app theme instead of the default pink and cyan. */
    val useThemeGlow: Boolean,
)

/** The theme choices that decide how Now Playing is coloured. */
@Immutable
data class ThemeChoices(
    val useArtworkColors: Boolean,
    val useVaporwaveTheme: Boolean,
    val useMaterialYou: Boolean,
    val customTheme: CustomThemeSettings,
) {
    /**
     * Neon outranks Material You, which outranks a custom colour, and any of the three is theming
     * the app; artwork colours only apply when none of the first two is. [materialYouAvailable] is
     * whether the device can do Material You at all (Android 12+).
     */
    fun nowPlayingStyle(
        isDark: Boolean,
        materialYouAvailable: Boolean,
    ): NowPlayingStyle {
        val materialYouApplies = useMaterialYou && materialYouAvailable
        return NowPlayingStyle(
            useArtworkColors = useArtworkColors && !useVaporwaveTheme && !materialYouApplies,
            useThemeGlow = useVaporwaveTheme || materialYouApplies || customTheme.colorFor(isDark) != null,
        )
    }

    /**
     * Whether a custom colour is set and being passed over by Now Playing's artwork colours, the
     * situation Settings' "Now Playing keeps using album art colours" note describes.
     */
    fun customColourOverriddenByArtwork(materialYouAvailable: Boolean): Boolean =
        useArtworkColors && !useVaporwaveTheme &&
            !(useMaterialYou && materialYouAvailable) &&
            (customTheme.lightColor != null || customTheme.darkColor != null)
}
