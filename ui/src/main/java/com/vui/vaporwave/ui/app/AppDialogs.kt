package com.vui.vaporwave.ui.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vui.vaporwave.ui.components.ColourPickerDialog
import com.vui.vaporwave.ui.components.PlaylistPickerDialog
import com.vui.vaporwave.ui.components.TrackArtworkPickerDialog
import com.vui.vaporwave.ui.state.LibraryState
import com.vui.vaporwave.ui.state.ThemeSettings
import com.vui.vaporwave.ui.state.UserData
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** Dialogs opened from anywhere in the app. Each collects only the state it needs. */
@Composable
fun AppDialogs(
    theme: ThemeSettings,
    userData: UserData,
    library: LibraryState,
    showColourPicker: Boolean,
    onDismissColourPicker: () -> Unit,
) {
    if (showColourPicker) ColourPickerHost(theme, onDismissColourPicker)
    PlaylistPickerHost(userData)
    ArtworkPickerHost(userData, library)
}

@Composable
private fun ColourPickerHost(
    theme: ThemeSettings,
    onDismiss: () -> Unit,
) {
    val themeMode by theme.themeMode.collectAsStateWithLifecycle()
    val customTheme by theme.customTheme.collectAsStateWithLifecycle()
    val recentColors by theme.recentColors.collectAsStateWithLifecycle()
    ColourPickerDialog(
        initial = customTheme,
        startOnDark = themeMode.isEffectivelyDark(),
        recentColors = remember(recentColors) { (recentColors).toImmutableList() },
        onUse = { settings ->
            theme.saveCustomTheme(settings)
            onDismiss()
        },
        onDismiss = onDismiss,
    )
}

/** Playlist Picker Dialog (opened via the + button on Now Playing). */
@Composable
private fun PlaylistPickerHost(userData: UserData) {
    val playlistPickerTarget by userData.playlistPickerTarget.collectAsStateWithLifecycle()
    if (playlistPickerTarget == null) return
    val playlists by userData.playlists.collectAsStateWithLifecycle()
    PlaylistPickerDialog(
        playlists = remember(playlists) { (playlists).toImmutableList() },
        onSelectPlaylist = { playlistId -> userData.playlistActions.addTrackToPlaylist(playlistId) },
        onCreatePlaylist = { name -> userData.playlistActions.createPlaylistAndAddTrack(name) },
        onDismiss = { userData.dismissPlaylistPicker() },
    )
}

/** Playlist artwork picker (opened via the draw icon on a playlist's hero artwork). */
@Composable
private fun ArtworkPickerHost(
    userData: UserData,
    library: LibraryState,
) {
    val playlistId = userData.artworkPickerPlaylistId.collectAsStateWithLifecycle().value ?: return
    val playlists by userData.playlists.collectAsStateWithLifecycle()
    val allTracks by library.allTracks.collectAsStateWithLifecycle()
    val playlistTracks =
        remember(playlists, allTracks, playlistId) {
            val tracksById = allTracks.associateBy { it.id }
            playlists
                .find { it.id == playlistId }
                ?.trackIds
                .orEmpty()
                .mapNotNull { id -> tracksById[id] }
        }
    TrackArtworkPickerDialog(
        tracks = remember(playlistTracks) { (playlistTracks).toImmutableList() },
        onSelectTrack = { track -> userData.playlistActions.setPlaylistArtwork(playlistId, track.id) },
        onDismiss = { userData.dismissArtworkPicker() },
    )
}
