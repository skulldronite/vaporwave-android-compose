package com.vui.vaporwave.ui.screens.settings

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import com.vui.vaporwave.model.ThemeMode

/** What the Appearance card shows. */
@Immutable
data class AppearanceState(
    val themeMode: ThemeMode,
    val useVaporwaveTheme: Boolean,
    val useMaterialYou: Boolean,
    val useOledBlack: Boolean,
    val useArtworkColors: Boolean,
    /** The custom theme colour set for whichever mode (light/dark) is showing now, if any. */
    val customThemeColor: Int?,
    /** Whether the *other* mode has a custom colour too -- shown as a small dot on the icon. */
    val otherModeHasCustomColor: Boolean,
    /** The "Now Playing keeps using album art colours" note (see ThemeSettings). */
    val artworkColorsNoteVisible: Boolean,
    val skipSplashScreen: Boolean,
    /** Whether dark colours are actually showing now -- ThemeMode.SYSTEM resolved against the device. */
    val isEffectivelyDark: Boolean,
)

/** What the Appearance card can change. */
@Stable
class AppearanceActions(
    val onSetThemeMode: (ThemeMode) -> Unit,
    val onToggleVaporwaveTheme: (Boolean) -> Unit,
    val onToggleMaterialYou: (Boolean) -> Unit,
    val onToggleOledBlack: (Boolean) -> Unit,
    val onToggleArtworkColors: (Boolean) -> Unit,
    val onOpenColourPicker: () -> Unit,
    val onDismissArtworkColorsNote: () -> Unit,
    val onToggleSkipSplashScreen: (Boolean) -> Unit,
)
