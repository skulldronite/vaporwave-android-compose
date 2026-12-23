package com.vui.vaporwave.ui.state

import androidx.compose.runtime.Stable
import com.vui.vaporwave.data.prefs.LibraryPreferences
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.model.Playlist
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet

/** Applies playlist edits after loading and persists them in the same order as other user data. */
@Stable
class PlaylistActions internal constructor(
    private val playlists: MutableStateFlow<List<Playlist>>,
    private val pickerTarget: MutableStateFlow<AudioTrack?>,
    private val artworkPlaylistId: MutableStateFlow<Long?>,
    private val writer: SerialWriter,
    private val preferences: LibraryPreferences,
    private val afterLoad: (() -> Unit) -> Unit,
) {
    private fun editPlaylists(transform: (List<Playlist>) -> List<Playlist>) =
        afterLoad {
            val updated = playlists.updateAndGet(transform)
            writer.write { preferences.savePlaylists(updated) }
        }

    /** Adds to an existing name, ignoring case, or creates a playlist with the pending track. */
    fun createPlaylistAndAddTrack(name: String) {
        val track = pickerTarget.value ?: return
        val trimmedName = name.trim().ifBlank { "New Playlist" }
        pickerTarget.value = null
        editPlaylists { playlists ->
            val existing = playlists.named(trimmedName)
            if (existing != null) {
                playlists.withTrackAdded(existing.id, track.id)
            } else {
                playlists.withNewPlaylist(trimmedName, track.id)
            }
        }
    }

    fun addTrackToPlaylist(playlistId: Long) {
        val track = pickerTarget.value ?: return
        pickerTarget.value = null
        editPlaylists { it.withTrackAdded(playlistId, track.id) }
    }

    fun removeTrackFromPlaylist(
        playlistId: Long,
        trackId: Long,
    ) = editPlaylists {
        it.withTrackRemoved(playlistId, trackId)
    }

    /** Ignores blank names and names already used by another playlist. */
    fun renamePlaylist(
        playlistId: Long,
        name: String,
    ) = editPlaylists { it.withRename(playlistId, name) }

    /** Deletes the playlist without deleting its tracks. */
    fun deletePlaylist(playlistId: Long) {
        artworkPlaylistId.update { if (it == playlistId) null else it }
        editPlaylists { it.without(playlistId) }
    }

    fun setPlaylistArtwork(
        playlistId: Long,
        trackId: Long,
    ) {
        artworkPlaylistId.value = null
        editPlaylists { it.withArtwork(playlistId, trackId) }
    }
}
