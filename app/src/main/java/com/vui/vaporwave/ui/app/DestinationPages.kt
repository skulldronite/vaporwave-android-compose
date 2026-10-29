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
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val tracks by viewModel.filteredTracks.collectAsStateWithLifecycle()
    val allTracks by viewModel.allTracks.collectAsStateWithLifecycle()
    val currentLibraryTab by viewModel.currentLibraryTab.collectAsStateWithLifecycle()
    val favouriteTracks by viewModel.favouriteTracks.collectAsStateWithLifecycle()
    val albums by viewModel.albums.collectAsStateWithLifecycle()
    val genres by viewModel.genres.collectAsStateWithLifecycle()
    val artists by viewModel.artists.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val recentlyAddedTracks by viewModel.recentlyAddedTracks.collectAsStateWithLifecycle()
    val mostPlayedTracks by viewModel.mostPlayedTracks.collectAsStateWithLifecycle()
    val recentlyPlayedTracks by viewModel.recentlyPlayedTracks.collectAsStateWithLifecycle()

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
        onTabChanged = { viewModel.setCurrentLibraryTab(it) },
        onSwipeDetected = { viewModel.dismissSwipeHint() },
        onTrackClick = { track, context -> viewModel.playTrack(track, context) },
        onOpenFileClick = onPickAudioFile,
        onShufflePlay = { pool -> viewModel.playRandomAndShuffle(pool) },
        onOpenAlbum = { name -> viewModel.openLibraryDetail(LibraryDetail.Album(name)) },
        onOpenGenre = { name -> viewModel.openLibraryDetail(LibraryDetail.Genre(name)) },
        onOpenArtist = { name -> viewModel.openLibraryDetail(LibraryDetail.Artist(name)) },
        onOpenPlaylist = { id -> viewModel.openLibraryDetail(LibraryDetail.PlaylistDetail(id)) },
        onOpenSpotlight = { category -> viewModel.openLibraryDetail(LibraryDetail.Spotlight(category)) },
        onAddToQueue = { track ->
            viewModel.addToQueue(track)
            Toast.makeText(context, "Added to queue", Toast.LENGTH_SHORT).show()
        },
        onAddToPlaylist = { track -> viewModel.openPlaylistPicker(track) },
        onOpenTrackDetails = { track -> viewModel.openTrackDetails(track) },
        reachabilityPullProgress = reachability.pullProgress.floatValue,
        onPullProgressChanged = { reachability.pullProgress.floatValue = it },
        isReachabilityLocked = reachability.isActive(isLandscape),
        scrollToTracksSignal = tracksJumpSignal,
        tracksListState = tracksListState
    )
}

@Composable
fun FilesPage(viewModel: MusicViewModel, onPickAudioFile: () -> Unit) {
    val recentlyOpenedFiles by viewModel.recentlyOpenedFiles.collectAsStateWithLifecycle()
    FilesScreen(
        onOpenFilePicker = onPickAudioFile,
        recentlyOpenedFiles = recentlyOpenedFiles,
        onOpenRecentFile = { uri -> viewModel.openAndPlayUri(uri) },
        onRemoveRecentFile = { uri -> viewModel.removeRecentlyOpenedFile(uri) }
    )
}

@Composable
fun EffectsPage(viewModel: MusicViewModel) {
    val playbackSpeed by viewModel.playbackSpeed.collectAsStateWithLifecycle()
    val playbackPitch by viewModel.playbackPitch.collectAsStateWithLifecycle()
    val isSlowedAndReverb by viewModel.isSlowedAndReverb.collectAsStateWithLifecycle()
    val isEqEnabled by viewModel.isEqEnabled.collectAsStateWithLifecycle()
    val eqBandGains by viewModel.eqBandGains.collectAsStateWithLifecycle()
    EffectsScreen(
        currentSpeed = playbackSpeed,
        currentPitch = playbackPitch,
        isSlowedAndReverb = isSlowedAndReverb,
        onSetSpeedAndPitch = { speed, pitch -> viewModel.setSpeedAndPitch(speed, pitch) },
        isEqEnabled = isEqEnabled,
        eqBandGains = eqBandGains,
        onSetEqualizer = { enabled, gains -> viewModel.setEqualizer(enabled, gains) }
    )
}

@Composable
fun SettingsPage(
    viewModel: MusicViewModel,
    onOpenColourPicker: () -> Unit,
    onGrantLyricsFolderAccess: () -> Unit
) {
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val useVaporwaveTheme by viewModel.useVaporwaveTheme.collectAsStateWithLifecycle()
    val useMaterialYou by viewModel.useMaterialYou.collectAsStateWithLifecycle()
    val useOledBlack by viewModel.useOledBlack.collectAsStateWithLifecycle()
    val useArtworkColors by viewModel.useArtworkColors.collectAsStateWithLifecycle()
    val customTheme by viewModel.customTheme.collectAsStateWithLifecycle()
    val artworkColorsNoteVisible by viewModel.artworkColorsNoteVisible.collectAsStateWithLifecycle()
    val skipSplashScreen by viewModel.skipSplashScreen.collectAsStateWithLifecycle()
    val lyricsTreeUri by viewModel.lyricsTreeUri.collectAsStateWithLifecycle()
    val isEffectivelyDark = themeMode.isEffectivelyDark()
    SettingsScreen(
        themeMode = themeMode,
        onSetThemeMode = { viewModel.setThemeMode(it) },
        useVaporwaveTheme = useVaporwaveTheme,
        onToggleVaporwaveTheme = { viewModel.setUseVaporwaveTheme(it) },
        useMaterialYou = useMaterialYou,
        onToggleMaterialYou = { viewModel.setUseMaterialYou(it) },
        useOledBlack = useOledBlack,
        onToggleOledBlack = { viewModel.setUseOledBlack(it) },
        useArtworkColors = useArtworkColors,
        onToggleArtworkColors = { viewModel.setUseArtworkColors(it) },
        customThemeColor = customTheme.colorFor(isEffectivelyDark),
        otherModeHasCustomColor = customTheme.colorFor(!isEffectivelyDark) != null,
        onOpenColourPicker = onOpenColourPicker,
        artworkColorsNoteVisible = artworkColorsNoteVisible,
        onDismissArtworkColorsNote = { viewModel.dismissArtworkColorsNote() },
        skipSplashScreen = skipSplashScreen,
        onToggleSkipSplashScreen = { viewModel.setSkipSplashScreen(it) },
        isEffectivelyDark = isEffectivelyDark,
        hasLyricsFolderAccess = lyricsTreeUri != null,
        onGrantLyricsFolderAccess = onGrantLyricsFolderAccess,
        onRescanLibrary = { viewModel.loadTracks(force = true) }
    )
}
