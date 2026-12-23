package com.vui.vaporwave.ui.app

import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vui.vaporwave.model.AppDestination
import com.vui.vaporwave.ui.MusicViewModel
import com.vui.vaporwave.ui.state.MetadataEditing
import com.vui.vaporwave.ui.state.NavigationState
import com.vui.vaporwave.ui.state.ThemeSettings

/**
 * The app once the splash is done: the shared state holders, the Scaffold (top bar, mini player,
 * pages) and every overlay layered above it. Each piece collects only the ViewModel state it
 * shows, so a change to one (a scan finishing, a settings toggle, the playing track) recomposes
 * just that piece instead of this whole function.
 */
@Composable
fun MainApp(
    viewModel: MusicViewModel,
    onOpenSystemEqualizer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state =
        rememberMainAppState(
            viewModel.playback,
            viewModel.metadata,
            viewModel.lyricsState,
            viewModel.navigation,
            viewModel::loadTracks,
            viewModel::openAndPlayUri,
        )
    MainAppEffects(viewModel.navigation, viewModel.metadata, viewModel.theme, state)
    Box(
        modifier =
            modifier
                .fillMaxSize()
                .onSizeChanged { state.sheet.containerHeightPx = it.height.toFloat() },
    ) {
        MainAppPages(
            viewModel.playback,
            viewModel.navigation,
            viewModel.userData,
            viewModel.library,
            viewModel.theme,
            viewModel.lyricsState,
            viewModel.effects,
            viewModel.playbackQueue,
            viewModel.transport,
            viewModel::loadTracks,
            viewModel::openAndPlayUri,
            state,
            onOpenSystemEqualizer,
        )
        AppDialogs(
            viewModel.theme,
            viewModel.userData,
            viewModel.library,
            state.showColourPicker,
            onDismissColourPicker = { state.showColourPicker = false },
        )
        MainAppOverlays(
            viewModel.playback,
            viewModel.navigation,
            viewModel.userData,
            viewModel.library,
            viewModel.theme,
            viewModel.lyricsState,
            viewModel.effects,
            viewModel.playbackQueue,
            viewModel.transport,
            viewModel.metadata,
            viewModel::fetchExtendedMetadata,
            viewModel::deleteTrack,
            state.sheet,
            state.reachability,
            state.handoff,
        )
    }
}

/**
 * "Now Playing keeps using album art colours" note: counts a showing when Settings is on screen
 * while a custom theme colour is active alongside Album Art Colors.
 */
@Composable
private fun ArtworkColorsNoteEffect(
    theme: ThemeSettings,
    navigation: NavigationState,
) {
    val destination by navigation.currentDestination.collectAsStateWithLifecycle()
    val choices by theme.choices.collectAsStateWithLifecycle()
    val customColorActive = choices.customColourOverriddenByArtwork(Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
    LaunchedEffect(customColorActive, destination) {
        theme.updateArtworkColorsNote(
            active = customColorActive,
            onSettings = destination == AppDestination.SETTINGS,
        )
    }
}

@Composable
private fun MainAppEffects(
    navigation: NavigationState,
    metadata: MetadataEditing,
    theme: ThemeSettings,
    state: MainAppState,
) {
    HandoffEffects(navigation, state.handoff)
    AppBackHandlers(
        navigation,
        metadata,
        state.handoff,
        onJumpToTracks = { state.tracksJumpSignal++ },
    )
    ArtworkColorsNoteEffect(theme, navigation)
}
