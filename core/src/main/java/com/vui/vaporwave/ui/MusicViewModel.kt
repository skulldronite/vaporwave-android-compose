package com.vui.vaporwave.ui

import android.app.Application
import android.net.Uri
import android.widget.Toast
import androidx.compose.runtime.Stable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.vui.vaporwave.data.MusicRepository
import com.vui.vaporwave.data.TrackDeleteResult
import com.vui.vaporwave.data.releaseReadAccess
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.model.ExtendedTrackMetadata
import com.vui.vaporwave.ui.playback.LyricsState
import com.vui.vaporwave.ui.playback.PlaybackEffects
import com.vui.vaporwave.ui.playback.PlaybackState
import com.vui.vaporwave.ui.playback.PlaybackStatus
import com.vui.vaporwave.ui.playback.PlayerConnection
import com.vui.vaporwave.ui.playback.PlayerEvents
import com.vui.vaporwave.ui.playback.QueueController
import com.vui.vaporwave.ui.playback.TransportControls
import com.vui.vaporwave.ui.state.LibraryState
import com.vui.vaporwave.ui.state.MetadataEditing
import com.vui.vaporwave.ui.state.NavigationState
import com.vui.vaporwave.ui.state.ThemeSettings
import com.vui.vaporwave.ui.state.UserData
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * The single ViewModel the UI talks to. It owns one holder per area -- [theme], [navigation],
 * [userData], [library], [metadata], and for playback [lyricsState], [effects], [playbackQueue]
 * and [transport] -- and itself keeps only what spans several of them: loading the library,
 * opening an external file, deleting a track and the connection to the playback service.
 */
