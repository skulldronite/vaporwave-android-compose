package com.vui.vaporwave.ui.state

import android.net.Uri
import androidx.compose.runtime.Stable
import com.vui.vaporwave.data.MusicRepository
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.model.PlayStat
import com.vui.vaporwave.model.Playlist
import com.vui.vaporwave.model.RecentAudioEntry
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch

private const val MAX_RECENT_FILES = 20

/**
 * The user's own data: favourites, playlists, play stats and recently opened files.
 *
 * Saves run one after another in the order requested ([SerialWriter]). Changes made before
 * [loadPersisted] finishes wait for it, so an early change is applied on top of what was stored
 * instead of replacing it.
 *
 * [onRecentFilesDropped] hears about opened files that left the recent list (removed, or pushed off
 * the end), so the access granted to them can be given back.
 */
@Stable
class UserData(
    private val scope: CoroutineScope,
    private val repository: MusicRepository,
    private val onRecentFilesDropped: (List<Uri>) -> Unit = {},
) {
    private val writer = SerialWriter(scope)
    private val loaded = CompletableDeferred<Unit>()

    private val _favouriteTrackIds = MutableStateFlow<Set<Long>>(emptySet())

    val favouriteTrackIds: StateFlow<Set<Long>> = _favouriteTrackIds.asStateFlow()

    private val _playlists = MutableStateFlow<List<Playlist>>(emptyList())

    val playlists: StateFlow<List<Playlist>> = _playlists.asStateFlow()

    // Files opened through the Files page's picker or an "Open with" intent: separate from the play
    // stats, which only cover the scanned library. Newest first, capped at MAX_RECENT_FILES.
    private val _recentlyOpenedFiles = MutableStateFlow<List<RecentAudioEntry>>(emptyList())

    val recentlyOpenedFiles: StateFlow<List<RecentAudioEntry>> = _recentlyOpenedFiles.asStateFlow()

    private val _playlistPickerTarget = MutableStateFlow<AudioTrack?>(null)

    val playlistPickerTarget: StateFlow<AudioTrack?> = _playlistPickerTarget.asStateFlow()

    /** Id of the playlist whose "choose artwork" track picker is currently open, if any. */
    private val _artworkPickerPlaylistId = MutableStateFlow<Long?>(null)

    val artworkPickerPlaylistId: StateFlow<Long?> = _artworkPickerPlaylistId.asStateFlow()

    private val _playStats = MutableStateFlow<Map<Long, PlayStat>>(emptyMap())

    val playStats: StateFlow<Map<Long, PlayStat>> = _playStats.asStateFlow()

    val playlistActions =
        PlaylistActions(
            _playlists,
            _playlistPickerTarget,
            _artworkPickerPlaylistId,
            writer,
            repository.library,
            ::afterLoad,
        )

    /** Runs [action] now if the stored data is loaded, otherwise as soon as it is. */
    private fun afterLoad(action: () -> Unit) {
        if (loaded.isCompleted) {
            action()
        } else {
            scope.launch {
                loaded.await()
                action()
            }
        }
    }

    fun recordPlay(trackId: Long) =
        afterLoad {
            val updated =
                _playStats.updateAndGet { stats ->
                    val existing = stats[trackId]
                    stats + (
                        trackId to
                            PlayStat(
                                trackId = trackId,
                                playCount = (existing?.playCount ?: 0) + 1,
                                lastPlayedAt = System.currentTimeMillis(),
                            )
                    )
                }
            writer.write { repository.library.savePlayStats(updated) }
        }

    /**
     * Records (or re-bumps) a "Recently Opened Audio" entry for the Files page. Separate from the
     * play stats: this fires whenever a file is *opened* via the picker or "Open with" (whether or
     * not MediaStore ever indexes it), not on every play of a library track.
     */
    private fun reportDropped(
        before: List<RecentAudioEntry>,
        after: List<RecentAudioEntry>,
    ) {
        val kept = after.mapTo(HashSet()) { it.uri }
        val dropped = before.map { it.uri }.filter { it !in kept }
        if (dropped.isNotEmpty()) onRecentFilesDropped(dropped)
    }

    fun recordRecentlyOpenedFile(
        uri: Uri,
        title: String,
        artworkUri: Uri?,
        sizeBytes: Long,
    ) = afterLoad {
        val newEntry =
            RecentAudioEntry(
                uri = uri,
                title = title,
                openedAtMs = System.currentTimeMillis(),
                artworkUri = artworkUri,
                sizeBytes = sizeBytes,
            )
        var before = emptyList<RecentAudioEntry>()
        val updated =
            _recentlyOpenedFiles.updateAndGet { entries ->
                before = entries
                (listOf(newEntry) + entries.filter { it.uri != uri }).take(MAX_RECENT_FILES)
            }
        writer.write { repository.library.saveRecentlyOpenedFiles(updated) }
        reportDropped(before, updated)
    }

    /**
     * Forgets one "Recently Opened Audio" entry (Files page delete button). Only removes it from
     * this list -- the real file on disk/SD card/USB is never touched.
     */
    fun removeRecentlyOpenedFile(uri: Uri) =
        afterLoad {
            var before = emptyList<RecentAudioEntry>()
            val updated =
                _recentlyOpenedFiles.updateAndGet { entries ->
                    before = entries
                    entries.filter { it.uri != uri }
                }
            writer.write { repository.library.saveRecentlyOpenedFiles(updated) }
            reportDropped(before, updated)
        }

    fun toggleFavourite(trackId: Long) =
        afterLoad {
            val updated =
                _favouriteTrackIds.updateAndGet { ids -> if (trackId in ids) ids - trackId else ids + trackId }
            writer.write { repository.library.saveFavouriteIds(updated) }
        }

    fun openPlaylistPicker(track: AudioTrack) {
        _playlistPickerTarget.value = track
    }

    fun dismissPlaylistPicker() {
        _playlistPickerTarget.value = null
    }

    fun openArtworkPicker(playlistId: Long) {
        _artworkPickerPlaylistId.value = playlistId
    }

    fun dismissArtworkPicker() {
        _artworkPickerPlaylistId.value = null
    }

    /** Seeds favourites, playlists, play stats and recent files from disk, off the main thread. */
    suspend fun loadPersisted() {
        try {
            _favouriteTrackIds.value = repository.library.loadFavouriteIds()
            _playlists.value = repository.library.loadPlaylists()
            _playStats.value = repository.library.loadPlayStats()
            _recentlyOpenedFiles.value = repository.library.loadRecentlyOpenedFiles()
        } finally {
            // Even if reading failed, release the changes that are waiting.
            loaded.complete(Unit)
        }
    }
}
