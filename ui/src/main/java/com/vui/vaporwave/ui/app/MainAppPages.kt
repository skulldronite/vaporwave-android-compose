package com.vui.vaporwave.ui.app

import android.net.Uri
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.vui.vaporwave.ui.playback.LyricsState
import com.vui.vaporwave.ui.playback.PlaybackEffects
import com.vui.vaporwave.ui.playback.PlaybackStatus
import com.vui.vaporwave.ui.playback.QueueController
import com.vui.vaporwave.ui.playback.TransportControls
import com.vui.vaporwave.ui.state.LibraryState
import com.vui.vaporwave.ui.state.NavigationState
import com.vui.vaporwave.ui.state.ThemeSettings
import com.vui.vaporwave.ui.state.UserData

@Composable
internal fun MainAppPages(
    playback: PlaybackStatus,
    navigation: NavigationState,
    userData: UserData,
    library: LibraryState,
    theme: ThemeSettings,
    lyricsState: LyricsState,
    effects: PlaybackEffects,
    playbackQueue: QueueController,
    transport: TransportControls,
    onLoadTracks: (Boolean) -> Unit,
    onOpenAndPlayUri: (Uri) -> Unit,
    state: MainAppState,
    onOpenSystemEqualizer: () -> Unit,
) {
    AppScaffold(
        topBar = {
            AppTopBar(
                navigation,
                state.reachability,
                onOpenSystemEqualizer,
            )
        },
        bottomBar = {
            AppBottomBar(
                playback,
                navigation,
                transport,
                state.sheet,
            )
        },
    ) { contentModifier ->
        AppPages(
            playback,
            navigation,
            userData,
            library,
            theme,
            lyricsState,
            effects,
            playbackQueue,
            transport,
            onLoadTracks,
            onOpenAndPlayUri,
            state.reachability,
            state.tracksListState,
            state.tracksJumpSignal,
            state.launchers,
            onShowColourPicker = { state.showColourPicker = true },
            modifier = contentModifier,
        )
    }
}

@Composable
private fun AppPages(
    playback: PlaybackStatus,
    navigation: NavigationState,
    userData: UserData,
    library: LibraryState,
    theme: ThemeSettings,
    lyricsState: LyricsState,
    effects: PlaybackEffects,
    playbackQueue: QueueController,
    transport: TransportControls,
    onLoadTracks: (Boolean) -> Unit,
    onOpenAndPlayUri: (Uri) -> Unit,
    reachability: ReachabilityState,
    tracksListState: LazyListState,
    tracksJumpSignal: Int,
    launchers: AppLaunchers,
    onShowColourPicker: () -> Unit,
    modifier: Modifier = Modifier,
) {
    DestinationHost(
        navigation = navigation,
        reachability = reachability,
        warmUpContent = {
            FilesPage(userData, onOpenAndPlayUri, launchers.pickAudioFile)
            EffectsPage(effects)
            SettingsPage(
                theme,
                library,
                lyricsState,
                onLoadTracks,
                onShowColourPicker,
                launchers.grantLyricsFolderAccess,
            )
        },
        libraryContent = {
            LibraryPage(
                playback,
                navigation,
                userData,
                library,
                playbackQueue,
                transport,
                reachability,
                tracksListState,
                tracksJumpSignal,
                launchers.pickAudioFile,
            )
        },
        filesContent = {
            FilesPage(
                userData,
                onOpenAndPlayUri,
                launchers.pickAudioFile,
            )
        },
        effectsContent = { EffectsPage(effects) },
        settingsContent = {
            SettingsPage(
                theme,
                library,
                lyricsState,
                onLoadTracks,
                onShowColourPicker,
                launchers.grantLyricsFolderAccess,
            )
        },
        modifier = modifier,
    )
}
