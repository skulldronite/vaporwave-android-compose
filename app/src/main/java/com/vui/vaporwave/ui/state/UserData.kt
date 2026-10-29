package com.vui.vaporwave.ui.state

import android.net.Uri
import com.vui.vaporwave.data.MusicRepository
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.model.PlayStat
import com.vui.vaporwave.model.Playlist
import com.vui.vaporwave.model.RecentAudioEntry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** The user's own data: favourites, playlists, play stats and recently opened files. */
class UserData(private val scope: CoroutineScope, private val repository: MusicRepository) {
    private val _favouriteTrackIds = MutableStateFlow<Set<Long>>(emptySet())

    val favouriteTrackIds: StateFlow<Set<Long>> = _favouriteTrackIds.asStateFlow()

    private val _playlists = MutableStateFlow<List<Playlist>>(emptyList())

    val playlists: StateFlow<List<Playlist>> = _playlists.asStateFlow()

    // Files opened via the Files page's SAF picker (or an incoming "Open with" intent) --
    // separate from playStats/recentlyPlayedTracks above, which only cover the scanned
    // MediaStore library. Newest first, capped in recordRecentlyOpenedFile.
    private val _recentlyOpenedFiles = MutableStateFlow<List<RecentAudioEntry>>(emptyList())

    val recentlyOpenedFiles: StateFlow<List<RecentAudioEntry>> = _recentlyOpenedFiles.asStateFlow()

    private val _playlistPickerTarget = MutableStateFlow<AudioTrack?>(null)

    val playlistPickerTarget: StateFlow<AudioTrack?> = _playlistPickerTarget.asStateFlow()

    /** Id of the playlist whose "choose artwork" track picker is currently open, if any. */
    private val _artworkPickerPlaylistId = MutableStateFlow<Long?>(null)

    val artworkPickerPlaylistId: StateFlow<Long?> = _artworkPickerPlaylistId.asStateFlow()

    // Not exposed publicly: the UI only ever consumes the mostPlayed/recentlyPlayed views below.
    private val _playStats = MutableStateFlow<Map<Long, PlayStat>>(emptyMap())
    val playStats: StateFlow<Map<Long, PlayStat>> = _playStats.asStateFlow()

    fun recordPlay(trackId: Long) {
        val existing = playStats.value[trackId]
        val updated = playStats.value + (
            trackId to PlayStat(
                trackId = trackId,
                playCount = (existing?.playCount ?: 0) + 1,
                lastPlayedAt = System.currentTimeMillis()
            )
            )
        _playStats.value = updated
        scope.launch { repository.library.savePlayStats(updated) }
    }

    /**
     * Records (or re-bumps) a "Recently Opened Audio" entry for the Files page. Separate from
     * playStats: this fires whenever a file is *opened* via SAF/"Open with" (regardless of
     * whether MediaStore ever indexes it), not on every play of an already-library track.
     */
    fun recordRecentlyOpenedFile(uri: Uri, title: String, artworkUri: Uri?, sizeBytes: Long) {
        val deduped = _recentlyOpenedFiles.value.filter { it.uri != uri }
        val newEntry = RecentAudioEntry(
            uri = uri,
            title = title,
            openedAtMs = System.currentTimeMillis(),
            artworkUri = artworkUri,
            sizeBytes = sizeBytes
        )
        val updated = (listOf(newEntry) + deduped).take(20)
        _recentlyOpenedFiles.value = updated
        scope.launch { repository.library.saveRecentlyOpenedFiles(updated) }
    }

    /**
     * Forgets one "Recently Opened Audio" entry (Files page delete button). Only removes it from
     * this list -- the real file on disk/SD card/USB is never touched.
     */
    fun removeRecentlyOpenedFile(uri: Uri) {
        val updated = _recentlyOpenedFiles.value.filter { it.uri != uri }
        _recentlyOpenedFiles.value = updated
        scope.launch { repository.library.saveRecentlyOpenedFiles(updated) }
    }

    fun toggleFavourite(trackId: Long) {
        val updated = _favouriteTrackIds.value.toMutableSet()
        if (!updated.add(trackId)) {
            updated.remove(trackId)
        }
        _favouriteTrackIds.value = updated
        scope.launch { repository.library.saveFavouriteIds(updated) }
    }

    fun openPlaylistPicker(track: AudioTrack) {
        _playlistPickerTarget.value = track
    }

    fun dismissPlaylistPicker() {
        _playlistPickerTarget.value = null
    }

    /**
     * Creates a new playlist and adds the pending track to it -- unless a playlist with the same
     * name (case-insensitive) already exists, in which case the track is added to that existing
     * one instead. The picker dialog already disables its own "Create" button on a duplicate name,
     * so this is really only a safety net for anything that calls straight through without going
     * via that UI.
     */
    fun createPlaylistAndAddTrack(name: String) {
        val track = _playlistPickerTarget.value ?: return
        val trimmedName = name.trim().ifBlank { "New Playlist" }
        val existing = _playlists.value.firstOrNull { it.name.equals(trimmedName, ignoreCase = true) }
        if (existing != null) {
            addTrackToPlaylist(existing.id)
            return
        }
        val newPlaylist = Playlist(
            id = System.currentTimeMillis(),
            name = trimmedName,
            trackIds = listOf(track.id)
        )
        val updated = _playlists.value + newPlaylist
        _playlists.value = updated
        scope.launch { repository.library.savePlaylists(updated) }
        _playlistPickerTarget.value = null
    }

    fun addTrackToPlaylist(playlistId: Long) {
        val track = _playlistPickerTarget.value ?: return
        val updated = _playlists.value.map { playlist ->
            if (playlist.id == playlistId && !playlist.trackIds.contains(track.id)) {
                playlist.copy(trackIds = playlist.trackIds + track.id)
            } else {
                playlist
            }
        }
        _playlists.value = updated
        scope.launch { repository.library.savePlaylists(updated) }
        _playlistPickerTarget.value = null
    }

    fun openArtworkPicker(playlistId: Long) {
        _artworkPickerPlaylistId.value = playlistId
    }

    fun dismissArtworkPicker() {
        _artworkPickerPlaylistId.value = null
    }

    fun setPlaylistArtwork(playlistId: Long, trackId: Long) {
        val updated = _playlists.value.map { playlist ->
            if (playlist.id == playlistId) playlist.copy(artworkTrackId = trackId) else playlist
        }
        _playlists.value = updated
        scope.launch { repository.library.savePlaylists(updated) }
        _artworkPickerPlaylistId.value = null
    }

    /** Seeds favourites, playlists, play stats and recent files from disk, off the main thread. */
    suspend fun loadPersisted() {
        _favouriteTrackIds.value = repository.library.loadFavouriteIds()
        _playlists.value = repository.library.loadPlaylists()
        _playStats.value = repository.library.loadPlayStats()
        _recentlyOpenedFiles.value = repository.library.loadRecentlyOpenedFiles()
    }
}
