package com.vui.vaporwave.ui.screens.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.model.ThemeMode

@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    onSetThemeMode: (ThemeMode) -> Unit,
    useVaporwaveTheme: Boolean,
    onToggleVaporwaveTheme: (Boolean) -> Unit,
    useMaterialYou: Boolean,
    onToggleMaterialYou: (Boolean) -> Unit,
    useOledBlack: Boolean,
    onToggleOledBlack: (Boolean) -> Unit,
    useArtworkColors: Boolean,
    onToggleArtworkColors: (Boolean) -> Unit,
    /** The custom theme colour set for whichever mode (light/dark) is showing now, if any. */
    customThemeColor: Int?,
    /** Whether the *other* mode has a custom colour too -- shown as a small dot on the icon. */
    otherModeHasCustomColor: Boolean,
    onOpenColourPicker: () -> Unit,
    /** The "Now Playing keeps using album art colours" note (see MusicViewModel). */
    artworkColorsNoteVisible: Boolean,
    onDismissArtworkColorsNote: () -> Unit,
    skipSplashScreen: Boolean,
    onToggleSkipSplashScreen: (Boolean) -> Unit,
    // Whether dark colors are actually showing right now -- resolves ThemeMode.SYSTEM against
    // the device's current day/night state, since OLED black only makes sense while dark is
    // actually on screen, including when that's because the system itself is in dark mode.
    isEffectivelyDark: Boolean,
    hasLyricsFolderAccess: Boolean,
    onGrantLyricsFolderAccess: () -> Unit,
    onRescanLibrary: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            // Padding goes *inside* the scroll: outside it, the 16dp margin clipped scrolled
            // content short of the top and bottom edges, leaving a visible opaque strip there.
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        AppearanceCard(
            themeMode = themeMode,
            onSetThemeMode = onSetThemeMode,
            useVaporwaveTheme = useVaporwaveTheme,
            onToggleVaporwaveTheme = onToggleVaporwaveTheme,
            useMaterialYou = useMaterialYou,
            onToggleMaterialYou = onToggleMaterialYou,
            useOledBlack = useOledBlack,
            onToggleOledBlack = onToggleOledBlack,
            useArtworkColors = useArtworkColors,
            onToggleArtworkColors = onToggleArtworkColors,
            customThemeColor = customThemeColor,
            otherModeHasCustomColor = otherModeHasCustomColor,
            onOpenColourPicker = onOpenColourPicker,
            artworkColorsNoteVisible = artworkColorsNoteVisible,
            onDismissArtworkColorsNote = onDismissArtworkColorsNote,
            skipSplashScreen = skipSplashScreen,
            onToggleSkipSplashScreen = onToggleSkipSplashScreen,
            isEffectivelyDark = isEffectivelyDark
        )

        Spacer(modifier = Modifier.height(16.dp))
        LibraryScanCard(onRescanLibrary)

        Spacer(modifier = Modifier.height(16.dp))
        LyricsFolderCard(hasLyricsFolderAccess, onGrantLyricsFolderAccess)

        Spacer(modifier = Modifier.height(16.dp))
        AboutCard()
    }
}
