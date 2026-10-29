package com.vui.vaporwave.ui.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vui.vaporwave.ui.MusicViewModel
import com.vui.vaporwave.ui.components.ColourPickerDialog
import com.vui.vaporwave.ui.components.PlaylistPickerDialog
import com.vui.vaporwave.ui.components.TrackArtworkPickerDialog

/** Dialogs opened from anywhere in the app. Each collects only the state it needs. */
@Composable
fun AppDialogs(
    viewModel: MusicViewModel,
    showColourPicker: Boolean,
    onDismissColourPicker: () -> Unit
) {
    if (showColourPicker) ColourPickerHost(viewModel, onDismissColourPicker)
    PlaylistPickerHost(viewModel)
    ArtworkPickerHost(viewModel)
}

@Composable
private fun ColourPickerHost(viewModel: MusicViewModel, onDismiss: () -> Unit) {
    val themeMode by viewModel.theme.themeMode.collectAsStateWithLifecycle()
    val customTheme by viewModel.theme.customTheme.collectAsStateWithLifecycle()
    val recentColors by viewModel.theme.recentColors.collectAsStateWithLifecycle()
    ColourPickerDialog(
        initial = customTheme,
        startOnDark = themeMode.isEffectivelyDark(),
        recentColors = recentColors,
        onUse = { settings ->
            viewModel.theme.saveCustomTheme(settings)
            onDismiss()
        },
        onDismiss = onDismiss
    )
}

/** Playlist Picker Dialog (opened via the + button on Now Playing). */
@Composable
private fun PlaylistPickerHost(viewModel: MusicViewModel) {
    val playlistPickerTarget by viewModel.userData.playlistPickerTarget.collectAsStateWithLifecycle()
    if (playlistPickerTarget == null) return
    val playlists by viewModel.userData.playlists.collectAsStateWithLifecycle()
    PlaylistPickerDialog(
        playlists = playlists,
        onSelectPlaylist = { playlistId -> viewModel.userData.addTrackToPlaylist(playlistId) },
        onCreatePlaylist = { name -> viewModel.userData.createPlaylistAndAddTrack(name) },
        onDismiss = { viewModel.userData.dismissPlaylistPicker() }
    )
}

/** Playlist artwork picker (opened via the draw icon on a playlist's hero artwork). */
@Composable
private fun ArtworkPickerHost(viewModel: MusicViewModel) {
    val playlistId = viewModel.userData.artworkPickerPlaylistId.collectAsStateWithLifecycle().value ?: return
    val playlists by viewModel.userData.playlists.collectAsStateWithLifecycle()
    val allTracks by viewModel.library.allTracks.collectAsStateWithLifecycle()
    val playlistTracks = remember(playlists, allTracks, playlistId) {
        val tracksById = allTracks.associateBy { it.id }
        playlists.find { it.id == playlistId }
            ?.trackIds.orEmpty()
            .mapNotNull { id -> tracksById[id] }
    }
    TrackArtworkPickerDialog(
        tracks = playlistTracks,
        onSelectTrack = { track -> viewModel.userData.setPlaylistArtwork(playlistId, track.id) },
        onDismiss = { viewModel.userData.dismissArtworkPicker() }
    )
}
