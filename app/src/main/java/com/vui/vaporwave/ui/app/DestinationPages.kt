package com.vui.vaporwave.ui.app

import android.widget.Toast
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.filled.Album
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vui.vaporwave.ui.LibraryDetail
import com.vui.vaporwave.ui.MusicViewModel
import com.vui.vaporwave.ui.rememberIsLandscape
import com.vui.vaporwave.ui.screens.FilesScreen
import com.vui.vaporwave.ui.screens.effects.EffectsScreen
import com.vui.vaporwave.ui.screens.library.LibraryScreen
import com.vui.vaporwave.ui.screens.settings.SettingsScreen

/**
 * The app's top-level pages. Each collects only the ViewModel state it shows, so a scan finishing
 * or a settings toggle recomposes its own page rather than the whole app.
 */
@Composable
fun LibraryPage(
    viewModel: MusicViewModel,
    reachability: ReachabilityState,
    tracksListState: LazyListState,
    tracksJumpSignal: Int,
    onPickAudioFile: () -> Unit
) {
    val context = LocalContext.current
    val isLandscape = rememberIsLandscape()
    val currentTrack by viewModel.currentTrack.collectAsStateWithLifecycle()
    val searchQuery by viewModel.navigation.searchQuery.collectAsStateWithLifecycle()
    val tracks by viewModel.library.filteredTracks.collectAsStateWithLifecycle()
    val allTracks by viewModel.library.allTracks.collectAsStateWithLifecycle()
    val currentLibraryTab by viewModel.navigation.currentLibraryTab.collectAsStateWithLifecycle()
    val favouriteTracks by viewModel.library.favouriteTracks.collectAsStateWithLifecycle()
    val albums by viewModel.library.albums.collectAsStateWithLifecycle()
    val genres by viewModel.library.genres.collectAsStateWithLifecycle()
    val artists by viewModel.library.artists.collectAsStateWithLifecycle()
    val playlists by viewModel.userData.playlists.collectAsStateWithLifecycle()
    val recentlyAddedTracks by viewModel.library.recentlyAddedTracks.collectAsStateWithLifecycle()
    val mostPlayedTracks by viewModel.library.mostPlayedTracks.collectAsStateWithLifecycle()
    val recentlyPlayedTracks by viewModel.library.recentlyPlayedTracks.collectAsStateWithLifecycle()

    LibraryScreen(
        tracks = tracks,
        allTracks = allTracks,
        currentTrack = currentTrack,
        searchQuery = searchQuery,
        favouriteTracks = favouriteTracks,
        albums = albums,
        genres = genres,
        artists = artists,
        playlists = playlists,
        recentlyAddedTracks = recentlyAddedTracks,
        mostPlayedTracks = mostPlayedTracks,
        recentlyPlayedTracks = recentlyPlayedTracks,
        currentTab = currentLibraryTab,
        onTabChanged = { viewModel.navigation.setCurrentLibraryTab(it) },
        onSwipeDetected = { viewModel.navigation.dismissSwipeHint() },
        onTrackClick = { track, context -> viewModel.playbackQueue.playTrack(track, context) },
        onOpenFileClick = onPickAudioFile,
        onShufflePlay = { pool -> viewModel.transport.playRandomAndShuffle(pool) },
        onOpenAlbum = { name -> viewModel.navigation.openLibraryDetail(LibraryDetail.Album(name)) },
        onOpenGenre = { name -> viewModel.navigation.openLibraryDetail(LibraryDetail.Genre(name)) },
        onOpenArtist = { name -> viewModel.navigation.openLibraryDetail(LibraryDetail.Artist(name)) },
        onOpenPlaylist = { id -> viewModel.navigation.openLibraryDetail(LibraryDetail.PlaylistDetail(id)) },
        onOpenSpotlight = { category -> viewModel.navigation.openLibraryDetail(LibraryDetail.Spotlight(category)) },
        onAddToQueue = { track ->
            viewModel.playbackQueue.addToQueue(track)
            Toast.makeText(context, "Added to queue", Toast.LENGTH_SHORT).show()
        },
        onAddToPlaylist = { track -> viewModel.userData.openPlaylistPicker(track) },
        onOpenTrackDetails = { track -> viewModel.navigation.openTrackDetails(track) },
        reachabilityPullProgress = reachability.pullProgress.floatValue,
        onPullProgressChanged = { reachability.pullProgress.floatValue = it },
        isReachabilityLocked = reachability.isActive(isLandscape),
        scrollToTracksSignal = tracksJumpSignal,
        tracksListState = tracksListState
    )
}

