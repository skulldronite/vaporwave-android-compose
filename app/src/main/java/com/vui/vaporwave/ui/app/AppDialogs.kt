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
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val customTheme by viewModel.customTheme.collectAsStateWithLifecycle()
    val recentColors by viewModel.recentColors.collectAsStateWithLifecycle()
    ColourPickerDialog(
        initial = customTheme,
        startOnDark = themeMode.isEffectivelyDark(),
        recentColors = recentColors,
        onUse = { settings ->
            viewModel.saveCustomTheme(settings)
            onDismiss()
        },
        onDismiss = onDismiss
    )
}

/** Playlist Picker Dialog (opened via the + button on Now Playing). */
@Composable
private fun PlaylistPickerHost(viewModel: MusicViewModel) {
    val playlistPickerTarget by viewModel.playlistPickerTarget.collectAsStateWithLifecycle()
    if (playlistPickerTarget == null) return
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    PlaylistPickerDialog(
        playlists = playlists,
        onSelectPlaylist = { playlistId -> viewModel.addTrackToPlaylist(playlistId) },
        onCreatePlaylist = { name -> viewModel.createPlaylistAndAddTrack(name) },
        onDismiss = { viewModel.dismissPlaylistPicker() }
    )
}

/** Playlist artwork picker (opened via the draw icon on a playlist's hero artwork). */
@Composable
private fun ArtworkPickerHost(viewModel: MusicViewModel) {
    val playlistId = viewModel.artworkPickerPlaylistId.collectAsStateWithLifecycle().value ?: return
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val allTracks by viewModel.allTracks.collectAsStateWithLifecycle()
    val playlistTracks = remember(playlists, allTracks, playlistId) {
        val tracksById = allTracks.associateBy { it.id }
        playlists.find { it.id == playlistId }
            ?.trackIds.orEmpty()
            .mapNotNull { id -> tracksById[id] }
    }
    TrackArtworkPickerDialog(
        tracks = playlistTracks,
        onSelectTrack = { track -> viewModel.setPlaylistArtwork(playlistId, track.id) },
        onDismiss = { viewModel.dismissArtworkPicker() }
    )
}
