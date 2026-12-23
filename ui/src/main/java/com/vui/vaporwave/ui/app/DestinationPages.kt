package com.vui.vaporwave.ui.app

import android.net.Uri
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vui.vaporwave.ui.playback.LyricsState
import com.vui.vaporwave.ui.playback.PlaybackEffects
import com.vui.vaporwave.ui.playback.PlaybackStatus
import com.vui.vaporwave.ui.playback.QueueController
import com.vui.vaporwave.ui.playback.TransportControls
import com.vui.vaporwave.ui.rememberIsLandscape
import com.vui.vaporwave.ui.screens.FilesScreen
import com.vui.vaporwave.ui.screens.effects.EffectsScreen
import com.vui.vaporwave.ui.screens.library.LibraryScreen
import com.vui.vaporwave.ui.screens.settings.AppearanceActions
import com.vui.vaporwave.ui.screens.settings.AppearanceState
import com.vui.vaporwave.ui.screens.settings.SettingsScreen
import com.vui.vaporwave.ui.state.LibraryState
import com.vui.vaporwave.ui.state.NavigationState
import com.vui.vaporwave.ui.state.ThemeSettings
import com.vui.vaporwave.ui.state.UserData
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/**
 * The app's top-level pages. Each collects only the ViewModel state it shows, so a scan finishing
 * or a settings toggle recomposes its own page rather than the whole app.
 */
@Composable
fun LibraryPage(
    playback: PlaybackStatus,
    navigation: NavigationState,
    userData: UserData,
    library: LibraryState,
    playbackQueue: QueueController,
    transport: TransportControls,
    reachability: ReachabilityState,
    tracksListState: LazyListState,
    tracksJumpSignal: Int,
    onPickAudioFile: () -> Unit,
) {
    val isLandscape = rememberIsLandscape()
    val currentLibraryTab by navigation.currentLibraryTab.collectAsStateWithLifecycle()

    LibraryScreen(
        currentTab = currentLibraryTab,
        onTabChange = { navigation.setCurrentLibraryTab(it) },
        onSwipeDetect = { navigation.dismissSwipeHint() },
        reachabilityPullProgress = { reachability.pullProgress.floatValue },
        onPullProgressChange = { reachability.pullProgress.floatValue = it },
        isReachabilityLocked = reachability.isActive(isLandscape),
        scrollToTracksSignal = tracksJumpSignal,
    ) { tab ->
        LibraryTabContent(
            tab,
            playback,
            navigation,
            userData,
            library,
            playbackQueue,
            transport,
            tracksListState,
            onPickAudioFile,
        )
    }
}

@Composable
fun FilesPage(
    userData: UserData,
    onOpenAndPlayUri: (Uri) -> Unit,
    onPickAudioFile: () -> Unit,
) {
    val recentlyOpenedFiles by userData.recentlyOpenedFiles.collectAsStateWithLifecycle()
    FilesScreen(
        onOpenFilePicker = onPickAudioFile,
        recentlyOpenedFiles = remember(recentlyOpenedFiles) { (recentlyOpenedFiles).toImmutableList() },
        onOpenRecentFile = { uri -> onOpenAndPlayUri(uri) },
        onRemoveRecentFile = { uri -> userData.removeRecentlyOpenedFile(uri) },
    )
}

@Composable
fun EffectsPage(effects: PlaybackEffects) {
    val playbackSpeed by effects.playbackSpeed.collectAsStateWithLifecycle()
    val playbackPitch by effects.playbackPitch.collectAsStateWithLifecycle()
    val isEqEnabled by effects.isEqEnabled.collectAsStateWithLifecycle()
    val eqBandGains by effects.eqBandGains.collectAsStateWithLifecycle()
    EffectsScreen(
        currentSpeed = playbackSpeed,
        currentPitch = playbackPitch,
        onSetSpeedAndPitch = { speed, pitch -> effects.setSpeedAndPitch(speed, pitch) },
        isEqEnabled = isEqEnabled,
        eqBandGains = remember(eqBandGains) { (eqBandGains).toImmutableList() },
        onSetEqualizer = { enabled, gains -> effects.setEqualizer(enabled, gains) },
    )
}

@Composable
fun SettingsPage(
    theme: ThemeSettings,
    library: LibraryState,
    lyricsState: LyricsState,
    onLoadTracks: (Boolean) -> Unit,
    onOpenColourPicker: () -> Unit,
    onGrantLyricsFolderAccess: () -> Unit,
) {
    val themeMode by theme.themeMode.collectAsStateWithLifecycle()
    val choices by theme.choices.collectAsStateWithLifecycle()
    val useOledBlack by theme.useOledBlack.collectAsStateWithLifecycle()
    val artworkColorsNoteVisible by theme.artworkColorsNoteVisible.collectAsStateWithLifecycle()
    val skipSplashScreen by theme.skipSplashScreen.collectAsStateWithLifecycle()
    val lyricsTreeUri by lyricsState.lyricsTreeUri.collectAsStateWithLifecycle()
    val isScanning by library.isScanning.collectAsStateWithLifecycle()
    val isEffectivelyDark = themeMode.isEffectivelyDark()

    val actions =
        remember(theme, library, lyricsState, onLoadTracks, onOpenColourPicker) {
            AppearanceActions(
                onSetThemeMode = { theme.setThemeMode(it) },
                onToggleVaporwaveTheme = { theme.setUseVaporwaveTheme(it) },
                onToggleMaterialYou = { theme.setUseMaterialYou(it) },
                onToggleOledBlack = { theme.setUseOledBlack(it) },
                onToggleArtworkColors = { theme.setUseArtworkColors(it) },
                onOpenColourPicker = onOpenColourPicker,
                onDismissArtworkColorsNote = { theme.dismissArtworkColorsNote() },
                onToggleSkipSplashScreen = { theme.setSkipSplashScreen(it) },
            )
        }
    SettingsScreen(
        appearance =
            AppearanceState(
                themeMode = themeMode,
                useVaporwaveTheme = choices.useVaporwaveTheme,
                useMaterialYou = choices.useMaterialYou,
                useOledBlack = useOledBlack,
                useArtworkColors = choices.useArtworkColors,
                customThemeColor = choices.customTheme.colorFor(isEffectivelyDark),
                otherModeHasCustomColor = choices.customTheme.colorFor(!isEffectivelyDark) != null,
                artworkColorsNoteVisible = artworkColorsNoteVisible,
                skipSplashScreen = skipSplashScreen,
                isEffectivelyDark = isEffectivelyDark,
            ),
        appearanceActions = actions,
        hasLyricsFolderAccess = lyricsTreeUri != null,
        onGrantLyricsFolderAccess = onGrantLyricsFolderAccess,
        isScanningLibrary = isScanning,
        onRescanLibrary = { onLoadTracks(true) },
    )
}