@Composable
fun FilesPage(viewModel: MusicViewModel, onPickAudioFile: () -> Unit) {
    val recentlyOpenedFiles by viewModel.userData.recentlyOpenedFiles.collectAsStateWithLifecycle()
    FilesScreen(
        onOpenFilePicker = onPickAudioFile,
        recentlyOpenedFiles = recentlyOpenedFiles,
        onOpenRecentFile = { uri -> viewModel.openAndPlayUri(uri) },
        onRemoveRecentFile = { uri -> viewModel.userData.removeRecentlyOpenedFile(uri) }
    )
}

@Composable
fun EffectsPage(viewModel: MusicViewModel) {
    val playbackSpeed by viewModel.effects.playbackSpeed.collectAsStateWithLifecycle()
    val playbackPitch by viewModel.effects.playbackPitch.collectAsStateWithLifecycle()
    val isSlowedAndReverb by viewModel.effects.isSlowedAndReverb.collectAsStateWithLifecycle()
    val isEqEnabled by viewModel.effects.isEqEnabled.collectAsStateWithLifecycle()
    val eqBandGains by viewModel.effects.eqBandGains.collectAsStateWithLifecycle()
    EffectsScreen(
        currentSpeed = playbackSpeed,
        currentPitch = playbackPitch,
        isSlowedAndReverb = isSlowedAndReverb,
        onSetSpeedAndPitch = { speed, pitch -> viewModel.effects.setSpeedAndPitch(speed, pitch) },
        isEqEnabled = isEqEnabled,
        eqBandGains = eqBandGains,
        onSetEqualizer = { enabled, gains -> viewModel.effects.setEqualizer(enabled, gains) }
    )
}

@Composable
fun SettingsPage(
    viewModel: MusicViewModel,
    onOpenColourPicker: () -> Unit,
    onGrantLyricsFolderAccess: () -> Unit
) {
    val themeMode by viewModel.theme.themeMode.collectAsStateWithLifecycle()
    val useVaporwaveTheme by viewModel.theme.useVaporwaveTheme.collectAsStateWithLifecycle()
    val useMaterialYou by viewModel.theme.useMaterialYou.collectAsStateWithLifecycle()
    val useOledBlack by viewModel.theme.useOledBlack.collectAsStateWithLifecycle()
    val useArtworkColors by viewModel.theme.useArtworkColors.collectAsStateWithLifecycle()
    val customTheme by viewModel.theme.customTheme.collectAsStateWithLifecycle()
    val artworkColorsNoteVisible by viewModel.theme.artworkColorsNoteVisible.collectAsStateWithLifecycle()
    val skipSplashScreen by viewModel.theme.skipSplashScreen.collectAsStateWithLifecycle()
    val lyricsTreeUri by viewModel.lyricsState.lyricsTreeUri.collectAsStateWithLifecycle()
    val isEffectivelyDark = themeMode.isEffectivelyDark()
    SettingsScreen(
        themeMode = themeMode,
        onSetThemeMode = { viewModel.theme.setThemeMode(it) },
        useVaporwaveTheme = useVaporwaveTheme,
        onToggleVaporwaveTheme = { viewModel.theme.setUseVaporwaveTheme(it) },
        useMaterialYou = useMaterialYou,
        onToggleMaterialYou = { viewModel.theme.setUseMaterialYou(it) },
        useOledBlack = useOledBlack,
        onToggleOledBlack = { viewModel.theme.setUseOledBlack(it) },
        useArtworkColors = useArtworkColors,
        onToggleArtworkColors = { viewModel.theme.setUseArtworkColors(it) },
        customThemeColor = customTheme.colorFor(isEffectivelyDark),
        otherModeHasCustomColor = customTheme.colorFor(!isEffectivelyDark) != null,
        onOpenColourPicker = onOpenColourPicker,
        artworkColorsNoteVisible = artworkColorsNoteVisible,
        onDismissArtworkColorsNote = { viewModel.theme.dismissArtworkColorsNote() },
        skipSplashScreen = skipSplashScreen,
        onToggleSkipSplashScreen = { viewModel.theme.setSkipSplashScreen(it) },
        isEffectivelyDark = isEffectivelyDark,
        hasLyricsFolderAccess = lyricsTreeUri != null,
        onGrantLyricsFolderAccess = onGrantLyricsFolderAccess,
        onRescanLibrary = { viewModel.loadTracks(force = true) }
    )
}