@Stable
class MusicViewModel(
    application: Application,
) : AndroidViewModel(application) {
    private val repository = MusicRepository(application)

    val theme = ThemeSettings(viewModelScope, repository)
    val navigation = NavigationState(viewModelScope, repository)
    val userData =
        UserData(viewModelScope, repository) { dropped -> application.contentResolver.releaseReadAccess(dropped) }
    val library =
        LibraryState(
            viewModelScope,
            navigation.debouncedSearchQuery,
            userData.favouriteTrackIds,
            userData.playStats,
        )
    val metadata = MetadataEditing(application, viewModelScope, repository) { loadTracks(force = true) }

    private val playbackState = PlaybackState()
    private val player = PlayerConnection(application)

    val currentTrack: StateFlow<AudioTrack?> = playbackState.currentTrackFlow.asStateFlow()

    /** Whether anything is loaded in the player, for screens that only need to know that much. */
    val hasCurrentTrack: StateFlow<Boolean> =
        currentTrack
            .map {
                it != null
            }.stateIn(viewModelScope, SharingStarted.Eagerly, false)
    val isPlaying: StateFlow<Boolean> = playbackState.isPlayingFlow.asStateFlow()
    val playbackPosition: StateFlow<Long> = playbackState.positionFlow.asStateFlow()
    val duration: StateFlow<Long> = playbackState.durationFlow.asStateFlow()
    val repeatMode: StateFlow<Int> = playbackState.repeatModeFlow.asStateFlow()
    val isShuffleEnabled: StateFlow<Boolean> = playbackState.shuffleFlow.asStateFlow()

    /** The system media volume as 0-100, muted as 0. */
    val volumePercent: StateFlow<Int> = playbackState.volumePercentFlow.asStateFlow()

    val playback =
        PlaybackStatus(
            currentTrack,
            hasCurrentTrack,
            isPlaying,
            playbackPosition,
            duration,
            repeatMode,
            isShuffleEnabled,
            volumePercent,
        )

    val lyricsState = LyricsState(viewModelScope, repository, currentTrack)
    val effects = PlaybackEffects(viewModelScope, repository, player)
    val playbackQueue = QueueController(application, viewModelScope, player, library, playbackState)
    val transport = TransportControls(viewModelScope, player, playbackState, playbackQueue, repository)
    private val playerEvents = PlayerEvents(viewModelScope, player, playbackState, playbackQueue, effects, userData)

    private var openFileJob: Job? = null
    private var loadJob: Job? = null
    private var hasLoadedTracks = false
    private var rescanRequested = false

    init {
        player.connect { controller ->
            playerEvents.attach(controller)
            // The saved settings come off disk first, and the controller may have gone by then.
            viewModelScope.launch {
                val saved = repository.playback.loadSettings()
                if (controller.isConnected) {
                    effects.restorePreferences(controller.playbackParameters, saved)
                    transport.restorePreferences(controller, saved)
                }
            }
            // The service's own in-memory equalizer state resets to defaults whenever its
            // process is (re)created, independent of loadPersistedState()'s own timing --
            // reapplying here covers a fresh/restarted service reconnecting after the
            // persisted state was already loaded.
            effects.sendEqualizerStateToService()
        }
        loadTracks()
        loadPersistedState()
    }

    /** Seeds the persisted state from disk, off the main thread. */
    private fun loadPersistedState() {
        viewModelScope.launch {
            userData.loadPersisted()
            navigation.loadPersisted()
            effects.loadPersisted()
            lyricsState.loadPersisted()
            // Play stats and the scanned library (loadTracks, running concurrently) can finish in
            // either order -- try the restore from whichever lands second.
            restoreLastPlayedTrackIfNeeded()
        }
    }

    /**
     * Falls back to the most recently played track when nothing is actually playing on launch
     * (restoreCurrentTrackFromPlayer found no live media item) -- the mini player should show
     * the last song played, not stay blank, and definitely not an arbitrary "first in the
     * library" pick. A no-op once the current track is set from anywhere else (the live session,
     * or an earlier call to this same function), and while play stats or the library scan -- both
     * loaded concurrently with this, in no guaranteed order -- haven't finished yet.
     */
    private fun restoreLastPlayedTrackIfNeeded() {
        val nothingShown = playbackState.currentTrackFlow.value == null
        val lastPlayedId =
            if (nothingShown) {
                userData.playStats.value.values
                    .maxByOrNull { it.lastPlayedAt }
                    ?.trackId
            } else {
                null
            }
        val track = lastPlayedId?.let { library.trackById[it] ?: library.externalTrackById[it] }
        if (track != null) playbackState.currentTrackFlow.value = track
    }

    /**
     * Scans the device library. The Activity requests permissions on every start and calls this
     * from the result callback on top of the call in init, so without the guards below every
     * launch runs the whole MediaStore scan twice and discards one result.
     *
     * [force] is for the explicit "rescan library" action, which must always re-read the disk.
     */
    fun loadTracks(force: Boolean = false) {
        if (loadJob?.isActive == true) {
            // The scan under way may have read the disk before this change; run once more after it.
            if (force) rescanRequested = true
            return
        }
        if (hasLoadedTracks && !force) return
        // A rescan can change which lyrics files exist, or the tags that carry them.
        if (force) repository.lyrics.clearCache()
        loadJob =
            viewModelScope.launch {
                library.setScanning(true)
                try {
                    val localTracks = repository.scanner.scanLocalTracks()
                    applyLoadedTracks(localTracks)
                    if (force) lyricsState.refresh()
                    // Only counts as loaded if it actually returned something: on a first-ever launch
                    // the init scan runs before the permission is granted and legitimately comes back
                    // empty, and that must not suppress the rescan the permission callback then triggers.
                    hasLoadedTracks = localTracks.isNotEmpty()
                } finally {
                    library.setScanning(false)
                }
            }
        loadJob?.invokeOnCompletion {
            if (rescanRequested) {
                rescanRequested = false
                loadTracks(force = true)
            }
        }
    }

    private fun applyLoadedTracks(tracks: List<AudioTrack>) {
        library.setAllTracks(tracks)
        val existing = playbackState.currentTrackFlow.value
        if (existing == null) {
            // Not "default to tracks.first()" (an arbitrary track the user never picked) --
            // falls back to the last track actually played, if any, once play stats (loaded
            // concurrently, in no guaranteed order relative to this scan) are available too.
            restoreLastPlayedTrackIfNeeded()
        } else {
            // Upgrades a placeholder built from the session's own bare metadata (see
            // QueueController.restoreCurrentTrackFromPlayer -- the scan may not have finished
            // yet when the MediaController connected) to the real, richer AudioTrack now that
            // the library lookup is actually populated. A no-op once it's already that same object.
            library.trackById[existing.id]?.let { richer ->
                if (richer !== existing) playbackState.currentTrackFlow.value = richer
            }
        }
    }

    /**
     * Directly resolves and plays any external audio file chosen via SAF file picker or intent.
     */
    fun openAndPlayUri(uri: Uri) {
        openFileJob?.cancel()
        openFileJob =
            viewModelScope.launch {
                val track = repository.resolver.resolveTrackFromUri(uri)
                if (track == null) {
                    showToast("Couldn't open that file. It may have been moved or deleted.")
                    return@launch
                }
                // Deliberately NOT merged into the scanned library -- unlike it, these files are
                // not something the user chose to add, just something they opened once, and mixing
                // them in polluted the Tracks/Albums/Artists tabs. The lookup below is the
                // fallback the player events need to resolve them by id once playing.
                library.externalTrackById[track.id] = track
                // Wait for the MediaController to finish connecting so a cold-start "open with"
                // launch doesn't silently drop playback if metadata resolution wins the race.
                if (player.await() == null) {
                    showToast("Couldn't reach the player. Try again in a moment.")
                    return@launch
                }
                userData.recordRecentlyOpenedFile(uri, track.title, track.artworkUri, track.sizeBytes)
                playbackQueue.playTrack(track, listOf(track))
                navigation.setNowPlayingExpanded(true)
            }
    }

    /** On-demand fetch backing Track Details' Genre/Recording Date/Path. */
    suspend fun fetchExtendedMetadata(track: AudioTrack): ExtendedTrackMetadata =
        repository.resolver.fetchExtendedMetadata(track)

    /**
     * Deletes [track]'s file, asking for write access first if it's needed. If [track] was the one
     * currently playing, moves on to the next track (or just leaves playback stopped if it was the
     * only one) and collapses the Now Playing sheet, since it's no longer showing anything that
     * still exists.
     */
    fun deleteTrack(track: AudioTrack) {
        viewModelScope.launch {
            var result = repository.editor.deleteTrack(track)
            if (result is TrackDeleteResult.NeedsPermission) {
                val granted = metadata.awaitIntentSender(result.intentSender)
                result =
                    if (granted) {
                        repository.editor.deleteTrack(
                            track,
                        )
                    } else {
                        TrackDeleteResult.Failure("Permission denied")
                    }
            }
            when (result) {
                is TrackDeleteResult.Success -> {
                    // Taking the playing item out of the queue moves the player on to the next one (or
                    // stops it if none is left); every other copy leaves the queue too.
                    val wasPlaying = playbackState.currentTrackFlow.value?.id == track.id
                    playbackQueue.removeTrack(track.id)
                    if (wasPlaying) navigation.setNowPlayingExpanded(false)
                    loadTracks(force = true)
                }

                is TrackDeleteResult.Failure -> {
                    showToast(result.message)
                }

                is TrackDeleteResult.NeedsPermission -> {} // unreachable: retried above
            }
        }
    }

    private fun showToast(message: String) {
        Toast.makeText(getApplication(), message, Toast.LENGTH_SHORT).show()
    }

    override fun onCleared() {
        playerEvents.stopProgressTracker()
        player.release()
    }
}
